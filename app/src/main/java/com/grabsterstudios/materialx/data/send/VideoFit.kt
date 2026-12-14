package com.grabsterstudios.materialx.data.send

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Fits a video to what X accepts before it's uploaded. X refuses videos above 75 fps (60 plus its allowed 15: "Framerate
 * too large: Maximum fps: 60, allowed deviation: 15", error 324), and phones record at 90–120 fps
 * (slow motion, smooth video modes). Those are converted to 60 fps on the phone first; everything
 * else is uploaded untouched.
 */
object VideoFit {
    const val MAX_FPS = 60f
    /** X's own "allowed deviation": up to 75 fps goes through as is. */
    const val TOLERANCE = 15f

    /** True when X would refuse [fps]: above 75 (60 plus X's allowed 15; 1 kept as margin). */
    fun tooFast(fps: Float?): Boolean = fps != null && fps > MAX_FPS + TOLERANCE - 1f

    /** The bits per second of [bytes] over [durationMs]: what the converted copy aims for. */
    fun bitrate(bytes: Long, durationMs: Long): Int? =
        if (bytes <= 0 || durationMs <= 0) null else (bytes * 8_000 / durationMs).coerceIn(500_000, 40_000_000).toInt()

    /** The video's frame rate, from its track (or frame count ÷ length); null when unknown. */
    fun frameRate(file: File): Float? {
        runCatching {
            val ex = MediaExtractor()
            try {
                ex.setDataSource(file.absolutePath)
                for (i in 0 until ex.trackCount) {
                    val f = ex.getTrackFormat(i)
                    if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") != true || !f.containsKey(MediaFormat.KEY_FRAME_RATE)) continue
                    val fps = runCatching { f.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrNull()
                        ?: runCatching { f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrNull()
                    if (fps != null && fps > 0) return fps
                }
            } finally { ex.release() }
        }
        return runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.absolutePath)
                val frames = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toFloatOrNull()
                if (frames != null && ms != null && ms > 0) frames / (ms / 1000f) else null
            } finally { r.release() }
        }.getOrNull()
    }

    /** [input] as a 60 fps MP4 in [out] (frames dropped, picture and sound kept). */
    @OptIn(UnstableApi::class)
    suspend fun to60(context: Context, input: File, out: File) = withContext(Dispatchers.Main) {
        // Same bitrate as the original: left alone, the encoder picked ~3x and the upload grew to match.
        val ms = runCatching {
            MediaMetadataRetriever().let { r -> try { r.setDataSource(input.absolutePath); r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() } finally { r.release() } }
        }.getOrNull() ?: 0L
        val bps = bitrate(input.length(), ms)
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(input)))
            .setEffects(Effects(emptyList(), listOf(FrameDropEffect.createDefaultFrameDropEffect(MAX_FPS))))
            .build()
        suspendCancellableCoroutine { cont ->
            val transformer = Transformer.Builder(context)
                .apply {
                    if (bps != null) setEncoderFactory(
                        DefaultEncoderFactory.Builder(context)
                            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bps).build())
                            .build(),
                    )
                }
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, result: ExportResult) { cont.resume(Unit) }
                    override fun onError(composition: Composition, result: ExportResult, e: ExportException) {
                        cont.resumeWithException(IOException("Couldn't convert this video to 60 fps for X", e))
                    }
                })
                .build()
            cont.invokeOnCancellation { transformer.cancel() }
            transformer.start(item, out.absolutePath)
        }
    }
}
