package me.hufman.androidautoidrive

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import android.speech.RecognizerIntent
import me.hufman.androidautoidrive.carapp.assistant.AssistantLaunch
import org.junit.Assert.*
import org.junit.Test

class AssistantLaunchTest {
	@Test fun foregroundRetriesOnlyRejectedActionsInOrder() {
		val attempts = mutableListOf<String>()
		assertTrue(AssistantLaunch.start { action ->
			attempts.add(action)
			if (action == Intent.ACTION_VOICE_COMMAND) throw SecurityException()
		})
		assertEquals(listOf(Intent.ACTION_VOICE_COMMAND, RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE), attempts)
	}

	@Test fun deniedActionsStopAfterTheLastFallback() {
		val attempts = mutableListOf<String>()
		assertFalse(AssistantLaunch.start { attempts.add(it); throw SecurityException() })
		assertEquals(listOf(Intent.ACTION_VOICE_COMMAND, RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE, Intent.ACTION_ASSIST), attempts)
	}

	@Test fun notificationWithoutFullScreenAccessStillHasTapTarget() {
		val builder = mock<NotificationCompat.Builder>()
		val target = mock<PendingIntent>()
		AssistantLaunch.configureNotification(builder, target, false)
		verify(builder).setContentIntent(target)
		verify(builder, never()).setFullScreenIntent(target, true)
	}
}
