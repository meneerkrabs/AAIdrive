package me.hufman.androidautoidrive.road

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.R
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DriverReturnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val draft = "52.09, 5.12"
    private val other = "51.92, 4.48"

    @Before fun offlineEmulatorOnly() {
        assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish"))
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        assumeTrue(!RoadService.active)
    }

    private fun enter(text: String) {
        onView(withId(R.id.roadTarget)).perform(scrollTo(), replaceText(text), closeSoftKeyboard())
    }

    private fun reviewAndCancel(expected: String) {
        onView(withId(R.id.roadTarget)).check(matches(withText(expected)))
        onView(withId(R.id.roadStart)).check(matches(withText(R.string.road_start)))
            .perform(scrollTo(), click())
        onView(withText(expected)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.road_go)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(click())
        assertFalse(RoadService.active)
    }

    @Test fun backFromGeoReviewReturnsToEditedDraftNotOriginalPrefill() {
        val before = RoadPlaces(context).snapshot()
        val launch = Intent(context, RoadActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("destination", "52.37, 4.90")
        ActivityScenario.launch<RoadActivity>(launch).use { scenario ->
            enter(draft)
            scenario.onActivity { road ->
                road.startActivity(Intent(road, AssistantDestinationActivity::class.java)
                    .setAction("android.intent.action.NAVIGATE")
                    .setData(Uri.parse("geo:0,0?q=${Uri.encode(other)}")))
            }
            reviewAndCancel(other)
            onView(withId(R.id.roadBack)).perform(scrollTo()).check { view, error ->
                if (error != null) throw error
                val insets = requireNotNull(androidx.core.view.ViewCompat.getRootWindowInsets(view))
                    .getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                val bounds = IntArray(2)
                view.getLocationInWindow(bounds)
                val bottom = view.rootView.height - insets.bottom
                assertTrue("Close overlaps navigation bar: ${bounds[1]} + ${view.height} > $bottom",
                    bounds[1] + view.height <= bottom)
            }.perform(click())
            onView(withId(R.id.roadTarget)).check(matches(withText(draft)))
            scenario.recreate()
            reviewAndCancel(draft)
        }
        assertEquals(before, RoadPlaces(context).snapshot())
    }

    @Test fun cancellingHomeEditAfterRecreationRestoresSeparateRouteDraft() {
        val before = RoadPlaces(context).snapshot()
        ActivityScenario.launch(RoadActivity::class.java).use { scenario ->
            enter(draft)
            // Shortcuts become enabled only after the asynchronous local snapshot arrives.
            val deadline = SystemClock.uptimeMillis() + 5000
            var ready = false
            while (!ready && SystemClock.uptimeMillis() < deadline) {
                scenario.onActivity { ready = it.findViewById<View>(R.id.roadHome).isEnabled }
                if (!ready) InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            }
            assertTrue("Home shortcut never loaded", ready)
            onView(withId(R.id.roadHome)).perform(scrollTo(), click())
            if (before.home != null) {
                onView(withId(android.R.id.button3)).inRoot(isDialog()).perform(click())
            }
            enter(other)
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            scenario.recreate()
            val home = context.getString(R.string.road_home)
            val save = context.getString(R.string.road_set_place, home)
            onView(withId(R.id.roadStart)).check(matches(withText(save)))
            onView(withId(R.id.roadTarget)).check(matches(withText(other)))
            onView(withId(R.id.roadCancelEdit)).perform(scrollTo(), click())
            assertEquals(before, RoadPlaces(context).snapshot())
            assertFalse(RoadService.active)
            reviewAndCancel(draft)
        }
    }
}