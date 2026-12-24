package me.hufman.androidautoidrive.road

import android.os.Build
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.TextView
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.MutableStateFlow
import me.hufman.androidautoidrive.AppSettings
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import me.hufman.androidautoidrive.projection.MapFrames
import me.hufman.androidautoidrive.projection.MapOutput
import me.hufman.androidautoidrive.projection.MapProjectionService
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationHubDeviceTest {
    @Test fun readyDisplayDoesNotShowWaitingAndDestinationOpensForReview() {
        assumeTrue(Build.VERSION.SDK_INT >= 34 && Build.HARDWARE in setOf("ranchu", "goldfish"))
        assumeTrue(MapFrames.owner == null && !RoadService.active && MapProjectionService.active.value != true)
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        val key = AppSettings.KEYS.FIRST_START_DONE
        AppSettings.loadSettings(context)
        val previous = AppSettings[key]
        val session = MapFrames.connect(MutableStateFlow(MapOutput.READY))
        try {
            AppSettings.saveSetting(context, key, "true")
            ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
                scenario.onActivity {
                    it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
                    it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
                }
                inst.waitForIdleSync()
                val query = "Utrecht A&B"
                scenario.onActivity {
                    val status = it.findViewById<TextView>(R.id.liveMapOutput)
                    assertTrue(status.isShown)
                    assertEquals(it.getString(R.string.live_map_ready), status.text.toString())
                    val waiting = ArrayList<View>()
                    it.findViewById<View>(R.id.nav_host_fragment).findViewsWithText(waiting,
                        it.getString(R.string.connectionStatusWaiting), View.FIND_VIEWS_WITH_TEXT)
                    assertFalse(waiting.any { view -> view.isShown })
                    it.findViewById<AutoCompleteTextView>(R.id.txtNavigationAddress).setText(query, false)
                    assertTrue(it.findViewById<View>(R.id.openRoad).performClick())
                }
                try {
                    Espresso.onView(withId(R.id.roadTarget)).check(matches(withText(query)))
                    assertFalse(RoadService.active)
                    assertFalse(MapProjectionService.active.value == true)
                } finally {
                    Espresso.pressBackUnconditionally()
                }
            }
        } finally {
            MapFrames.disconnect(session)
            AppSettings.saveSetting(context, key, previous)
        }
    }
}