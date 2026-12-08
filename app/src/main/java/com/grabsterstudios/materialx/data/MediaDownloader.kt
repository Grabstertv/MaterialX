package com.grabsterstudios.materialx.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Saves a photo (original size) or a video / GIF (best mp4) into the shared gallery through
 * MediaStore: Pictures/MaterialX and Movies/MaterialX. No storage permission is needed for our
 * own inserts on API 29+ (minSdk is 31). HLS-only videos can't be saved as a single file.
 */
class MediaDownloader(private val context: Context, private val http: OkHttpClient) {

    data class Saved(val uri: Uri, val folder: String, val mime: String)

    fun canSave(m: Media): Boolean = when (m.type) {
        MediaType.Photo -> true
        else -> m.videoUrl?.contains(".m3u8") == false
    }

    suspend fun save(m: Media): Saved = withContext(Dispatchers.IO) {
        require(canSave(m)) { "This video can't be saved" }
        val video = m.type != MediaType.Photo
        val url = if (video) m.videoUrl!! else originalPhotoUrl(m.url)
        val ext = if (video) "mp4" else photoExt(m.url)
        val mime = if (video) "video/mp4" else "image/" + (if (ext == "jpg") "jpeg" else ext)
        val folder = (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/MaterialX"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "MaterialX_${System.currentTimeMillis()}.$ext")
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (video) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: error("Couldn't create the file")
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { res ->
                check(res.isSuccessful) { "Download failed (${res.code})" }
                resolver.openOutputStream(uri)!!.use { out -> res.body.byteStream().copyTo(out) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            Saved(uri, folder, mime)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    companion object {
        /** pbs.twimg.com serves the original at name=orig. */
        fun originalPhotoUrl(url: String): String {
            val base = url.substringBefore('?')
            val query = url.substringAfter('?', "").split('&').filter { it.isNotBlank() && !it.startsWith("name=") }
            return base + "?" + (query + "name=orig").joinToString("&")
        }

        fun photoExt(url: String): String {
            val fromQuery = Regex("""[?&]format=(\w+)""").find(url)?.groupValues?.get(1)
            val fromPath = url.substringBefore('?').substringAfterLast('.', "").takeIf { it.length in 3..4 }
            return (fromQuery ?: fromPath ?: "jpg").lowercase()
        }
    }
}
