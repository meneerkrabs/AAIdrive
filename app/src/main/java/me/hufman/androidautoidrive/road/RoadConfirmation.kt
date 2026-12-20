package me.hufman.androidautoidrive.road

import android.app.Activity
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.ConfigurationCompat
import java.util.Locale
import java.util.UUID

internal fun confirmationAnswer(text: String?, confidence: Float?, dutch: Boolean): Boolean? {
	if (confidence == null || confidence !in .8f..1f) return null
	return when (text?.trim()?.lowercase(Locale.ROOT)) {
		"start" -> true
		"ja", "start navigatie" -> true.takeIf { dutch }
		"yes", "start navigation" -> true.takeIf { !dutch }
		"nee" -> false.takeIf { dutch }
		"no" -> false.takeIf { !dutch }
		else -> null
	}
}

private const val TIMEOUT_MS = 30_000L

/** Recognizer results carry no request token. Never reuse a busy launcher, even after cancel. */
internal class ConfirmationTurn(private val now: () -> Long = { System.nanoTime() / 1_000_000 }) {
	class Ticket(val deadline: Long)
	private var current: Ticket? = null
	private var outstanding: Ticket? = null
	private var pending: Pair<Ticket, Boolean?>? = null

	val awaitingRecognizer get() = outstanding?.let { active(it) } == true

	fun begin(): Ticket? {
		cancel()
		if (outstanding != null) return null
		return Ticket(now() + TIMEOUT_MS).also { current = it }
	}

	fun active(ticket: Ticket) = current === ticket && now() < ticket.deadline

	fun listen(ticket: Ticket): Boolean {
		if (!active(ticket) || outstanding != null) return false
		outstanding = ticket
		return true
	}

	fun takeResult(): Ticket? {
		val ticket = outstanding ?: return null
		outstanding = null
		return ticket.takeIf { active(it) }
	}

	fun queueResult(answer: Boolean?) {
		val ticket = takeResult() ?: return
		pending = ticket to answer
	}

	fun deliverIfReady(postResumed: Boolean, deliver: (Boolean?) -> Unit) {
		if (!postResumed) return
		val (ticket, answer) = pending ?: return
		pending = null
		deliver(if (active(ticket)) answer else null)
	}

	fun cancel() {
		current = null
		pending = null
	}
}

/** Construct before STARTED. Only ask for a user-requested destination shown in the dialog. */
internal class RoadConfirmation(
	private val activity: AppCompatActivity,
	private val onAnswer: (Boolean) -> Unit,
	private val onFailure: () -> Unit
) {
	private val main = Handler(Looper.getMainLooper())
	private val turn = ConfirmationTurn { SystemClock.elapsedRealtime() }
	// The activity may construct this helper before its base context is attached.
	private val dutch by lazy { ConfigurationCompat.getLocales(activity.resources.configuration)[0]?.language == "nl" }
	private val locale by lazy { if (dutch) Locale.forLanguageTag("nl-NL") else Locale.UK }
	private var engine: TextToSpeech? = null
	private var postResumed = false
	private var closed = false
	private val foreground get() = postResumed && !closed && !activity.isFinishing && !activity.isDestroyed
	val awaitingRecognizer get() = turn.awaitingRecognizer

	// A recreated activity must never inherit an answer from the previous dialog.
	private val launcher = activity.activityResultRegistry.register(
		"road-confirm-${UUID.randomUUID()}", activity, ActivityResultContracts.StartActivityForResult()
	) { result ->
		val data = result.data
		val answer = if (result.resultCode == Activity.RESULT_OK && data != null) runCatching {
			confirmationAnswer(data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.singleOrNull(),
				data.getFloatArrayExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES)?.singleOrNull(), dutch)
		}.getOrNull() else null
		turn.queueResult(answer)
		turn.deliverIfReady(foreground, ::finish)
	}

	fun onPause() {
		postResumed = false
		if (engine != null) cancel()
	}

	// ON_RESUME can precede RoadActivity's own readiness to accept a reply.
	fun onPostResume() {
		postResumed = true
		turn.deliverIfReady(foreground, ::finish)
	}

	fun ask(label: String) {
		cancel()
		if (!foreground) return
		// Do not truncate a distinguishing part of the destination.
		if (label.isBlank() || label.length > 120 || label.any { it.isISOControl() }) return onFailure()
		val ticket = turn.begin() ?: return onFailure()
		val prompt = if (dutch) "Navigatie naar $label starten? Zeg ja of nee."
			else "Start navigation to $label? Say yes or no."
		main.postDelayed({ finish(null) }, TIMEOUT_MS)
		try {
			engine = TextToSpeech(activity.applicationContext) { status ->
				main.post {
					if (turn.active(ticket) && foreground) {
						if (status == TextToSpeech.SUCCESS) speak(ticket, prompt) else finish(null)
					}
				}
			}
		} catch (_: RuntimeException) { finish(null) }
	}

	private fun speak(ticket: ConfirmationTurn.Ticket, prompt: String) {
		val tts = engine ?: return finish(null)
		val listener = object : UtteranceProgressListener() {
			override fun onStart(utteranceId: String) {}
			override fun onDone(utteranceId: String) {
				main.post { if (engine === tts && foreground && turn.listen(ticket)) recognize() }
			}
			@Deprecated("Required by UtteranceProgressListener")
			override fun onError(utteranceId: String) {
				main.post { if (engine === tts && turn.active(ticket)) finish(null) }
			}
		}
		val started = runCatching {
			tts.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE &&
				tts.setOnUtteranceProgressListener(listener) == TextToSpeech.SUCCESS &&
				tts.speak(prompt, TextToSpeech.QUEUE_FLUSH, null, "confirm") == TextToSpeech.SUCCESS
		}.getOrDefault(false)
		if (!started) finish(null)
	}

	private fun recognize() {
		releaseVoice()
		try {
			launcher.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
				.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
				.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
				.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
				.putExtra(RecognizerIntent.EXTRA_PROMPT, if (dutch) "Ja of nee?" else "Yes or no?"))
		} catch (_: RuntimeException) {
			turn.takeResult()
			finish(null)
		}
	}

	private fun finish(answer: Boolean?) {
		cancel()
		if (!foreground) return
		if (answer == null) onFailure() else onAnswer(answer)
	}

	private fun releaseVoice() {
		val tts = engine ?: return
		engine = null
		runCatching { tts.stop() }
		runCatching { tts.shutdown() }
	}

	fun cancel() {
		turn.cancel()
		main.removeCallbacksAndMessages(null)
		releaseVoice()
	}

	fun close() {
		if (closed) return
		closed = true
		cancel()
		launcher.unregister()
	}
}