package me.hufman.androidautoidrive

import android.graphics.Bitmap
import android.os.*
import android.widget.Button
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.bimmergestalt.idriveconnectkit.GenericRHMIDimensions
import io.bimmergestalt.idriveconnectkit.android.CarAppAssetResources
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionStatus
import me.hufman.androidautoidrive.carapp.guidance.GuidanceApp
import me.hufman.androidautoidrive.carapp.guidance.LiveMapScreen
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import me.hufman.androidautoidrive.projection.MapFrames
import me.hufman.androidautoidrive.projection.MapProjectionService
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Opt-in emulator pair only. A human must grant Android single-app consent and select Maps.
 * No frames are logged or saved. The simulator, not a real car, accepts the test signer. */
@RunWith(AndroidJUnit4::class)
class LiveMapEmulatorTest {
	@Test fun mirrorSelectedWindowToSimulator() {
		assumeTrue(InstrumentationRegistry.getArguments().getString("liveMapLab") == "yes")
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
		val moving = CountDownLatch(3)
		val reset = CountDownLatch(1)
		val listener: (Bitmap?) -> Unit = {
			if (it != null) {
				frames.incrementAndGet()
				moving.countDown()
			}
		}
		AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, "true")
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			scenario.onActivity {
				it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
				it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
			}
			inst.waitForIdleSync()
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
				scenario.onActivity { assertTrue(it.findViewById<Button>(R.id.liveMap).performClick()) }
				assertTrue("No shared navigation frames", moving.await(150, TimeUnit.SECONDS))
				inst.runOnMainSync {
					MapProjectionService.active.observeForever(object : androidx.lifecycle.Observer<Boolean> {
						override fun onChanged(value: Boolean) {
							if (!value) {
								MapProjectionService.active.removeObserver(this)
								reset.countDown()
							}
						}
					})
				}
				assertTrue("Stop projection using the Android UI", reset.await(300, TimeUnit.SECONDS))
				assertTrue("No live RHMI refresh", renders.get() >= 2)
				val cleared = CountDownLatch(1)
				val checkClear: (Bitmap?) -> Unit = { if (it == null) cleared.countDown() }
				MapFrames.subscribe(checkClear)
				try { assertTrue(cleared.await(5, TimeUnit.SECONDS)) } finally { MapFrames.unsubscribe(checkClear) }
				SystemClock.sleep(1200) // Allow simulator to paint the cleared view before disconnecting.
			} finally {
				MapProjectionService.stop(context)
				MapFrames.unsubscribe(listener)
				screen.close()
				thread.quitSafely()
			}
		}
	}
}
