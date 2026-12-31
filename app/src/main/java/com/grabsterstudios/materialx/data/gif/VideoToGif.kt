package com.grabsterstudios.materialx.data.gif

import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/** Turns X's "GIFs" (silent MP4s) back into real ones, and tells a whole video file from a broken one (D91). */
object VideoToGif {
    /** Reads [mp4] and writes it to [out] as a GIF. Throws if the phone can't read the video. */
    suspend fun convert(mp4: File, out: File, progress: (Float) -> Unit) = withContext(Dispatchers.Default) {
        val (times, duration) = frameTimes(mp4)
        if (times.isEmpty()) throw IOException("no frames")
        val video = MediaMetadataRetriever()
        try {
            video.setDataSource(mp4.absolutePath)
            val counted = video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: times.size
            val frames = minOf(counted, times.size)
            val config = MediaMetadataRetriever.BitmapParams().apply { preferredConfig = Bitmap.Config.ARGB_8888 }
            val probe = video.getFrameAtIndex(0, config) ?: throw IOException("the first frame can't be read")
            val plan = GifPlan.of(probe.width, probe.height, times.take(frames), duration)
            // As many at once as fit in about 48 MB: reading on from the middle costs time.
            val batch = (48_000_000 / (probe.width * probe.height * 4)).coerceIn(1, 32)
            probe.recycle()
            out.outputStream().buffered(1 shl 16).use { sink ->
                val gif = GifWriter(sink, plan.width, plan.height)
                val pixels = IntArray(plan.width * plan.height)
                var at = 0
                while (at < frames) {
                    val got = video.getFramesAtIndex(at, minOf(batch, frames - at), config)
                    if (got.isEmpty()) throw IOException("frame $at can't be read")
                    got.forEachIndexed { i, full ->
                        ensureActive()
                        val n = at + i
                        if (n % plan.step == 0) {
                            val small = if (full.width == plan.width && full.height == plan.height) full else Bitmap.createScaledBitmap(full, plan.width, plan.height, true)
                            small.getPixels(pixels, 0, plan.width, 0, 0, plan.width, plan.height)
                            gif.frame(pixels, plan.delays[n / plan.step])
                            if (small !== full) small.recycle()
                            progress((n + 1f) / frames)
                        }
                        full.recycle()
                    }
                    at += got.size
                }
                gif.finish()
            }
        } finally {
            video.release()
        }
    }

    /** When each frame of [file] shows (in order), and when the video ends, in microseconds. */
    private fun frameTimes(file: File): Pair<List<Long>, Long> = reading(file) { ex, format ->
        val times = ArrayList<Long>()
        while (ex.sampleTime >= 0) { times += ex.sampleTime; if (!ex.advance()) break }
        times.sort()
        times to (if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L)
    }

    /** Is [file] a video that can be played to the end? A cut-off or wrong download isn't. */
    fun isWhole(file: File): Boolean = runCatching {
        reading(file) { ex, format ->
            val buffer = ByteBuffer.allocate(if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(1 shl 20, 32 shl 20) else 8 shl 20)
            fun readable() = ex.readSampleData(buffer, 0) > 0
            if (!readable()) return@reading false
            if (format.containsKey(MediaFormat.KEY_DURATION)) ex.seekTo(format.getLong(MediaFormat.KEY_DURATION), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            // From the last full picture to the end, every frame has to be there.
            var ok = readable()
            while (ok && ex.advance()) ok = readable()
            ok
        }
    }.getOrDefault(false)

    private fun <T> reading(file: File, block: (MediaExtractor, MediaFormat) -> T): T {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(file.absolutePath)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                ?: throw IOException("no video in the file")
            ex.selectTrack(track)
            return block(ex, ex.getTrackFormat(track))
        } finally {
            ex.release()
        }
    }
}
