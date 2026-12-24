package me.hufman.androidautoidrive.music

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.music.controllers.GenericMusicAppController
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Real transport commands to a local MediaSession, without audio output or Spotify access. */
@RunWith(AndroidJUnit4::class)
class MediaJourneyTest {
    @Test fun driverResumesBeforeTheQueuedPauseReachesThePlayer() {
        org.junit.Assume.assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish"))
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        val main = Handler(Looper.getMainLooper())
        val commands = LinkedBlockingQueue<String>()
        lateinit var session: MediaSessionCompat
        lateinit var controller: MusicController
        fun state(value: Int) = session.setPlaybackState(PlaybackStateCompat.Builder()
            .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE)
            .setState(value, 0L, 1f).build())
        inst.runOnMainSync {
            session = MediaSessionCompat(context, "drive-journey")
            session.setCallback(object : MediaSessionCompat.Callback() {
                override fun onPause() { commands.add("pause") }
                override fun onPlay() { commands.add("play") }
                override fun onSkipToNext() { commands.add("next") }
            }, main)
            session.isActive = true
            state(PlaybackStateCompat.STATE_PLAYING)
            controller = MusicController(context, main)
            controller.currentAppController = GenericMusicAppController(context, session.controller, null)
        }
        try {
            inst.runOnMainSync {
                controller.pause()
                controller.play()
                // FIFO barrier: no guessed delay to conclude the obsolete pause never arrived.
                main.post { session.controller.transportControls.skipToNext() }
            }
            assertEquals("next", commands.poll(8, TimeUnit.SECONDS))
            inst.runOnMainSync { controller.pause() }
            assertEquals("pause", commands.poll(8, TimeUnit.SECONDS))
            inst.runOnMainSync {
                state(PlaybackStateCompat.STATE_PAUSED)
                controller.play()
            }
            assertEquals("play", commands.poll(8, TimeUnit.SECONDS))
        } finally {
            inst.runOnMainSync {
                controller.disconnectApp(false)
                session.release()
            }
        }
    }
}
