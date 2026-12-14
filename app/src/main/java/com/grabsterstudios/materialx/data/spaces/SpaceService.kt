package com.grabsterstudios.materialx.data.spaces

import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.grabsterstudios.materialx.MaterialXApp

/**
 * Hosts the playing Space's media session (D72): Media3 keeps the service in the foreground with
 * a media notification while it plays, and lets it go when it pauses or stops.
 */
class SpaceService : MediaSessionService() {
    private val spaces get() = (application as MaterialXApp).container.spaces

    override fun onCreate() {
        super.onCreate()
        spaces.session?.let { addSession(it) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = spaces.session

    /** Swiped away from Recents while paused: nothing left to play, so stop. */
    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        val player = spaces.session?.player
        if (player == null || !player.playWhenReady) { spaces.stop(); stopSelf() }
    }
}
