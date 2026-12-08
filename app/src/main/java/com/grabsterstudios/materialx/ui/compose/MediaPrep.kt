package com.grabsterstudios.materialx.ui.compose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream

/** Reads picked media for upload, keeping it within X's limits. */
internal object MediaPrep {
    private const val MAX_PHOTO = 5 * 1024 * 1024
    private const val MAX_VIDEO = 512 * 1024 * 1024L

    /** Bytes and MIME type. Photos over 5 MB are scaled down (longest side 4096) and re-encoded as JPEG. */
    fun read(context: Context, uri: Uri, mime: String): Pair<ByteArray, String> {
        val resolver = context.contentResolver
        if (mime.startsWith("video")) {
            val size = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1
            require(size in 0..MAX_VIDEO) { "Videos can be up to 512 MB" }
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Couldn't read the file")
        if (mime.startsWith("video") || mime == "image/gif" || bytes.size <= MAX_PHOTO) return bytes to mime
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { d, info, _ ->
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > 4096) {
                val s = 4096f / longest
                d.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
            }
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        var quality = 90
        var out: ByteArray
        do {
            out = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
            quality -= 10
        } while (out.size > MAX_PHOTO && quality > 40)
        return out to "image/jpeg"
    }
}
