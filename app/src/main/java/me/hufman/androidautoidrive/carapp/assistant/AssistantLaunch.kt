package me.hufman.androidautoidrive.carapp.assistant

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.core.app.NotificationCompat

internal object AssistantLaunch {
	val actions = listOf(Intent.ACTION_VOICE_COMMAND, RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE, Intent.ACTION_ASSIST)

	// A successful dispatch is not proof of listening. Never launch a second activity on a timer.
	fun start(launch: (String) -> Unit): Boolean = actions.any { action ->
		try {
			launch(action)
			true
		} catch (_: ActivityNotFoundException) {
			false
		} catch (_: SecurityException) {
			false
		}
	}

	fun configureNotification(builder: NotificationCompat.Builder, target: PendingIntent, fullScreenAllowed: Boolean) {
		builder.setContentIntent(target)
		if (fullScreenAllowed) builder.setFullScreenIntent(target, true)
	}
}
