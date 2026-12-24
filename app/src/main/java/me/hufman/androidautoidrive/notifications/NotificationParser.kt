package me.hufman.androidautoidrive.notifications

import android.app.Notification
import android.app.NotificationManager
import android.app.Person
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat.*
import me.hufman.androidautoidrive.BuildConfig
import me.hufman.androidautoidrive.PhoneAppResources
import me.hufman.androidautoidrive.PhoneAppResourcesAndroid
import me.hufman.androidautoidrive.UnicodeCleaner
import me.hufman.androidautoidrive.utils.getParcelableArrayCompat
import me.hufman.androidautoidrive.utils.getParcelableCompat

class NotificationParser(val notificationManager: NotificationManager, val phoneAppResources: PhoneAppResources, val remoteViewInflater: (RemoteViews) -> View) {
	/**
	 * Any package names that should not trigger popups
	 * Spotify, for example, shows a notification that another app is controlling it
	 */
	val SUPPRESSED_POPUP_PACKAGES = setOf("com.spotify.music")
	/** Any notification levels that should not show popups */
	val SUPPRESSED_POPUP_IMPORTANCES = setOf(IMPORTANCE_LOW, IMPORTANCE_MIN, IMPORTANCE_NONE)

	val TAG = "NotificationParser"

	companion object {
		private val NAVIGATION_PACKAGES = setOf("com.google.android.apps.maps", "com.waze", "nl.flitsmeister",
				"pl.neptis.yanosik.mobi.android")
		private const val MESSAGING_STYLE = "android.app.Notification\$MessagingStyle"

		fun getInstance(context: Context): NotificationParser {
			val notificationManager = context.getSystemService(NotificationManager::class.java)
			val phoneAppResources = PhoneAppResourcesAndroid(context)
			val remoteViewInflater: (RemoteViews) -> View = { it.apply(context, null) }
			return NotificationParser(notificationManager, phoneAppResources, remoteViewInflater)
		}

		@Suppress("DEPRECATION")
		fun dumpNotification(title: String, sbn: StatusBarNotification, ranking: NotificationListenerService.Ranking?) {
			val extras = sbn.notification.extras
			val details = extras?.keySet()?.map { "  ${it}=>${extras.get(it)}" }?.joinToString("\n") ?: ""
			Log.i(NotificationListenerServiceImpl.TAG, "$title from ${sbn.packageName}: ${extras?.get("android.title")} with the keys:\n$details")
			Log.i(NotificationListenerServiceImpl.TAG, "Ranking: isAmbient:${ranking?.isAmbient} matchesFilter:${ranking?.matchesInterruptionFilter()}")
		}
		@Suppress("DEPRECATION")
		fun dumpMessage(title: String, bundle: Bundle) {
			val details = bundle.keySet()?.map { key -> "  ${key}=>${bundle.get(key)}" }?.joinToString("\n") ?: ""
			Log.i(NotificationListenerServiceImpl.TAG, "$title $details")
		}
	}
	/**
	 * Runs this block if the phone is Oreo or newer
	 */
	/**
	 * Summarize an Android Notification into what should be shown in the car
	 */
	fun summarizeNotification(sbn: StatusBarNotification, ranking: NotificationListenerService.Ranking? = null): CarNotification {
		val parsed = summarizeContent(sbn, getNotificationSound(sbn.notification, ranking))
		if (!isNavigation(sbn)) return parsed

		// RHMI shows the title and only the last body line. Keep the provider's localized
		// instructions, distance and arrival time together, including custom RemoteViews.
		val lines = navigationLines(sbn.notification.extras, parsed.text)
		return CarNotification(parsed.packageName, parsed.key, parsed.appName, parsed.icon,
				parsed.isClearable, parsed.actions, lines.firstOrNull().orEmpty(), lines.drop(1).joinToString(" · "),
				parsed.appIcon, parsed.sidePicture, parsed.picture, parsed.pictureUri, null, isNavigation = true)
	}

	private fun isNavigation(sbn: StatusBarNotification): Boolean =
			sbn.packageName in NAVIGATION_PACKAGES && sbn.notification.category == Notification.CATEGORY_NAVIGATION

	@Suppress("DEPRECATION")
	private fun navigationLines(extras: Bundle, customText: String? = null): List<String> {
		val fields = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TITLE_BIG, Notification.EXTRA_TEXT,
				Notification.EXTRA_BIG_TEXT).map { extras.getCharSequence(it) } +
				extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty().toList() +
				listOf(customText, extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
						extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT), extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
		return fields.filterNotNull().flatMap { it.lines() }.map { UnicodeCleaner.clean(it).trim() }
				.filter { it.isNotEmpty() }.distinct()
	}

	private fun notificationTitle(extras: Bundle): String? {
		val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
		if (title.isNullOrBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
				extras.getString(Notification.EXTRA_TEMPLATE) == MESSAGING_STYLE) {
			return extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.takeIf { it.isNotBlank() }
		}
		return title
	}

	private fun summarizeContent(sbn: StatusBarNotification, soundUri: Uri?): CarNotification {
		var title = notificationTitle(sbn.notification.extras)
		var text:String? = null
		var summary:String? = null
		val extras = sbn.notification.extras
		val appName = phoneAppResources.getAppName(sbn.packageName)
		val appIcon = phoneAppResources.getIconDrawable(sbn.notification.smallIcon)
		var icon = appIcon
		var sidePicture: Drawable? = null
		var picture: Drawable? = null
		var pictureUri: String? = null

		if (sbn.notification.getContentView() != null) {
			val parsed = summarizedCustomNotification(sbn, soundUri)
			if (parsed != null) {
				return parsed
			}
		}

		// get the main title and text
		extras.getCharSequence(Notification.EXTRA_TEXT)?.let { text = it.toString() }

		// full expanded view, like an email body
		extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.let { title = it.toString() }
		extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.let { text = it.toString() }
		extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.let { summary = it.toString() }
		extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.let { text = it.joinToString("\n") }

		// icon handling
		extras.getParcelableCompat(NotificationCompat.EXTRA_LARGE_ICON, Parcelable::class.java)?.also { largeIcon ->
			// the picture on the side of a notification
			when (largeIcon) {
				is Icon -> phoneAppResources.getIconDrawable(largeIcon).also {
					icon = it
					sidePicture = it
				}
				is Bitmap -> phoneAppResources.getBitmapDrawable(largeIcon).also {
					icon = it
					sidePicture = it
				}
			}
		}
		extras.getParcelableCompat(NotificationCompat.EXTRA_LARGE_ICON_BIG, Parcelable::class.java)?.also { largeIcon ->
			// the picture on the side of a notification, when expanded
			when (largeIcon) {
				is Icon -> phoneAppResources.getIconDrawable(largeIcon).also {
					icon = it
					sidePicture = it
				}
				is Bitmap -> phoneAppResources.getBitmapDrawable(largeIcon).also {
					icon = it
					sidePicture = it
				}
			}
		}

		// maybe a picture too
		extras.getParcelableCompat(NotificationCompat.EXTRA_PICTURE, Parcelable::class.java)?.let {
			if (it is Bitmap) picture = phoneAppResources.getBitmapDrawable(it)
		}

		// some extra handling for special notifications
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
				extras.getString(Notification.EXTRA_TEMPLATE) == MESSAGING_STYLE) {
			val parsed = summarizeMessagingNotification(sbn)
			if (parsed.text.isNotBlank()) text = parsed.text
			parsed.icon?.let { phoneAppResources.getIconDrawable(it) }?.also {
				icon = it
				sidePicture = it
			}
			pictureUri = parsed.pictureUri
		}

		// use the summary if the text is empty
		text = text ?: summary

		// clean out any emoji from the notification
		title = title?.let { UnicodeCleaner.clean(it) }
		text = text?.let { UnicodeCleaner.clean(it) }

		val actions = sbn.notification.actions
				?.filter {it.title?.isNotBlank() == true}
				?.map { CarNotification.Action.parse(it) } ?: emptyList()


		val summarized = CarNotification(sbn.packageName, sbn.key, appName, icon, sbn.isClearable, actions,
				title ?: "", text?.trim() ?: "",
				appIcon, sidePicture, picture, pictureUri, soundUri)
		return summarized
	}

	@RequiresApi(Build.VERSION_CODES.O)
	fun summarizeMessagingNotification(sbn: StatusBarNotification): MessagingNotificationParsed {
		val extras = sbn.notification.extras
		val historicMessages = extras.getParcelableArrayCompat(Notification.EXTRA_HISTORIC_MESSAGES) ?: arrayOf()
		val messages = extras.getParcelableArrayCompat(Notification.EXTRA_MESSAGES) ?: arrayOf()
		val recentMessages = (historicMessages + messages).filterIsInstance<Bundle>().takeLast(10)
		// parse out the lines of chat
		val text = recentMessages.joinToString("\n") {
			"${it.getCharSequence("sender")}: ${it.getCharSequence("text")}"
		}
		val personIcon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {   // person objects only exist in >= Pie
			val person = recentMessages.lastOrNull()?.getParcelableCompat("sender_person", Person::class.java) // last message person
			?: extras.getParcelableCompat(Notification.EXTRA_MESSAGING_PERSON, Person::class.java)
			person?.icon
		} else null
		val pictureUri = recentMessages.filter {
			it.getCharSequence("type")?.startsWith("image/") == true
		}.mapNotNull {
			it.getParcelableCompat("uri", Uri::class.java)
		}.lastOrNull()?.toString()
		return MessagingNotificationParsed(text, personIcon, pictureUri)
	}

	private fun summarizedCustomNotification(sbn: StatusBarNotification, soundUri: Uri?): CarNotification? {
		val appName = phoneAppResources.getAppName(sbn.packageName)
		val appIcon = phoneAppResources.getIconDrawable(sbn.notification.smallIcon)
		val smallIcon = phoneAppResources.getIconDrawable(sbn.notification.smallIcon)
		val extras = sbn.notification.extras
		val title = notificationTitle(extras).orEmpty()

		val customViewTemplate = sbn.notification.getContentView() ?: return null
		val customView = try {
			remoteViewInflater.invoke(customViewTemplate)
		} catch (e: RuntimeException) {
			// Fall back to the standard extras when the provider's layout cannot be inflated.
			Log.e(TAG, "Could not inflate notification view: ${e.javaClass.simpleName}")
			return null
		}

		// find elements from the custom view
		val images = customView.collectChildren().filterIsInstance<ImageView>().toList()
		val drawable = images.sortedByDescending { it.width * it.height }
			.getOrNull(0)?.drawable
		val sidePicture = drawable.ifMatches { it.intrinsicHeight <= 200 }
		val picture = drawable.ifMatches { it.intrinsicHeight > 200 }
		val lines = customView.collectChildren().filterIsInstance<TextView>()
			.filter { ! it.isClickable }
			.map { it.text.toString() }
			.filter { it.isNotEmpty() }
			.toList()
		val actions = customView.collectChildren().filterIsInstance<TextView>()
			.filter { it.isClickable && it.text?.isNotBlank() == true }
			.map { CarNotification.Action(it.text.toString(), false, emptyList()) }
			.take(5).toList()

		return CarNotification(sbn.packageName, sbn.key, appName, smallIcon, sbn.isClearable,
				actions, title, lines.joinToString("\n"), appIcon, sidePicture, picture, null,
				soundUri)
	}

	@Suppress("DEPRECATION")
	private fun getNotificationSound(notification: Notification, ranking: NotificationListenerService.Ranking?): Uri? {
		// NotificationManager looks up our own channels, not the sender's. A known silent
		// channel must not be replaced by a default sound (or take audio focus).
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			val channel = ranking?.channel
			if (channel != null) {
				val tone = channel.sound ?: return null
				if (channel.id != android.app.NotificationChannel.DEFAULT_CHANNEL_ID) return tone
				return if (notification.defaults and Notification.DEFAULT_SOUND != 0) tone else notification.sound
			}
		}
		return if (notification.defaults and Notification.DEFAULT_SOUND != 0) {
			RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
		} else notification.sound
	}

	fun shouldPopupNotification(sbn: StatusBarNotification?, ranking: NotificationListenerService.Ranking?): Boolean {
		if (sbn == null || isNavigation(sbn)) return false
		if (!sbn.isClearable) return false
		if (sbn.notification.isGroupSummary()) return false
		val isMusic = sbn.notification.extras.getString(Notification.EXTRA_TEMPLATE) == "android.app.Notification\$MediaStyle"
		if (isMusic) return false
		if (SUPPRESSED_POPUP_PACKAGES.contains(sbn.packageName)) return false

		// The docs say rankingMap won't be null, but the signature isn't explicit, so check
		if (ranking != null) {
			if (ranking.isAmbient) return false
			if (!ranking.matchesInterruptionFilter()) return false

			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
				if (SUPPRESSED_POPUP_IMPORTANCES.contains(ranking.importance)) return false
			}
		}

		return true

	}

	fun shouldShowNotification(sbn: StatusBarNotification): Boolean {
		val myMainServiceNotification = sbn.packageName == BuildConfig.APPLICATION_ID && sbn.isOngoing
		if (myMainServiceNotification || sbn.notification.isGroupSummary()) return false
		if (isNavigation(sbn)) {
			return sbn.notification.getContentView() != null || navigationLines(sbn.notification.extras).isNotEmpty()
		}
		return notificationTitle(sbn.notification.extras) != null &&
				(sbn.isClearable || sbn.notification.actions?.isNotEmpty() == true || sbn.notification.getContentView() != null)
	}
}

data class MessagingNotificationParsed(val text: String, val icon: Icon?, val pictureUri: String?)

fun Drawable?.ifMatches(matches: (Drawable) -> Boolean): Drawable? {
	return if (this != null && matches(this)) {
		this
	} else {
		null
	}
}

fun View.collectChildren(matches: (View) -> Boolean = { true }): Sequence<View> {
	return if (this is ViewGroup) {
		(0 until childCount).asSequence().map { index ->
			getChildAt(index).collectChildren(matches)
		}.flatten()
	} else {
		if (matches(this)) {
			sequenceOf(this)
		} else {
			emptySequence()
		}
	}
}

@Suppress("DEPRECATION")
fun Notification.getContentView(): RemoteViews? {
	return this.bigContentView ?: this.contentView
}
