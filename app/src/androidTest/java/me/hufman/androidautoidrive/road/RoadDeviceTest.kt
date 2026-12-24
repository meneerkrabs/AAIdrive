package me.hufman.androidautoidrive.road

import android.app.Activity
import android.os.Build
import android.view.View
import android.widget.EditText
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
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
class RoadDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val context = inst.targetContext
    private fun Activity.required(name: String): View {
        val id = resources.getIdentifier(name, "id", packageName)
        assertNotEquals("Missing $name", 0, id)
        return requireNotNull(findViewById(id))
    }

    @Test fun assistantHandsOffOnlyToDestinationField() {
        assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish"))
        val intent = android.content.Intent("android.intent.action.NAVIGATE", android.net.Uri.parse("geo:0,0?q=Utrecht+Centraal&mode=d"))
            .setPackage(context.packageName).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val target = context.packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals(AssistantDestinationActivity::class.java.name, target?.activityInfo?.name)
        context.startActivity(intent)
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.roadTarget))
            .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.withText("Utrecht Centraal")))
        assertFalse(RoadService.active)
        androidx.test.espresso.Espresso.pressBackUnconditionally()
    }

    @Test fun permissionPendingSurvivesRecreation() {
        assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish"))
        val pending = RoadActivity::class.java.getDeclaredField("confirmed").apply { isAccessible = true }
        val point = me.hufman.androidautoidrive.drive.RoutePoint(52.09, 5.12)
        ActivityScenario.launch(RoadActivity::class.java).use { scenario ->
            scenario.onActivity { pending.set(it, point) }
            scenario.recreate()
            scenario.onActivity { assertEquals(point, pending.get(it)) }
        }
    }

    @Test fun connectionOffersUsbHelpAndNavigationNeverAutoStarts() {
        assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish"))
        AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, "true")
        ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
                it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_connection)
            }
            inst.waitForIdleSync()
            scenario.onActivity {
                assertTrue("USB help must remain accessible when OxygenOS omits USB state", it.required("usbHelp").isShown)
                assertTrue(it.required("usbHelp").performClick())
            }
            inst.waitForIdleSync()
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withText(R.string.usb_instructions))
                .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
                .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()))
            androidx.test.espresso.Espresso.pressBack()
            scenario.onActivity {
                it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
            }
            inst.waitForIdleSync()
            scenario.onActivity { assertTrue(it.required("openRoad").performClick()) }
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.roadTarget))
                .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.isDisplayed()))
            val activity = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            inst.runOnMainSync {
                val road = activity.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).single()
                assertEquals("RoadActivity", road.javaClass.simpleName)
                (road.required("roadTarget") as EditText).setText("52.09, 5.12")
                assertTrue(road.required("roadSpeak").isEnabled)
                assertTrue(road.required("roadStart").isEnabled)
                assertFalse(road.required("roadStop").isShown)
                road.finish()
            }
        }
    }
}