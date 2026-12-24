package me.hufman.androidautoidrive

import android.graphics.Bitmap
import android.os.*
import io.bimmergestalt.idriveconnectkit.GenericRHMIDimensions
import io.bimmergestalt.idriveconnectkit.android.CarAppAssetResources
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionStatus
import me.hufman.androidautoidrive.carapp.guidance.GuidanceApp
import me.hufman.androidautoidrive.carapp.guidance.LiveMapScreen
import me.hufman.androidautoidrive.projection.MapFrames
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.widget.TextView
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import me.hufman.androidautoidrive.projection.MapProjectionService
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveMapStatusDeviceTest {
	private var previousFirstStartDone: String? = null

	private fun markFirstStartDone(context: android.content.Context) {
		AppSettings.loadSettings(context)
		previousFirstStartDone = AppSettings[AppSettings.KEYS.FIRST_START_DONE]
		AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, "true")
	}

	@After fun restoreFirstStartDone() {
		val previous = previousFirstStartDone ?: return
		val context = InstrumentationRegistry.getInstrumentation().targetContext
		AppSettings.saveSetting(context, AppSettings.KEYS.FIRST_START_DONE, previous)
	}

	@Test fun showsConnectionStateBeforeConsent() {
		assumeTrue(Build.VERSION.SDK_INT >= 34 && Build.HARDWARE in setOf("ranchu", "goldfish"))
		val inst = InstrumentationRegistry.getInstrumentation()
		markFirstStartDone(inst.targetContext)
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			scenario.onActivity {
				it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
				it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
			}
			inst.waitForIdleSync()
			scenario.onActivity {
				val label = it.findViewById<TextView>(R.id.liveMapOutput)
				assertTrue(label.isShown)
				assertEquals(it.getString(R.string.live_map_connect), label.text.toString())
				assertEquals(false, MapProjectionService.active.value)
			}
		}
	}

	/** Opt-in loopback only. No capture request or phone content, just two test cards. */
	@Test fun syntheticFramesToSimulator() {
		assumeTrue(InstrumentationRegistry.getArguments().getString("liveMapCards") == "yes")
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
		markFirstStartDone(context)
		ActivityScenario.launch(NavHostActivity::class.java).use { scenario ->
			scenario.onActivity {
				it.findViewById<DrawerLayout>(R.id.drawer_layout).closeDrawers()
				it.findNavController(R.id.nav_host_fragment).navigate(R.id.nav_navigation)
			}
			inst.waitForIdleSync()
			fun verifyStatus(label: Int) {
				inst.waitForIdleSync()
				scenario.onActivity {
					assertEquals(it.getString(label), it.findViewById<TextView>(R.id.liveMapOutput).text.toString())
					assertFalse(it.findViewById<TextView>(R.id.liveMapCapture).isShown)
					assertEquals(false, MapProjectionService.active.value)
				}
			}
			val thread = HandlerThread("lab-rhmi").apply { start() }
			val screen = LiveMapScreen(Handler(thread.looper), context.getString(R.string.live_map_idle))
			try {
				val icon = context.resources.openRawResource(R.drawable.ic_notify).use { it.readBytes() }
				val assets = object : CarAppAssetResources(context, "smartthings") {
					override fun getAppCertificate(brand: String) = ByteArray(0).inputStream()
				}
				val app = GuidanceApp(status, { ByteArray(512) }, assets, GenericRHMIDimensions(800, 480),
					context.getString(R.string.live_map_label), icon, screen::render)
				screen.attach(app)
				val session = requireNotNull(MapFrames.owner)
				verifyStatus(R.string.live_map_open_car)
				app.open()
				fun checkCard(stage: String, frame: Bitmap?) {
					assertTrue(MapFrames.send(session, frame))
					val flushed = CountDownLatch(1)
					Handler(thread.looper).post { flushed.countDown() }
					assertTrue(flushed.await(10, TimeUnit.SECONDS))
					verifyStatus(R.string.live_map_ready)
					android.util.Log.i("MapCardLab", stage)
					SystemClock.sleep(3300) // Allow the host to compare the simulator pixels.
				}
				checkCard("idle", null)
				for ((name, color) in listOf("A" to 0xff116655.toInt(), "B" to 0xff254497.toInt())) {
					val frame = Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888)
					frame.eraseColor(color)
					val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
						textSize = 48f; textAlign = Paint.Align.CENTER; this.color = Color.WHITE
					}
					Canvas(frame).drawText("Livekaart  /  Testbeeld $name", 400f, 256f, text)
					checkCard(name, frame)
				}
				checkCard("cleared", null)
			} finally {
				screen.close()
				thread.quitSafely()
			}
			verifyStatus(R.string.live_map_connect)
		}
	}
}