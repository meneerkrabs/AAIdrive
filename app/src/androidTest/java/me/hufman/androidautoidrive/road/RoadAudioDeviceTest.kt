package me.hufman.androidautoidrive.road

import android.media.AudioManager
import android.os.Build
import android.view.View
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.AppSettings
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoadAudioDeviceTest {
    @Test fun checkBothRoutesAndRefreshWithoutPlayback() {
        assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish") && Build.VERSION.SDK_INT >= 33)
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        val audio = requireNotNull(context.getSystemService(AudioManager::class.java))
        val usage = listOf(RoadAudio.NAV, RoadAudio.MEDIA)
        val outputs = usage.map { RoadAudio.outputs(audio, it) }
        val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val mode = audio.mode
        val key = AppSettings.KEYS.FIRST_START_DONE
        AppSettings.loadSettings(context)
        val previous = AppSettings[key]
        assumeTrue(!RoadService.active)
        val speech = RoadService.voiceEnabled(context)
        try {
            AppSettings.saveSetting(context, key, "true")
            RoadService.setVoice(context, true)
            ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
                scenario.onActivity {
                    it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
                    it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
                }
                inst.waitForIdleSync()
                scenario.onActivity {
                    assertTrue(it.findViewById<View>(R.id.driveAudio).performClick())
                }
                onView(withText(R.string.drive_audio_title)).inRoot(isDialog()).check(matches(isDisplayed()))
                val muted = withText(org.hamcrest.Matchers.containsString(context.getString(R.string.drive_audio_off)))
                onView(muted).inRoot(isDialog()).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist())
                RoadService.setVoice(context, false)
                onView(withText(R.string.drive_audio_refresh)).inRoot(isDialog()).perform(click())
                onView(muted).inRoot(isDialog()).check(matches(isDisplayed()))
                onView(withText(R.string.drive_audio_title)).inRoot(isDialog()).check(matches(isDisplayed()))
                onView(withText(android.R.string.ok)).inRoot(isDialog()).perform(click())
                assertFalse(RoadService.active)
            }
        } finally {
            RoadService.setVoice(context, speech)
            AppSettings.saveSetting(context, key, previous)
        }
        assertEquals(volume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        assertEquals(mode, audio.mode)
        assertEquals(outputs, usage.map { RoadAudio.outputs(audio, it) })
    }
}