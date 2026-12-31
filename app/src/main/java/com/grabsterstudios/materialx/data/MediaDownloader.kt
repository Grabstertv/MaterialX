package com.grabsterstudios.materialx.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import android.util.Log
import com.grabsterstudios.materialx.R
import com.grabsterstudios.materialx.data.gif.VideoToGif
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import android.app.PendingIntent
import android.content.Intent
import java.io.FileOutputStream
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * Saves a photo (original size) or a video / GIF into the shared gallery through MediaStore:
 * Pictures/MaterialX and Movies/MaterialX. No storage permission is needed for our own inserts
 * (minSdk 31), and no X Premium: the files are the ones the app already plays.
 *
 * Downloads run in the app's scope, one at a time, so closing the viewer doesn't stop them
 * (D50). Videos take X's largest MP4, streamed to a temp file with real progress and resumed
 * with a Range request if the connection drops. Videos X only offers as HLS are copied into an
 * MP4 by media3 Transformer without re-encoding. Long downloads also show a progress
 * notification. GIFs, which X keeps as silent videos, are turned back into real ones (D91).
 */
class MediaDownloader(
    private val context: Context,
    http: OkHttpClient,
    private val scope: CoroutineScope,
) {
    data class Saved(val uri: Uri, val folder: String, val mime: String)

    sealed interface State {
        /** [fraction] is null until the size is known. */
        data class Running(val fraction: Float?) : State
        data class Done(val saved: Saved) : State
        data class Failed(val message: String) : State
    }

    /** Downloads by media url. Finished ones stay until [clear]. */
    val jobs: StateFlow<Map<String, State>> get() = _jobs
    private val _jobs = MutableStateFlow<Map<String, State>>(emptyMap())
    private val queue = Mutex()

    /** No HTTP cache and a long read timeout: big files shouldn't fill the cache or time out. */
    private val http = http.newBuilder().cache(null).readTimeout(Duration.ofSeconds(60)).build()

    fun canSave(m: Media): Boolean = when (m.type) {
        MediaType.Photo -> true
        else -> m.videoUrl != null || m.hlsUrl != null
    }

    fun clear(url: String) = _jobs.update { it - url }

    private val running = ConcurrentHashMap<String, Job>()

    /** Starts saving [m] unless it's already going. Watch [jobs] for progress. */
    fun start(m: Media) {
        if (_jobs.value[m.url] is State.Running) return
        _jobs.update { it + (m.url to State.Running(null)) }
        val job = scope.launch {
            val result = queue.withLock { runCatching { save(m) { f -> set(m.url, State.Running(f)) } } }
            ensureActive() // cancelled: cancel() already cleared it, report nothing
            set(m.url, result.fold({ State.Done(it) }, { State.Failed(it.message ?: "Couldn't save") }))
        }
        running[m.url] = job
        job.invokeOnCompletion { running.remove(m.url, job) }
    }

    /**
     * Stops saving [url] (D57): the request is dropped, the half-written temp file deleted and the
     * notification taken away; nothing reaches the gallery, and no failure is reported.
     */
    fun cancel(url: String) {
        running.remove(url)?.cancel()
        clear(url)
    }

    /** Updates a download still listed; one cancelled meanwhile stays gone (late progress is dropped). */
    private fun set(url: String, s: State) = _jobs.update { if (url in it) it + (url to s) else it }

    private suspend fun save(m: Media, progress: (Float?) -> Unit): Saved {
        require(canSave(m)) { "This video can't be saved" }
        val video = m.type != MediaType.Photo
        val gif = m.type == MediaType.Gif
        val mp4 = m.videoUrl?.takeUnless { it.contains(".m3u8") }
        val ext = if (video) "mp4" else photoExt(m.url)
        val mime = if (video) "video/mp4" else "image/" + (if (ext == "jpg") "jpeg" else ext)
        val temp = File(context.cacheDir, "download-${System.nanoTime()}.$ext")
        val asGif = File(temp.path + ".gif")
        val notice = ProgressNotice(context, if (gif) "Saving GIF" else if (video) "Saving video" else "Saving photo")
        try {
            val show: (Float?) -> Unit = { f -> progress(f); notice.update(f) }
            // A GIF is downloaded, then converted, which takes longer: one ring for both.
            val report: (Float?) -> Unit = if (gif) ({ f -> show(f?.times(GIF_FETCH)) }) else show
            when {
                !video -> fetch(originalPhotoUrl(m.url), temp, report)
                mp4 != null -> fetchWhole(mp4, temp, report)
                else -> transmux(m.hlsUrl!!, temp, report)
            }
            // X keeps GIFs as silent videos; the gallery gets a real one (D91).
            if (gif) {
                try {
                    VideoToGif.convert(temp, asGif) { f -> show(GIF_FETCH + f * (1 - GIF_FETCH)) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Log.w("MediaDownloader", "GIF conversion failed", e)
                    throw IOException("This phone couldn't convert the GIF")
                }
                return publish(asGif, video = false, "gif", "image/gif").also { notice.finish(it) }
            }
            return publish(temp, video, ext, mime).also { notice.finish(it) }
        } catch (e: Throwable) {
            notice.cancel()
            throw e
        } finally {
            temp.delete()
            asGif.delete()
        }
    }

    /**
     * Downloads a video, repairs X's header mistake ([Mp4Repair]) and makes sure the phone can open
     * it; one it can't is fetched once more, never saved.
     */
    private suspend fun fetchWhole(url: String, out: File, progress: (Float?) -> Unit) {
        repeat(2) { attempt ->
            fetch(url, out, progress)
            val opens = withContext(Dispatchers.IO) {
                runCatching { Mp4Repair.fix(out) }.onFailure { Log.w("MediaDownloader", "repair failed", it) }
                VideoToGif.isWhole(out)
            }
            if (opens) return
            Log.w("MediaDownloader", "broken file (try ${attempt + 1}): ${out.length()} bytes")
            out.delete()
        }
        throw IOException("This phone can't open the file X sent")
    }

    /** Streams [url] into [out], resuming with a Range request after a dropped connection. */
    private suspend fun fetch(url: String, out: File, progress: (Float?) -> Unit) = withContext(Dispatchers.IO) {
        var total = -1L
        var attempt = 0
        while (true) {
            val have = out.length()
            val req = Request.Builder().url(url)
                .header("Referer", "https://x.com/")
                .apply { if (have > 0) header("Range", "bytes=$have-") }
                .build()
            // A blocked read doesn't see cancellation: drop the request itself when cancelled.
            val call = http.newCall(req)
            val watch = launch { try { awaitCancellation() } finally { call.cancel() } }
            try {
                call.execute().use { res ->
                    if (res.code == 416 && total > 0 && have >= total) return@withContext
                    if (!res.isSuccessful) throw HttpFail(res.code)
                    val resumed = res.code == 206
                    if (!resumed && have > 0) RandomAccessFile(out, "rw").use { it.setLength(0) }
                    val length = res.body.contentLength()
                    if (length > 0) total = (if (resumed) have else 0L) + length
                    var written = if (resumed) have else 0L
                    var lastReport = 0L
                    FileOutputStream(out, resumed).use { sink ->
                        res.body.byteStream().use { src ->
                            val buf = ByteArray(64 * 1024)
                            while (isActive) {
                                val n = src.read(buf)
                                if (n < 0) break
                                sink.write(buf, 0, n)
                                written += n
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastReport > 100) { lastReport = now; progress(fraction(written, total)) }
                            }
                        }
                    }
                    if (total > 0 && written < total) throw IOException("Connection closed early")
                    progress(1f)
                    return@withContext
                }
            } catch (e: IOException) {
                ensureActive()
                if (e is HttpFail && e.code in 400..499) throw IOException("Download failed (${e.code})")
                if (++attempt > RETRIES) throw IOException("Download failed: check your connection")
                delay(1000L * attempt)
            } finally {
                watch.cancel()
            }
        }
    }

    private class HttpFail(val code: Int) : IOException("HTTP $code")

    /** HLS-only video: Transformer copies the best stream into an MP4 without re-encoding. */
    @OptIn(UnstableApi::class)
    private suspend fun transmux(hls: String, out: File, progress: (Float?) -> Unit) = withContext(Dispatchers.Main) {
        val holder = ProgressHolder()
        lateinit var transformer: Transformer
        val poller = launch {
            while (isActive) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress(holder.progress / 100f)
                delay(200)
            }
        }
        try {
            suspendCancellableCoroutine { cont ->
                transformer = Transformer.Builder(context)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, result: ExportResult) { cont.resume(Unit) }
                        override fun onError(composition: Composition, result: ExportResult, e: ExportException) {
                            cont.resumeWithException(IOException("Couldn't save this video", e))
                        }
                    })
                    .build()
                cont.invokeOnCancellation { transformer.cancel() }
                transformer.start(MediaItem.Builder().setUri(hls).setMimeType(MimeTypes.APPLICATION_M3U8).build(), out.absolutePath)
            }
            progress(1f)
        } finally {
            poller.cancel()
        }
    }

    private suspend fun publish(file: File, video: Boolean, ext: String, mime: String): Saved = withContext(Dispatchers.IO) {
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
            resolver.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            Saved(uri, folder, mime)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    /** A system progress notification, shown only once a download has run for a while. */
    private class ProgressNotice(private val context: Context, private val title: String) {
        private val started = SystemClock.elapsedRealtime()
        private var shown = false
        private var last = -1

        fun update(f: Float?) {
            if (SystemClock.elapsedRealtime() - started < NOTICE_AFTER_MS || !XNotifications.canPost(context)) return
            val pct = f?.let { (it * 100).toInt() } ?: -1
            if (shown && pct == last) return
            last = pct
            if (!shown) {
                context.getSystemService(NotificationManager::class.java)
                    .createNotificationChannel(NotificationChannel(CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
                shown = true
            }
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
                .setProgress(100, pct.coerceAtLeast(0), pct < 0)
                .build()
            XNotifications.post(context, NOTICE_ID, n)
        }

        fun cancel() { if (shown) NotificationManagerCompat.from(context).cancel(NOTICE_ID) }

        /** After a long download the viewer may be gone, so the notification says it's saved. */
        fun finish(saved: Saved) {
            if (!shown) return
            val open = Intent(Intent.ACTION_VIEW).setDataAndType(saved.uri, saved.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val pi = PendingIntent.getActivity(context, NOTICE_ID, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("Saved to ${saved.folder}")
                .setContentIntent(pi).setAutoCancel(true).setSilent(true)
                .build()
            XNotifications.post(context, NOTICE_ID, n)
        }
    }

    companion object {
        private const val RETRIES = 3
        /** The part of a GIF's progress ring that is the download; the rest is converting it. */
        private const val GIF_FETCH = 0.25f
        private const val NOTICE_AFTER_MS = 5_000L
        private const val NOTICE_ID = 7_301
        private const val CHANNEL = "downloads"

        /** 0..1, or null while the total size isn't known. */
        fun fraction(written: Long, total: Long): Float? =
            if (total <= 0) null else (written.toDouble() / total).toFloat().coerceIn(0f, 1f)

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
