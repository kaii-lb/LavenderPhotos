package com.kaii.photos.helpers

import android.content.Context
import android.webkit.MimeTypeMap
import java.io.File
import java.nio.file.Files

fun File.secureThumbnailImage(context: Context) = File(context.appSecureThumbnailCacheDir, "$nameWithoutExtension.png")
fun File.secureVideoThumbnailImage(context: Context) = File(context.appSecureFolderVideoThumbnailDir, "$nameWithoutExtension.png")

fun File.secureDecryptCacheFile(context: Context) = File(context.appSecureThumbnailCacheDir, "${nameWithoutExtension}-decrypt.${extension}")
fun File.secureDecryptVideoFile(context: Context) = File(context.appSecureVideoCacheDir, name)

/**
 * A non-colliding destination in the secure folder for [originalName]. Two source files can share a
 * basename (e.g. DCIM/a/IMG_001.jpg and Pictures/b/IMG_001.jpg); without this the second would
 * overwrite the first's ciphertext and leave its db row pointing at the wrong bytes. Suffixes the
 * stem (`IMG_001_1.jpg`) until the path is free; thumbnail names derive from this so they stay in sync.
 */
fun uniqueSecureDestination(context: Context, originalName: String): File {
    val dir = File(context.appSecureFolderDir)
    val candidate = File(dir, originalName)
    if (!candidate.exists()) return candidate

    val stem = candidate.nameWithoutExtension
    val ext = candidate.extension.let { if (it.isEmpty()) "" else ".$it" }
    var i = 1
    while (true) {
        val next = File(dir, "${stem}_$i$ext")
        if (!next.exists()) return next
        i++
    }
}

/** Returns the mimetype for a secure folder file */
fun File.secureMimeType(): String? {
    var mimeType = try {
        Files.probeContentType(toPath())
    } catch (_: Throwable) {
        null
    }

    if (mimeType == null) mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase())

    if (mimeType == null) mimeType = when (extension.lowercase()) {
        "avif" -> "image/avif"
        "jxl" -> "image/jxl"
        "heic", "heif" -> "image/heic"
        else -> null
    }

    return mimeType
}