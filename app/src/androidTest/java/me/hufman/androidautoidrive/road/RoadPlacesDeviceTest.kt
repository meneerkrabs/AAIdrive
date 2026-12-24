package me.hufman.androidautoidrive.road

import android.content.Intent
import android.os.Build
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.R
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoadPlacesDeviceTest {
    @Test fun prefillAndRecreationStayIdleAndCancelDoesNotRemember() {
        assumeTrue(Build.HARDWARE in setOf("ranchu", "goldfish"))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val before = RoadPlaces(context).recent()
        val query = "52.09, 5.12"
        val intent = Intent(context, RoadActivity::class.java).putExtra("destination", query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<RoadActivity>(intent).use { scenario ->
            scenario.recreate()
            onView(withId(R.id.roadTarget)).check(matches(withText(query)))
            onView(withId(R.id.roadExplore)).check(matches(isEnabled()))
            onView(withId(R.id.roadStart)).perform(scrollTo(), click())
            onView(withText(R.string.road_go)).inRoot(isDialog()).check(matches(isDisplayed()))
            pressBack()
            scenario.onActivity {
                assertFalse(RoadService.active)
                assertEquals(query, it.findViewById<EditText>(R.id.roadTarget).text.toString())
            }
            assertEquals(before, RoadPlaces(context).recent())
        }
    }
}