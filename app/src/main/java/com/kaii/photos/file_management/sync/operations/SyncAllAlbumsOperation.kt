package com.kaii.photos.file_management.sync.operations

import android.util.Log
import com.kaii.photos.datastore.AlbumType
import com.kaii.photos.datastore.preferences.SettingsAlbumsListImpl
import com.kaii.photos.domain.Result
import com.kaii.photos.domain.files.FileOperationError
import com.kaii.photos.file_management.sync.handlers.CustomSyncHandler
import com.kaii.photos.file_management.sync.handlers.LocalSyncHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class SyncAllAlbumsOperation @Inject constructor(
    private val albums: SettingsAlbumsListImpl,
    private val syncLocal: LocalSyncHandler,
    private val syncCustom: CustomSyncHandler
) {
    suspend fun execute() {
        albums.get().first()
            .filter {
                it.immichId?.isNotBlank() == true && (it is AlbumType.Folder || it is AlbumType.Custom)
            }
            .forEach { album ->
                try {
                    executeOne(album)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.e("SyncAllAlbumsOperation", "Syncing album ${album.id} failed: ${e.message}", e)
                }
            }
    }

    suspend fun executeOne(album: AlbumType) =
        when (album) {
            is AlbumType.Folder -> syncLocal.sync(album)
            is AlbumType.Custom -> syncCustom.sync(album)
            else -> Result.Success(FileOperationError.Failed)
        }
}