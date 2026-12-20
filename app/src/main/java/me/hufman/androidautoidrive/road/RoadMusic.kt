package me.hufman.androidautoidrive.road

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import me.hufman.androidautoidrive.notifications.NotificationListenerServiceImpl

/** Main-thread bridge. Only an explicit driver command may invoke transport controls. */
internal class RoadMusic(context: Context, private val changed: (String, Boolean) -> Unit) {
    companion object {
        fun <T> spotify(sessions: List<T>, packageName: (T) -> String?) =
            sessions.firstOrNull { packageName(it) == "com.spotify.music" }

        fun sameSession(displayed: Any?, active: Any?) = displayed != null && displayed == active

        private val separators = Regex("""[\p{Z}\p{Cc}\p{Cf}]+""")

        fun label(artist: String?, title: String?): String = listOfNotNull(artist, title)
            .map {
                val clean = it.take(256).replace(separators, " ").trim()
                clean.take(58).dropLastWhile { ch -> ch.isHighSurrogate() }.trimEnd()
            }
            .filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val access = ComponentName(context, NotificationListenerServiceImpl::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var listening = false
    private var controller: MediaController? = null
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { refresh() }
    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onSessionDestroyed() {
            detach()
            refresh()
        }
    }

    fun start() {
        if (!listening) {
            if (manager == null) return changed("", false)
            try {
                manager.addOnActiveSessionsChangedListener(sessions, access, main)
                listening = true
            } catch (_: RuntimeException) {
                return changed("", false)
            }
        }
        refresh()
    }

    fun close() {
        listening = false
        detach()
        try {
            manager?.removeOnActiveSessionsChangedListener(sessions)
        } catch (_: RuntimeException) { /* Access may already be revoked. */ }
    }

    private fun detach() {
        val old = controller ?: return
        controller = null
        try {
            old.unregisterCallback(callback)
        } catch (_: RuntimeException) { /* Session may already be gone. */ }
    }

    fun setPlaying(play: Boolean) = refresh { player ->
        when (player.playbackState?.state) {
            PlaybackState.STATE_PLAYING -> if (!play) player.transportControls.pause()
            PlaybackState.STATE_PAUSED, PlaybackState.STATE_STOPPED -> if (play) player.transportControls.play()
            else -> Unit
        }
    }

    fun next() = refresh { it.transportControls.skipToNext() }
    fun previous() = refresh { it.transportControls.skipToPrevious() }

    private fun refresh(command: ((MediaController) -> Unit)? = null) {
        if (!listening || manager == null) return
        val text: String
        val playing: Boolean
        try {
            // Recheck access and identity even if a session-change callback is still queued.
            val active = spotify(manager.getActiveSessions(access)) { it.packageName }
            if (!sameSession(controller?.sessionToken, active?.sessionToken)) {
                detach()
                controller = active
                active?.registerCallback(callback, main)
            } else if (active != null) {
                command?.invoke(active)
            }
            val metadata = active?.metadata
            text = label(metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
                metadata?.getString(MediaMetadata.METADATA_KEY_TITLE))
            playing = active?.playbackState?.state == PlaybackState.STATE_PLAYING
        } catch (_: RuntimeException) {
            close()
            return changed("", false)
        }
        changed(text, playing)
    }
}