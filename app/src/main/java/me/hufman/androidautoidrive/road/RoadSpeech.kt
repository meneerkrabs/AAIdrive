package me.hufman.androidautoidrive.road

import android.content.Context
import android.os.Build
import me.hufman.androidautoidrive.CarInformation
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Main-thread owner of one navigation voice. Reset before switching trips. */
class RoadSpeech(context: Context, private val dutch: Boolean, private val onFailure: () -> Unit) {
	private val main = Handler(Looper.getMainLooper())
	private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
	private val prompts = RoadPrompts(dutch)
	private var engine: TextToSpeech? = null
	private var ready = false
	private var closed = false
	private var pending: RoadView? = null
	private var pendingRepeat = false
	private var serial = 0L
	private var active: String? = null
	private var activeLeg = -1

	init {
		// Even a synchronous initialization error must run after the constructor returns.
		try {
			engine = TextToSpeech(context.applicationContext) { status -> main.post { initialize(status) } }
		} catch (_: RuntimeException) {
			main.post { fail() }
		}
	}

	private fun initialize(status: Int) {
		if (closed) return
		val tts = engine ?: return fail()
		val configured = try {
			status == TextToSpeech.SUCCESS &&
				tts.setLanguage(if (dutch) Locale.forLanguageTag("nl-NL") else Locale.UK) >= TextToSpeech.LANG_AVAILABLE &&
				tts.setAudioAttributes(RoadAudio.attributes(RoadAudio.NAV)) == TextToSpeech.SUCCESS &&
				tts.setOnUtteranceProgressListener(listener) == TextToSpeech.SUCCESS
		} catch (_: RuntimeException) {
			false
		}
		if (!configured) return fail()
		ready = true
		val latest = pending
		pending = null
		if (latest != null) submit(latest, pendingRepeat)
	}

	private val listener = object : UtteranceProgressListener() {
		override fun onStart(utteranceId: String) {}
		override fun onDone(utteranceId: String) {
			main.post { if (active == utteranceId) active = null }
		}
		@Deprecated("Required by UtteranceProgressListener")
		override fun onError(utteranceId: String) {
			main.post { if (active == utteranceId) fail() }
		}
	}

	fun update(view: RoadView) = submit(view, false)
	fun repeat(view: RoadView) = submit(view, true)

	private fun submit(view: RoadView, repeat: Boolean) {
		if (closed) return
		val p = view.progress
		if (p.offRoute || p.reroute || view.alert.isNotBlank() || audio.mode != AudioManager.MODE_NORMAL) {
			cancel()
			return
		}
		if (!ready) {
			pendingRepeat = repeat || (pendingRepeat && pending?.progress?.leg == p.leg)
			pending = view
			return
		}
		if (active != null && p.leg > activeLeg) cancel()
		val text = prompts.next(view, repeat) ?: return
		val tts = engine ?: return fail()
		val usage = RoadAudio.usage(CarInformation.isConnected, Build.VERSION.SDK_INT) {
			RoadAudio.outputs(audio, it)
		}
		val configured = RoadAudio.applyUsage(usage) {
			tts.setAudioAttributes(RoadAudio.attributes(it)) == TextToSpeech.SUCCESS
		}
		if (!configured) return fail()
		if (audio.mode != AudioManager.MODE_NORMAL) return cancel()
		val id = (++serial).toString()
		active = id
		activeLeg = p.leg
		val result = try {
			tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
		} catch (_: RuntimeException) {
			TextToSpeech.ERROR
		}
		if (result != TextToSpeech.SUCCESS) fail()
	}

	private fun cancel() {
		pending = null
		pendingRepeat = false
		if (active != null) {
			active = null
			engine?.stop()
		}
	}

	fun reset() {
		cancel()
		prompts.reset()
	}

	fun close() {
		if (closed) return
		closed = true
		reset()
		engine?.shutdown()
		engine = null
	}

	private fun fail() {
		if (closed) return
		close()
		onFailure()
	}
}