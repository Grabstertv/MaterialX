package com.grabsterstudios.materialx.data

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import com.grabsterstudios.materialx.model.Media
import com.grabsterstudios.materialx.model.VideoVariant
import okhttp3.OkHttpClient
import java.io.File
import com.grabsterstudios.materialx.BuildConfig

/**
 * Every video and GIF player comes from here, so they all load the same way (D49):
 * - X's adaptive HLS playlist when there is one: it starts at a low rung and climbs, instead of
 *   pulling the 1080p file before the first frame. GIFs and videos without HLS get the MP4 that
 *   fits the screen, not the largest.
 * - The app's OkHttp (HTTP/2, pooled connections to video.twimg.com) without its HTTP cache, so
 *   video bytes don't push pictures and API responses out of it.
 * - A 200 MB on-disk video cache: replaying, seeking back and reopening are instant.
 * - Playback starts with 1 s buffered (2 s after a stall) instead of 2.5 s / 5 s, and a dropped
 *   request is retried more times before it counts as an error.
 */
@OptIn(UnstableApi::class)
class VideoPlayers(
    private val context: Context,
    http: OkHttpClient,
    /** A kept post's stored video (D70), played instead of the network copy. */
    private val local: (Media) -> File? = { null },
) {

    private val cache by lazy {
        SimpleCache(File(context.cacheDir, "video"), LeastRecentlyUsedCacheEvictor(CACHE_BYTES), StandaloneDatabaseProvider(context))
    }

    private val sourceFactory by lazy {
        val net = OkHttpDataSource.Factory(http.newBuilder().cache(null).build())
            .setDefaultRequestProperties(mapOf("Referer" to "https://x.com/", "Origin" to "https://x.com"))
        val cached = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(net)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        // DefaultDataSource: file:// (kept videos) from disk, everything else through the cache.
        DefaultMediaSourceFactory(DefaultDataSource.Factory(context, cached)).setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(RETRIES))
    }

    /**
     * Debug only, for timing comparisons: a `video-mode` file in the app's external files folder
     * holding `legacy` (the old player) or `hls` (always the playlist).
     */
    private val debugMode: String?
        get() = if (!BuildConfig.DEBUG) null
        else runCatching { File(context.getExternalFilesDir(null), "video-mode").readText().trim() }.getOrNull()
    private val legacy: Boolean get() = debugMode == "legacy"

    fun player(): ExoPlayer {
        if (legacy) return ExoPlayer.Builder(context).build()
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(sourceFactory)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_MS, RESTART_MS)
                    .build(),
            )
            .build()
    }

    /**
     * What to play for [m] on a [screenW] x [screenH] screen: the MP4 sized for the screen, which
     * starts in one request, or X's HLS playlist when there is no MP4 ([hls] forces either way).
     */
    fun item(m: Media, screenW: Int, screenH: Int, hls: Boolean? = null): MediaItem? {
        if (legacy) {
            val url = m.videoUrl ?: return null
            return MediaItem.Builder().setUri(url).apply { if (url.contains(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }.build()
        }
        local(m)?.let { return MediaItem.fromUri(android.net.Uri.fromFile(it)) }
        val useHls = hls ?: (debugMode == "hls" || m.variants.isEmpty())
        val playlist = m.hlsUrl?.takeIf { useHls }
        if (playlist != null) return MediaItem.Builder().setUri(playlist).setMimeType(MimeTypes.APPLICATION_M3U8).build()
        val url = VideoVariant.forScreen(m.variants, screenW, screenH)?.url ?: m.videoUrl ?: return null
        return MediaItem.Builder().setUri(url)
            .apply { if (url.contains(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()
    }

    /**
     * If the chosen source fails (X sometimes 403s a file or serves a broken playlist rung), carry
     * on from the same spot with the other one, MP4 or HLS, instead of showing an error. Once.
     */
    fun fallBack(player: ExoPlayer, m: Media, screenW: Int, screenH: Int): Player.Listener {
        var used = false
        return object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (used || m.hlsUrl == null || local(m) != null || m.variants.isEmpty() || legacy) return
                used = true
                val wasHls = player.currentMediaItem?.localConfiguration?.mimeType == MimeTypes.APPLICATION_M3U8
                val at = player.currentPosition.takeIf { it != C.TIME_UNSET } ?: 0L
                item(m, screenW, screenH, hls = !wasHls)?.let {
                    player.setMediaItem(it, at)
                    player.prepare()
                }
            }
        }
    }

    private companion object {
        const val CACHE_BYTES = 200L * 1024 * 1024
        const val MIN_BUFFER_MS = 15_000
        const val MAX_BUFFER_MS = 50_000
        const val START_MS = 1_000
        const val RESTART_MS = 2_000
        const val RETRIES = 6
    }
}
