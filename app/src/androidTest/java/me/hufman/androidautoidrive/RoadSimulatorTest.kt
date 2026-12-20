package me.hufman.androidautoidrive

import android.graphics.Bitmap
import android.os.*
import android.widget.Button
import android.widget.EditText
import android.content.Intent
import me.hufman.androidautoidrive.road.RoadActivity
import me.hufman.androidautoidrive.road.RoadService
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.bimmergestalt.idriveconnectkit.GenericRHMIDimensions
import io.bimmergestalt.idriveconnectkit.android.CarAppAssetResources
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionStatus
import me.hufman.androidautoidrive.carapp.guidance.GuidanceApp
import me.hufman.androidautoidrive.carapp.guidance.LiveMapScreen
import me.hufman.androidautoidrive.projection.MapFrames
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Opt in on a dedicated emulator pair. Confirm the test route in the phone UI.
 * Supply simulated GPS in Utrecht. No MediaProjection, microphone or user device. */
@RunWith(AndroidJUnit4::class)
class RoadSimulatorTest {
    @Test fun followWhileLockedAndClearOnStop() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("roadLab") == "yes")
        check(Build.VERSION.SDK_INT >= 34 && Build.DEVICE.startsWith("emu") && Build.FINGERPRINT.startsWith("google/sdk_gphone"))
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        val status = object : IDriveConnectionStatus {
            override val host = "127.0.0.1"
            override val port = 14006
            override val brand = "mini"
            override val instanceId = 1
            override val isConnected = true
        }
        val frames = AtomicInteger()
        val renders = AtomicInteger()
        val running = CountDownLatch(1)
        val locked = CountDownLatch(2)
        val cleared = CountDownLatch(1)
        val power = context.getSystemService(PowerManager::class.java)!!
        val listener: (Bitmap?) -> Unit = { image ->
            if (image != null) {
                frames.incrementAndGet()
                if (!power.isInteractive) locked.countDown()
                running.countDown()
            } else if (frames.get() > 0) cleared.countDown()
        }
        ActivityScenario.launch(RoadActivity::class.java).use { scenario ->
            val thread = HandlerThread("lab-rhmi").apply { start() }
            val screen = LiveMapScreen(Handler(thread.looper), context.getString(R.string.live_map_idle))
            try {
                MapFrames.subscribe(listener)
                val icon = context.resources.openRawResource(R.drawable.ic_notify).use { it.readBytes() }
                val assets = object : CarAppAssetResources(context, "smartthings") {
                    override fun getAppCertificate(brand: String) = ByteArray(0).inputStream()
                }
                val app = GuidanceApp(status, { ByteArray(512) }, assets,
                    GenericRHMIDimensions(800, 480), context.getString(R.string.live_map_label), icon) { w, h ->
                    if (frames.get() > 0) renders.incrementAndGet()
                    screen.render(w, h)
                }
                screen.attach(app)
                app.open()
                scenario.onActivity {
                    it.findViewById<EditText>(R.id.roadTarget).setText("52.0907, 5.1214")
                    assertTrue(it.findViewById<Button>(R.id.roadStart).performClick())
                }
                assertTrue("No route frame", running.await(140, TimeUnit.SECONDS))
                assertTrue("No updates while locked", locked.await(120, TimeUnit.SECONDS))
                assertTrue("Stop route from phone UI", cleared.await(150, TimeUnit.SECONDS))
                assertFalse(RoadService.active)
                assertTrue("No RHMI refresh", renders.get() >= 3)
                SystemClock.sleep(1600)
            } finally {
                context.stopService(Intent(context, RoadService::class.java))
                MapFrames.unsubscribe(listener)
                screen.close()
                thread.quitSafely()
            }
        }
    }
}
