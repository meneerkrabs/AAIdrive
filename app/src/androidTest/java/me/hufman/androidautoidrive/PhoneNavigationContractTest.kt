package me.hufman.androidautoidrive

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.app.Notification
import android.content.Intent
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.notifications.NotificationParser
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Tests AAIdrive's Android boundary, not the third-party apps or a BMW head unit. */
@RunWith(AndroidJUnit4::class)
class PhoneNavigationContractTest {
	private val context = InstrumentationRegistry.getInstrumentation().targetContext

	private fun checkLaunch(button: Int, provider: String?, query: String, uri: String) {
		AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, "true")
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			scenario.onActivity {
				it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
				it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
			}
			Intents.init()
			try {
				// Capture the real outgoing intent. Do not send a destination to installed providers.
				Intents.intending(hasAction(Intent.ACTION_VIEW)).respondWith(ActivityResult(Activity.RESULT_OK, null))
				onView(withId(R.id.txtNavigationAddress)).perform(replaceText(query), closeSoftKeyboard())
				onView(withId(button)).perform(scrollTo(), click())
				val intent = Intents.getIntents().filter { it.action == Intent.ACTION_VIEW }.single()
				assertEquals(provider, intent.`package`)
				assertEquals(uri, intent.dataString)
			} finally {
				Intents.release()
			}
		}
	}

	@Test fun liveMapNeverRequestsConsentWhenOpeningNavigation() {
		AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, "true")
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			scenario.onActivity {
				it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
				it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
			}
			InstrumentationRegistry.getInstrumentation().waitForIdleSync()
			scenario.onActivity {
				val button = it.findViewById<android.view.View>(R.id.liveMap)
				assertEquals(android.os.Build.VERSION.SDK_INT >= 34, button.isShown)
				assertFalse(me.hufman.androidautoidrive.projection.MapProjectionService.active.value == true)
			}
		}
	}

	@Test fun hereCoordinates() = checkLaunch(R.id.startHere, "com.here.app.maps",
		"52.09, 5.12", "https://share.here.com/r/mylocation/52.09,5.12?m=d")

	@Test fun osmAndCoordinates() = checkLaunch(R.id.startOsmAnd, "net.osmand",
		"52.09, 5.12", "https://osmand.net/map/?finish=52.09,5.12&profile=car")

	@Test fun openStreetMapPin() = checkLaunch(R.id.startOpenStreetMap, null, "52.09, 5.12",
		"https://www.openstreetmap.org/?mlat=52.09&mlon=5.12#map=16/52.09/5.12")

	@Test fun mapsAddress() = checkLaunch(R.id.startPhoneMaps, "com.google.android.apps.maps",
		"Utrecht A&B", "google.navigation:q=Utrecht+A%26B&mode=d")

	@Test fun wazeCoordinates() = checkLaunch(R.id.startWaze, "com.waze",
		"52.09, 5.12", "https://waze.com/ul?ll=52.09%2C5.12&navigate=yes")

	@Test fun wazeAddress() = checkLaunch(R.id.startWaze, "com.waze",
		"Utrecht A&B", "https://waze.com/ul?q=Utrecht%20A%26B&navigate=yes")

	@Test fun flitsmeisterAddress() = checkLaunch(R.id.startFlitsmeister, "nl.flitsmeister",
		"Utrecht A&B", "geo:0,0?q=Utrecht%20A%26B")

	@Test fun invalidFlitsmeisterCoordinatesShowErrorWithoutLaunching() {
		AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, "true")
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			scenario.onActivity {
				it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
				it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
			}
			Intents.init()
			try {
				for (action in listOf(Intent.ACTION_VIEW, Intent.ACTION_MAIN)) {
					Intents.intending(hasAction(action)).respondWith(ActivityResult(Activity.RESULT_OK, null))
				}
				onView(withId(R.id.txtNavigationAddress)).perform(replaceText("91,2"), closeSoftKeyboard())
				onView(withId(R.id.startFlitsmeister)).perform(scrollTo(), click())
				scenario.onActivity {
					val address = it.findViewById<android.widget.AutoCompleteTextView>(R.id.txtNavigationAddress)
					assertEquals(it.getString(R.string.drive_bad_target), address.error?.toString())
				}
				assertTrue(Intents.getIntents().none { it.action == Intent.ACTION_VIEW || it.action == Intent.ACTION_MAIN })
			} finally {
				Intents.release()
			}
		}
	}

	@Suppress("DEPRECATION")
	private fun notification(provider: String): StatusBarNotification {
		val notification = Notification.Builder(context, "test-navigation")
			.setSmallIcon(android.R.drawable.ic_dialog_map)
			.setContentTitle("350 m").setContentText("Turn left").setSubText("ETA 12:45")
			.setCategory(Notification.CATEGORY_NAVIGATION).setOngoing(true).build()
		return StatusBarNotification(provider, provider, 42, null, Process.myUid(), Process.myPid(),
			0, notification, Process.myUserHandle(), System.currentTimeMillis())
	}

	@Test fun androidNavigationExtrasAndPopupPolicy() {
		val parser = NotificationParser.getInstance(context)
		for (provider in listOf("com.google.android.apps.maps", "com.waze", "nl.flitsmeister")) {
			val item = notification(provider)
			assertTrue(provider, parser.shouldShowNotification(item))
			assertFalse(provider, parser.shouldPopupNotification(item, null))
			val summary = parser.summarizeNotification(item)
			assertTrue(provider, summary.isNavigation)
			assertEquals("350 m", summary.title)
			assertTrue(summary.text.contains("Turn left"))
			assertTrue(summary.text.contains("ETA 12:45"))
		}
		assertFalse(parser.summarizeNotification(notification(context.packageName)).isNavigation)
	}
}
