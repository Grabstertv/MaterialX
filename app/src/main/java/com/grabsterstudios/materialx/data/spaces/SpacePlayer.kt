package com.grabsterstudios.materialx.data.spaces

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.session.MediaSession
import com.grabsterstudios.materialx.MainActivity
import com.grabsterstudios.materialx.model.Space
import com.grabsterstudios.materialx.model.SpaceState
import com.grabsterstudios.materialx.network.XRepository
import com.grabsterstudios.materialx.network.space
import com.grabsterstudios.materialx.network.spaceStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/**
 * The one Space playing (D72). It owns the player and its media session; [SpaceService] only
 * hosts that session, so the Space keeps going with the app in the background and shows a media
 * notification and lock-screen controls. The mini-player and the Space page read [now].
 */
@OptIn(UnstableApi::class)
class SpacePlayer(
    private val context: Context,
    private val http: OkHttpClient,
    private val repo: XRepository,
    private val scope: CoroutineScope,
) {
    /** What's playing: the Space (refreshed while live), and the player's own state. */
    data class Now(
        val space: Space,
        val live: Boolean,
        val playing: Boolean = false,
        val loading: Boolean = true,
        val error: String? = null,
    )

    private val _now = MutableStateFlow<Now?>(null)
    val now: StateFlow<Now?> = _now

    private var player: ExoPlayer? = null
    internal var session: MediaSession? = null
        private set
    private var refresh: Job? = null
    private var start: Job? = null

    private val known = java.util.concurrent.ConcurrentHashMap<String, Space>()

    /** [id]'s details: from memory when seen in the last minute (cards), else from X. */
    suspend fun load(id: String, fresh: Boolean = false): Space? {
        if (!fresh) known[id]?.let { return it }
        return runCatching { repo.space(id) }.getOrNull()?.also { known[id] = it }
    }

    /** What's already known about [id], without asking X. */
    fun cached(id: String): Space? = known[id]

    /** Position and length of a replay (ms); 0 for a live Space. */
    val position: Long get() = player?.currentPosition ?: 0
    val duration: Long get() = player?.duration?.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0

    /** Plays [space]: the live audio, or its replay. Another Space playing stops first. */
    fun play(space: Space) {
        val current = _now.value
        if (current?.space?.id == space.id && player != null) { player?.play(); return }
        stop()
        _now.value = Now(space, live = space.state == SpaceState.Live)
        start = scope.launch {
            val key = space.mediaKey
            val stream = runCatching { key?.let { repo.spaceStream(it) } }.getOrNull()
            if (stream == null) { _now.update { it?.copy(loading = false, error = "Couldn't reach this Space's audio") }; return@launch }
            val p = buildPlayer()
            p.setMediaItem(
                MediaItem.Builder()
                    .setUri(stream.url)
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(space.title)
                            .setArtist(space.host?.let { "${it.name} · Space" } ?: "Space")
                            .setArtworkUri(space.host?.avatarUrl?.toUri())
                            .build(),
                    )
                    .build(),
            )
            p.prepare()
            p.play()
            _now.update { it?.copy(live = stream.live) }
            context.startService(Intent(context, SpaceService::class.java))
            if (stream.live) refresh = scope.launch { refreshWhileLive(space.id) }
        }
    }

    fun toggle() {
        val p = player ?: return _now.value?.space?.let(::play) ?: Unit
        if (p.isPlaying) p.pause() else { if (p.playbackState == Player.STATE_IDLE) p.prepare(); p.play() }
    }

    fun seekBy(ms: Long) { player?.let { it.seekTo((it.currentPosition + ms).coerceIn(0, duration.takeIf { d -> d > 0 } ?: Long.MAX_VALUE)) } }
    fun seekTo(ms: Long) { player?.seekTo(ms) }

    /** Stops and forgets the Space (close on the mini-player, or the notification dismissed). */
    fun stop() {
        start?.cancel(); refresh?.cancel()
        session?.release(); session = null
        player?.release(); player = null
        _now.value = null
        context.stopService(Intent(context, SpaceService::class.java))
    }

    /** New listener counts and speakers every 20 s; an ended Space stops. */
    private suspend fun refreshWhileLive(id: String) {
        while (scope.isActive) {
            delay(REFRESH_MS)
            val fresh = runCatching { repo.space(id) }.getOrNull() ?: continue
            _now.update { it?.copy(space = fresh) }
            if (fresh.state == SpaceState.Ended || fresh.state == SpaceState.Canceled) {
                _now.update { it?.copy(live = false, playing = false, error = "This Space has ended") }
                player?.pause()
                return
            }
        }
    }

    private fun buildPlayer(): ExoPlayer {
        player?.let { return it }
        val source = HlsMediaSource.Factory(
            OkHttpDataSource.Factory(http.newBuilder().cache(null).build())
                .setDefaultRequestProperties(mapOf("Referer" to "https://x.com/", "Origin" to "https://x.com")),
        )
        val p = ExoPlayer.Builder(context)
            .setMediaSourceFactory(source)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { _now.update { it?.copy(playing = isPlaying) } }
            override fun onPlaybackStateChanged(state: Int) {
                _now.update { it?.copy(loading = state == Player.STATE_BUFFERING) }
            }
            override fun onPlayerError(error: PlaybackException) {
                _now.update { it?.copy(loading = false, playing = false, error = "The audio stopped. Tap play to try again.") }
            }
        })
        player = p
        // Tapping the notification opens the Space's page.
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(Intent.ACTION_VIEW, "https://x.com/i/spaces/${_now.value?.space?.id}".toUri(), context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(context, p).setId("space").setSessionActivity(open).build()
        return p
    }

    private companion object {
        const val REFRESH_MS = 20_000L
    }
}
