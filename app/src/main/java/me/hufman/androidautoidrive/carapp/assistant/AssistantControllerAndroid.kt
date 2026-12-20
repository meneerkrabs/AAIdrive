package me.hufman.androidautoidrive.carapp.assistant

import android.Manifest
import android.speech.RecognizerIntent
import android.widget.Toast
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import me.hufman.androidautoidrive.ApplicationCallbacks
import me.hufman.androidautoidrive.PhoneAppResources
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.utils.PackageManagerCompat.queryIntentActivitiesCompat
import me.hufman.androidautoidrive.utils.Utils

open class AssistantControllerAndroid(val context: Context, val phoneAppResources: PhoneAppResources): AssistantController {
	companion object {
		val TAG = "AssistantController"

		val NOTIFICATION_ID = 20506
		val NOTIFICATION_CHANNEL_ID = "AssistantLauncher"

		fun getVoiceIntent(): Intent {
			return Intent(Intent.ACTION_VOICE_COMMAND)
		}
	}

	init {
		createNotificationChannel()
	}

	private fun createNotificationChannel() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			val channel = NotificationChannel(NOTIFICATION_CHANNEL_ID,
					context.getString(R.string.notification_channel_assistant),
					NotificationManager.IMPORTANCE_HIGH)
			channel.setSound(null, null)

			val notificationManager = context.getSystemService(NotificationManager::class.java)
			notificationManager.createNotificationChannel(channel)
		}
	}

	override fun getAssistants(): Set<AssistantAppInfo> {
		val intent = getVoiceIntent()
		val resolved = context.packageManager.queryIntentActivitiesCompat(intent, 0)
		resolved.forEach {
			Log.i(TAG, "Found voice assistant: ${it.activityInfo.packageName}")
		}
		return resolved.map {
			val appInfo = it.activityInfo.applicationInfo
			val name = context.packageManager.getApplicationLabel(appInfo).toString()
			AssistantAppInfo(name, phoneAppResources.getAppIcon(appInfo.packageName), appInfo.packageName)
		}.toSet()
	}

	/**
	 * Triggers this given assistant in the appropriate manner for this version of Android
	 */
	override fun triggerAssistant(assistant: AssistantAppInfo) {
		fun request(action: String) = Intent(action).setPackage(assistant.packageName).addFlags(FLAG_ACTIVITY_NEW_TASK).apply {
			if (action == RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE) {
				// The phone may be locked by the time the pending intent is delivered.
				putExtra(RecognizerIntent.EXTRA_SECURE, true)
			}
		}
		if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P || ApplicationCallbacks.visibleWindows.toInt() > 0) {
			val started = AssistantLaunch.start { context.applicationContext.startActivity(request(it)) }
			if (!started) android.os.Handler(context.mainLooper).post {
				Toast.makeText(context, R.string.assistant_launch_failed, Toast.LENGTH_LONG).show()
			}
		} else {
			val targets = AssistantLaunch.actions.map(::request).filter { intent ->
				context.packageManager.queryIntentActivitiesCompat(intent, PackageManager.MATCH_DEFAULT_ONLY).any {
					it.activityInfo.exported && it.activityInfo.packageName == assistant.packageName &&
						(it.activityInfo.permission?.let(context::checkSelfPermission) ?: PackageManager.PERMISSION_GRANTED) == PackageManager.PERMISSION_GRANTED
				}
			}
			if (targets.isNotEmpty()) notifyAssistant(assistant, targets)
		}
	}

	private fun notifyAssistant(assistant: AssistantAppInfo, targets: List<Intent>) {
		fun pending(intent: Intent) = PendingIntent.getActivity(context.applicationContext, 0, intent,
			PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
		val fullScreenAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
		} else {
			context.checkSelfPermission(Manifest.permission.USE_FULL_SCREEN_INTENT) == PackageManager.PERMISSION_GRANTED
		}

		val notificationBuilder = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
				.setAutoCancel(true)
				.setSmallIcon(R.drawable.ic_notify)
				.setLargeIcon(Utils.getBitmap(assistant.icon, 192, 192))
				.setContentTitle(context.getString(R.string.notification_assistant_tap, assistant.name))
				.setContentText(context.getString(R.string.assistant_tap_parked))
				.setPriority(NotificationCompat.PRIORITY_HIGH)
				.setTimeoutAfter(30000)
		AssistantLaunch.configureNotification(notificationBuilder, pending(targets.first()), fullScreenAllowed)
		targets.drop(1).firstOrNull { it.action == RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE }?.let {
			notificationBuilder.addAction(R.drawable.ic_notify, context.getString(R.string.assistant_voice_search), pending(it))
		}
		if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
			NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notificationBuilder.build())
		}
	}

	fun getSettingsIntent(assistant: AssistantAppInfo): Intent? {
		val possibleIntents = when(assistant.packageName) {
			"com.google.android.googlequicksearchbox" -> listOf(
					Intent(Intent.ACTION_MAIN).setPackage(assistant.packageName).setComponent(ComponentName(
							assistant.packageName,
							"com.google.android.apps.gsa.settingsui.VoiceSearchPreferences"
					)),
					Intent(Intent.ACTION_MAIN).setPackage(assistant.packageName))
			else -> listOf(
					Intent(Intent.ACTION_MAIN).setPackage(assistant.packageName))
		}
		return possibleIntents.firstOrNull {
			it.resolveActivity(context.packageManager) != null
		}
	}
	override fun supportsSettings(assistant: AssistantAppInfo): Boolean {
		return getSettingsIntent(assistant) != null
	}

	override fun openSettings(assistant: AssistantAppInfo) {
		getSettingsIntent(assistant)?.let {
			try {
				context.startActivity(it)
			} catch (e: ActivityNotFoundException) {
				Log.w(TAG, "Assistant Settings Intent failed", e)
			}
		}
	}
}