package me.hufman.androidautoidrive.updates

import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.AppSettings
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.findNavController
import me.hufman.androidautoidrive.phoneui.viewmodels.ConnectionStatusModel
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class UpdatePromptDeviceTest {
	private val version = "99.0.0"
	private val name = "AAIdrive-plus-universal.apk"
	private val release = """
		{"draft":false,"prerelease":false,"tag_name":"$version","assets":[{
			"name":"$name","size":3,
			"digest":"sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
			"browser_download_url":"https://github.com/meneerkrabs/AAIdrive/releases/download/$version/$name"
		}]}
	""".trimIndent()

	@Test fun laterSuppressesSameReleaseAcrossRecreationAndRelaunch() = withRelease(true) {
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			awaitCheck(scenario)
			onView(withText(title(scenario))).inRoot(isDialog()).check(matches(isDisplayed()))
			onView(withText(R.string.update_now)).inRoot(isDialog()).check(matches(isDisplayed()))
			onView(withText(R.string.update_later)).inRoot(isDialog()).check(matches(isDisplayed())).perform(click())
			onView(withText(title(scenario))).check(doesNotExist())
			scenario.recreate()
			assertQuiet(scenario)
		}
		ActivityScenario.launch(NavHostActivity::class.java).use { assertQuiet(it) }
	}

	@Test fun connectingDismissesAndDisconnectingDoesNotInterruptAgain() = withRelease(true) {
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			awaitCheck(scenario)
			onView(withText(title(scenario))).inRoot(isDialog()).check(matches(isDisplayed()))
			scenario.onActivity { interrupt(it) }
			assertQuiet(scenario)
		}
	}

	private fun interrupt(host: NavHostActivity) {
		// Simulate only the UI model signal, not the car service.
		val model = ViewModelProvider(host)[ConnectionStatusModel::class.java]
		val signal = model.isCarConnected as MutableLiveData<Boolean>
		val before = signal.value
		try {
			signal.value = true
			assertTrue(host.updateBlocked)
		} finally {
			signal.value = before
		}
	}

	@Test fun connectionDuringHandoffRevokesUpdateNow() = checkHandoff(interrupted = true)
	@Test fun updateNowRequestsExactlyOneInstall() = checkHandoff(interrupted = false)

	private fun checkHandoff(interrupted: Boolean) = withRelease(true) {
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			awaitCheck(scenario)
			var requested: Boolean? = null
			scenario.onActivity { host ->
				host.findNavController(R.id.nav_host_fragment).addOnDestinationChangedListener { _, dest, _ ->
					if (dest.id == R.id.nav_settings) {
						if (interrupted) interrupt(host)
						// Consume even on failure, before the settings fragment resumes.
						requested = host.takeUpdateRequest()
						assertTrue(!host.takeUpdateRequest())
					}
				}
			}
			onView(withText(R.string.update_now)).inRoot(isDialog()).perform(click())
			assertEquals(!interrupted, requested)
		}
	}

	@Test fun changedAssetRevokesTheVisibleOffer() = withRelease(true) {
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			awaitCheck(scenario)
			onView(withText(title(scenario))).inRoot(isDialog()).check(matches(isDisplayed()))
			scenario.onActivity {
				val other = UpdateAsset.select(release.replace(version, "99.0.1"), "1.7.0", listOf("arm64-v8a"))
				it.updates.state.value = UpdateState(requireNotNull(other))
			}
			assertQuiet(scenario)
		}
	}

	@Test fun disabledAutomaticUpdatesStayQuiet() = withRelease(false) {
		ActivityScenario.launch(NavHostActivity::class.java).use { assertQuiet(it) }
	}

	// onResume starts the check before launch/recreate returns. Wait for the IO result,
	// then drain the main queue so a posted dialog cannot escape the absence check.
	private fun awaitCheck(scenario: ActivityScenario<NavHostActivity>) {
		val finished = CountDownLatch(1)
		scenario.onActivity { activity ->
			activity.updates.state.observe(activity) { if (!it.busy) finished.countDown() }
		}
		assertTrue("Cached update check timed out", finished.await(10, TimeUnit.SECONDS))
		InstrumentationRegistry.getInstrumentation().waitForIdleSync()
	}

	private fun title(scenario: ActivityScenario<NavHostActivity>): String {
		lateinit var text: String
		scenario.onActivity { text = it.getString(R.string.update_prompt_title, version) }
		return text
	}

	private fun assertQuiet(scenario: ActivityScenario<NavHostActivity>) {
		awaitCheck(scenario)
		onView(withText(title(scenario))).check(doesNotExist())
		onView(withText(R.string.update_now)).check(doesNotExist())
		scenario.onActivity { assertTrue("Unexpected modal window", it.hasWindowFocus()) }
	}

	private fun withRelease(automatic: Boolean, test: () -> Unit) {
		assumeTrue(InstrumentationRegistry.getArguments().getString("updatePromptLab") == "yes")
		assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish") &&
				(Build.DEVICE.startsWith("emu") || Build.PRODUCT.startsWith("sdk")))
		val context = InstrumentationRegistry.getInstrumentation().targetContext
		val first = AppSettings.KEYS.FIRST_START_DONE
		val settings = context.getSharedPreferences("AndroidAutoIdrive", 0)
		val oldFirst = settings.getString(first.key, null)
		val prefs = context.getSharedPreferences("drive_updates", 0)
		val before = prefs.all
		val cache = File(context.cacheDir, "drive_release.json")
		val oldCache = if (cache.exists()) cache.readBytes() else null
		val last = System.currentTimeMillis()
		try {
			AppSettings.saveSetting(context, first, "true")
			check(prefs.edit().putBoolean("automatic", automatic).putLong("last", last)
				.remove("prompt_version").remove("prompt_time").commit())
			cache.writeText(release)
			test()
			assertEquals(last, prefs.getLong("last", 0L))
		} finally {
			val restore = prefs.edit()
			for (key in listOf("automatic", "last", "prompt_version", "prompt_time")) {
				when (val value = before[key]) {
					null -> restore.remove(key)
					is Boolean -> restore.putBoolean(key, value)
					is Long -> restore.putLong(key, value)
					is String -> restore.putString(key, value)
				}
			}
			val restored = restore.commit()
			settings.edit().putString(first.key, oldFirst).apply()
			AppSettings.loadSettings(context)
			if (oldCache != null) cache.writeBytes(oldCache) else check(!cache.exists() || cache.delete())
			check(restored)
		}
	}
}