package com.kaii.photos.file_management.sync.operations

import android.util.Log
import androidx.core.net.toUri
import com.kaii.photos.database.daos.MediaDao
import com.kaii.photos.database.entities.MediaStoreData
import com.kaii.photos.domain.Result
import com.kaii.photos.domain.files.FileOperationError
import com.kaii.photos.file_management.managers.gateways.MediaStoreGateway
import com.kaii.photos.file_management.sync.ProgressManager
import com.kaii.photos.helpers.calculateSha1Checksum
import io.github.kaii_lb.lavender.immichintegration.clients.AlbumsClient
import io.github.kaii_lb.lavender.immichintegration.clients.AssetsClient
import io.github.kaii_lb.lavender.immichintegration.serialization.assets.AssetBulkUploadCheckDto
import io.github.kaii_lb.lavender.immichintegration.serialization.assets.AssetBulkUploadCheckItem
import io.github.kaii_lb.lavender.immichintegration.serialization.assets.AssetBulkUploadCheckResult
import io.github.kaii_lb.lavender.immichintegration.serialization.assets.AssetMediaCreateDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.datetime.format
import kotlinx.datetime.format.DateTimeComponents
import java.io.File
import javax.inject.Inject
import kotlin.time.Instant
import kotlin.uuid.Uuid

private const val CHUNK_SIZE = 50

class UploadMediaOperation @Inject constructor(
    private val gateway: MediaStoreGateway,
    private val mediaDao: MediaDao,
    private val assetsClient: AssetsClient,
    private val albumsClient: AlbumsClient,
    private val progressManager: ProgressManager
) {
    private data class Uploaded(
        val immichId: Uuid,
        val wasTrashed: Boolean
    )

    suspend fun execute(
        media: List<MediaStoreData>, albumImmichId: String
    ): Result<Unit, FileOperationError> {
        if (media.isEmpty()) return Result.Success(Unit)

        val albumId = Uuid.parse(albumImmichId)
        var allSucceeded = true

        media.chunked(CHUNK_SIZE).forEach { chunk ->
            if (!uploadChunk(chunk, albumId)) allSucceeded = false
        }

        return if (allSucceeded) Result.Success(Unit)
        else Result.Error(FileOperationError.Failed)
    }

    /** uploads [chunk], then immediately adds what made it to the album. returns whether everything succeeded */
    private suspend fun uploadChunk(chunk: List<MediaStoreData>, albumId: Uuid): Boolean {
        val hashes = chunk.associate { item ->
            item.id to (item.hash?.takeIf { it.isNotBlank() } ?: calculateSha1Checksum(File(item.absolutePath)))
        }

        val readable = chunk.filter { hashes[it.id].isNullOrBlank().not() }

        if (readable.size != chunk.size) {
            Log.w(UploadMediaOperation::class.qualifiedName, "Skipping ${chunk.size - readable.size} item(s) with no readable file")
        }

        if (readable.isEmpty()) return true

        val bulkCheck = assetsClient.check(
            AssetBulkUploadCheckDto(
                assets = readable.map {
                    AssetBulkUploadCheckItem(
                        checksum = hashes[it.id]!!,
                        id = it.id.toString()
                    )
                }
            )
        )?.associateBy { it.id }

        if (bulkCheck == null) {
            Log.e(UploadMediaOperation::class.qualifiedName, "Bulk upload check failed for a chunk of ${readable.size} items")
            return false
        }

        val semaphore = Semaphore(permits = 5)
        val results = coroutineScope {
            readable.map { mediaItem ->
                async {
                    semaphore.withPermit {
                        uploadOne(mediaItem, hashes[mediaItem.id]!!, bulkCheck[mediaItem.id.toString()])
                    }
                }
            }.awaitAll()
        }

        val uploaded = results.filterNotNull()
        if (uploaded.isEmpty()) return false

        val trashed = uploaded.filter { it.wasTrashed }.map { it.immichId }
        val restoreSuccess = trashed.isEmpty() || assetsClient.restore(ids = trashed) != null
        val addAssetSuccess = albumsClient.addAssets(albumId = albumId, assetIds = uploaded.map { it.immichId })

        if (!addAssetSuccess) Log.e(UploadMediaOperation::class.qualifiedName, "Failed to add ${uploaded.size} uploaded items to the album")

        return uploaded.size == readable.size && addAssetSuccess && restoreSuccess
    }

    private suspend fun uploadOne(
        mediaItem: MediaStoreData,
        hash: String,
        bulkResponse: AssetBulkUploadCheckResult?
    ): Uploaded? =
        try {
            val assetId = bulkResponse?.assetId ?: assetsClient.upload(
                AssetMediaCreateDto(
                    assetSource = gateway.getAssetSource(uri = mediaItem.uri.toUri()),
                    fileCreatedAt = Instant.fromEpochSeconds(mediaItem.dateTaken).format(DateTimeComponents.Formats.ISO_DATE_TIME_OFFSET),
                    fileModifiedAt = Instant.fromEpochSeconds(mediaItem.dateModified).format(DateTimeComponents.Formats.ISO_DATE_TIME_OFFSET),
                    metadata = emptyList(),
                    filename = mediaItem.displayName
                )
            )?.id?.toString()

            if (assetId == null) {
                Log.e(UploadMediaOperation::class.qualifiedName, "Upload returned no asset for ${mediaItem.displayName}")
                null
            } else {
                mediaDao.linkToImmich(id = mediaItem.id, hash = hash, immichUrl = "/api/assets/$assetId/original")
                progressManager.increaseProgress()

                Uploaded(
                    immichId = Uuid.parse(assetId),
                    wasTrashed = bulkResponse?.isTrashed == true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e(UploadMediaOperation::class.qualifiedName, "Upload failed for ${mediaItem.displayName}: ${e.message}", e)
            null
        }
}
