@file:OptIn(ExperimentalUuidApi::class)

package com.kaii.photos.permissions.secure_folder

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.fastMap
import com.kaii.photos.PhotosApplication
import com.kaii.photos.R
import com.kaii.photos.database.MediaDatabase
import com.kaii.photos.datastore.AlbumType
import com.kaii.photos.datastore.preferences.SettingsAlbumsListImpl
import com.kaii.photos.file_management.secure.LocalSecureManager
import com.kaii.photos.helpers.AppDirectories
import com.kaii.photos.helpers.DataAndBackupHelper
import com.kaii.photos.helpers.appRestoredFilesDir
import com.kaii.photos.helpers.appSecureFolderDir
import com.kaii.photos.helpers.copyImageListToPath
import com.kaii.photos.helpers.filename
import com.kaii.photos.helpers.secureMimeType
import com.kaii.photos.mediastore.MediaType
import com.kaii.photos.mediastore.getMediaStoreDataFromUri
import com.kaii.photos.mediastore.getUriFromAbsolutePath
import com.kaii.photos.mediastore.toSelectedItem
import io.github.kaii_lb.lavender.snackbars.LavenderSnackbarController
import io.github.kaii_lb.lavender.snackbars.LavenderSnackbarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val TAG = "com.kaii.photos.permissions.secure_folder.SecureFolderManager"

class SecureFolderMigrationManager(
    private val context: Context,
    private val appDatabase: MediaDatabase,
    private val albums: SettingsAlbumsListImpl
) {
    var uris = emptyList<Uri>()
        private set

    suspend fun needsMigrationFromOld() = withContext(Dispatchers.IO) {
        return@withContext context.getDir(
            AppDirectories.OldSecureFolder.path,
            Context.MODE_PRIVATE
        ).listFiles()?.isNotEmpty() == true
    }

    suspend fun needsMigrationFromUnencrypted() = withContext(Dispatchers.IO) {
        File(context.appSecureFolderDir)
            .listFiles()?.any {
                try {
                    val hasIV = appDatabase.securedItemEntityDao().getIvFromSecuredPath(it.absolutePath) != null
                    Log.e(TAG, "${it.name} has IV? $hasIV")
                    !hasIV // we want items that don't have an IV, that means they have not been encrypted yet
                } catch (e: Throwable) {
                    Log.e(TAG, "${it.name} has no IV, error: ${e.message}")
                    e.printStackTrace()
                    true
                }
            } == true
    }

    // TODO: move again to Android/data for space purposes
    suspend fun migrateFromOldDirectory() = withContext(Dispatchers.IO) {
        val oldDir = context.getDir(AppDirectories.OldSecureFolder.path, Context.MODE_PRIVATE)
        val oldFiles = oldDir.listFiles()

        if (oldFiles == null || oldFiles.isEmpty()) return@withContext

        Log.d(TAG, "Exporting backup of old secure folder items")

        val helper = DataAndBackupHelper(applicationDatabase = appDatabase)
        val success = helper.exportRawSecureFolderItems(
            context = context,
            secureFolder = oldDir
        )

        if (success) {
            val exportDir = helper.getRawExportDir(context = context)
            albums.add(
                listOf(
                    AlbumType.Folder(
                        id = Uuid.random().toString(),
                        name = exportDir.absolutePath.filename(),
                        paths = setOf(exportDir.absolutePath),
                        pinned = true,
                        immichId = null
                    )
                )
            )

            oldFiles.forEach {
                Log.d(TAG, "item in old dir ${it.name}")

                val destination = File(context.appSecureFolderDir, it.name)
                if (!destination.exists()) {
                    it.copyTo(destination)
                }

                // interrupted migrations cause the file to appear in both places
                // which means old-dir was non-empty forever, retriggering the migration popup
                // on each app launch
                if (destination.exists() && destination.length() == it.length()) {
                    it.delete()
                }
            }
        } else {
            LavenderSnackbarController.pushEvent(
                LavenderSnackbarEvent.MessageEvent(
                    message = context.resources.getString(R.string.secure_export_failed),
                    icon = R.drawable.error_2,
                    duration = SnackbarDuration.Long
                )
            )
        }
    }

    suspend fun setupMigrationFromUnencrypted() = withContext(Dispatchers.IO) {
        val unencryptedFiles = File(context.appSecureFolderDir)
            .listFiles()?.filter {
                try {
                    val hasIV = appDatabase.securedItemEntityDao().getIvFromSecuredPath(it.absolutePath) != null
                    Log.e(TAG, "${it.name} has IV? $hasIV")
                    !hasIV // we want items that don't have an IV, that means they have not been encrypted yet
                } catch (e: Throwable) {
                    Log.e(TAG, "${it.name} has no IV, error: ${e.message}")
                    e.printStackTrace()
                    true
                }
            } ?: return@withContext

        val restoredFilesDir = context.appRestoredFilesDir

        uris = unencryptedFiles.mapNotNull { file ->
            val destination = File(restoredFilesDir, file.name)
            if (!destination.exists()) {
                file.copyTo(destination)
            }

            val uri = context.contentResolver.getUriFromAbsolutePath(
                absolutePath = destination.absolutePath,
                type =
                    if (destination.secureMimeType()?.startsWith("video") == true) MediaType.Video
                    else MediaType.Image
            )

            Log.d(TAG, "Uri for file ${file.name} is $uri")

            uri
        }
    }

    suspend fun migrateFromUnencrypted(
        onDone: () -> Unit
    ) = withContext(Dispatchers.IO) {
        val mediaItems = uris.mapNotNull { uri ->
            context.contentResolver.getMediaStoreDataFromUri(uri = uri)
        }

        Log.d(TAG, "Creating a backup of the secure folder media...")
        copyImageListToPath(
            list = mediaItems.fastMap {
                it.toSelectedItem()
            },
            context = context,
            destination = context.appRestoredFilesDir,
            overrideDisplayName = { displayName ->
                val extension = displayName.replaceBeforeLast(".", "")

                val name = displayName.replace(extension, ".backup")
                Log.d(TAG, "Final name of file is $name")
                name
            }
        )

        val path = context.appRestoredFilesDir
        albums.add(
            listOf(
                AlbumType.Folder(
                    id = Uuid.random().toString(),
                    name = path.filename(),
                    paths = setOf(path),
                    pinned = true,
                    immichId = null
                )
            )
        )

        Log.d(TAG, "Encrypting secure folder media...")
        LocalSecureManager(
            secureDao = appDatabase.securedItemEntityDao(),
            context = context
        ).moveMediaToSecureFolder(
            list = mediaItems,
            onDone = {
                uris = emptyList()
                onDone()
            }
        )
    }
}

@Composable
fun rememberSecureFolderManager(): SecureFolderMigrationManager {
    val context = LocalContext.current

    return remember(context) {
        SecureFolderMigrationManager(
            context = context,
            appDatabase = MediaDatabase.getInstance(context = context),
            albums = PhotosApplication.appModule.settings.albums
        )
    }
}