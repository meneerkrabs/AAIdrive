package me.hufman.androidautoidrive.road

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.View
import androidx.lifecycle.Observer
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.projection.MapProjectionService
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Dedicated AVD only: -e exploreLab yes, permissions pre-granted, identical GPS fix every 2s. */
@RunWith(AndroidJUnit4::class)
class RoadExploreDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    @Volatile private var shared = false

    @Test(timeout = 90_000L)
    fun followMapAndControlMenuWithoutSharing() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("exploreLab") == "yes")
        check(Build.VERSION.SDK_INT >= 34 && Build.DEVICE.startsWith("emu") &&
            Build.FINGERPRINT.startsWith("google/sdk_gphone"))
        val context = inst.targetContext
        assertEquals(PackageManager.PERMISSION_GRANTED, context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(cleared())
        val sharing = Observer<Boolean> { if (it == true) shared = true }
        inst.runOnMainSync { MapProjectionService.active.observeForever(sharing) }
        try {
            assertFalse(shared)
            ActivityScenario.launch(RoadActivity::class.java).use { scenario ->
                scenario.onActivity {
                    assertTrue(cleared())
                    assertTrue(it.findViewById<View>(R.id.roadExplore).performClick())
                }
                await("follow frame", 25_000) { exploringFrame() != null }
                phase("ready")
                val ready = pixels()
                RoadService.click()
                await("dark menu overlay") { darkChanges(ready, pixels()) > 10_000 }
                phase("menu")
                val menu = pixels()
                RoadService.turn(1)
                await("selection moved") {
                    val current = pixels()
                    darkChanges(menu, current) > 500 && darkChanges(current, menu) > 500
                }
                phase("turned")
                val turned = pixels()
                RoadService.hideMenu()
                await("menu hidden") {
                    val frame = exploringFrame() ?: return@await false
                    darkChanges(pixels(frame), turned) > 10_000
                }

                val original = checkNotNull(RoadService.ui.value).courseUp
                try {
                    RoadService.toggleCourse()
                    await("course changed") { RoadService.ui.value?.courseUp == !original }
                } finally {
                    // Drain the posted toggle before deciding whether to undo it on failure.
                    inst.runOnMainSync {
                        if (RoadService.ui.value?.courseUp == !original) RoadService.toggleCourse()
                    }
                }
                await("course restored") { RoadService.ui.value?.courseUp == original }
                assertNotNull(exploringFrame())
                scenario.onActivity { assertTrue(it.findViewById<View>(R.id.roadStop).performClick()) }
                await("service and frame cleared") { cleared() }
                phase("cleared")
                assertTrue(cleared())
            }
        } finally {
            try {
                context.stopService(Intent(context, RoadService::class.java))
            } finally {
                inst.runOnMainSync { MapProjectionService.active.removeObserver(sharing) }
            }
        }
        assertFalse("Map sharing was activated", shared)
    }

    private fun cleared() = !RoadService.active && RoadService.ui.value?.let {
        !it.running && !it.exploring && it.frame == null
    } == true

    private fun exploringFrame() = RoadService.ui.value?.takeIf {
        RoadService.active && it.running && it.exploring
    }?.frame

    private fun pixels(frame: Bitmap = checkNotNull(exploringFrame())): IntArray {
        assertEquals(1000, frame.width)
        assertEquals(520, frame.height)
        return IntArray(500 * 520).also { frame.getPixels(it, 0, 500, 500, 0, 500, 520) }
    }

    // Compare the panel itself, not tile content or bitmap identity. At night both colors may be dark.
    private fun darkChanges(before: IntArray, after: IntArray): Int = after.indices.count { i ->
        val a = before[i]
        val b = after[i]
        Color.red(b) < 90 && Color.green(b) < 100 && Color.blue(b) < 130 &&
            (kotlin.math.abs(Color.red(a) - Color.red(b)) + kotlin.math.abs(Color.green(a) - Color.green(b)) +
                kotlin.math.abs(Color.blue(a) - Color.blue(b)) > 24)
    }

    private fun await(label: String, timeout: Long = 7_000, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeout
        while (!condition()) {
            assertFalse("Map sharing was activated", shared)
            assertTrue("Timed out: $label", SystemClock.elapsedRealtime() < deadline)
            Thread.sleep(100)
        }
    }

    private fun phase(name: String) {
        assertFalse("Map sharing was activated", shared)
        Log.i("ExploreLab", name)
        Thread.sleep(3_000)
    }
}