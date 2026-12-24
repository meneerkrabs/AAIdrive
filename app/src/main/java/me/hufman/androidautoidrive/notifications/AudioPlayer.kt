package me.hufman.androidautoidrive.notifications

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import me.hufman.androidautoidrive.carapp.notifications.TAG
import java.lang.Exception

class AudioPlayer(val context: Context) {
	companion object {
		const val PLAYBACK_DEBOUNCE = 4000L
	}
	var timeLastPlayed = 0L
	val timeSinceLastPlayed: Long
		get() = SystemClock.elapsedRealtime() - timeLastPlayed

	private val audioManager = context.getSystemService(AudioManager::class.java)
	private var duckRequest: AudioFocusRequest? = null
	private var focus: AlertFocus? = null

	// Callbacks may arrive after abandonment. A listener must only ever see its own tone.
	private class AlertFocus : AudioManager.OnAudioFocusChangeListener {
		@Volatile var lost = false
		@Volatile var playing: Ringtone? = null

		override fun onAudioFocusChange(change: Int) {
			if (change < 0) {
				lost = true
				try { playing?.stop() } catch (_: RuntimeException) { /* Already disconnected */ }
			}
		}
	}

	fun prepareRingtone(uri: Uri): Ringtone? {
		if (timeSinceLastPlayed < PLAYBACK_DEBOUNCE) return null
		return try {
			if (audioManager.mode != AudioManager.MODE_NORMAL) return null
			val ringtone = RingtoneManager.getRingtone(context, uri) ?: return null
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
				ringtone.isLooping = false
			}
			ringtone.audioAttributes = AudioAttributes.Builder()
				.setUsage(AudioAttributes.USAGE_MEDIA)
				.setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
				.build()
			ringtone
		} catch (_: RuntimeException) {
			null
		}
	}

	fun playRingtone(ringtone: Ringtone): Boolean {
		try {
			val request = focus ?: return false
			request.playing = ringtone
			if (request.lost || audioManager.mode != AudioManager.MODE_NORMAL) return false
			ringtone.play()
			if (request.lost) return false
			timeLastPlayed = SystemClock.elapsedRealtime()
		} catch (e: Exception) {
			Log.e(TAG, "Error while playing notification sound", e)
			return false
		}
		return true
	}

	@Suppress("DEPRECATION")
	fun requestDuck(): Boolean {
		val listener = AlertFocus()
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			val duckRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).run {
				setAudioAttributes(AudioAttributes.Builder().run {
					setUsage(AudioAttributes.USAGE_MEDIA)
					setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
					build()
				})
				setOnAudioFocusChangeListener(listener)
				setAcceptsDelayedFocusGain(false)
				build()
			}
			// Android can register the listener even on denial. The caller always cleans up in finally.
			this.duckRequest = duckRequest
			focus = listener
			if (audioManager.requestAudioFocus(duckRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
			Thread.sleep(500)   // wait for fadeout before playing notification sound
		} else {
			focus = listener
			if (audioManager.requestAudioFocus(listener, AudioManager.STREAM_MUSIC,
					AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
		}
		return !listener.lost
	}

	@Suppress("DEPRECATION")
	fun releaseDuck() {
		val listener = focus ?: return
		focus = null
		listener.playing = null
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			val duckRequest = this.duckRequest ?: return
			this.duckRequest = null
			try { audioManager.abandonAudioFocusRequest(duckRequest) } catch (_: RuntimeException) { /* Audio service unavailable */ }
		} else {
			try { audioManager.abandonAudioFocus(listener) } catch (_: RuntimeException) { /* Audio service unavailable */ }
		}
	}
}