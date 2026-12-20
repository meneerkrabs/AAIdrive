package me.hufman.androidautoidrive

import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.bimmergestalt.idriveconnectkit.CDS
import me.hufman.androidautoidrive.addons.AddonDiscovery
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Opt in on a clean emulator with the five official add-ons installed, never on a personal device. */
@RunWith(AndroidJUnit4::class)
class ConnectedAddonsTest {
	private val instrumentation = InstrumentationRegistry.getInstrumentation()
	private val context = instrumentation.targetContext
	private val prefix = "io.bimmergestalt.idriveconnectaddons."
	private val gauges = prefix + "cdsgauge"

	@Before fun checkLab() {
		assumeTrue(InstrumentationRegistry.getArguments().getString("driveAddons") == "true")
		check(Build.DEVICE.startsWith("emu") && Build.FINGERPRINT.contains("sdk_gphone"))
		check(!CarInformation.isConnected)
	}

	@Test fun discoverFiveAddons() {
		val apps = AddonDiscovery(context.packageManager).discoverApps().associateBy { it.packageName }
		for (name in listOf("androbd_gestalt", "bimmerscrobbler", "cdsdetails", "cdsgauge", "screenmirror")) {
			val pkg = prefix + name
			val addon = requireNotNull(apps[pkg]) { "Missing $pkg" }
			assertEquals(pkg, addon.intentOpen?.component?.packageName)
			val granted = context.packageManager.checkPermission(AddonDiscovery.PERMISSION_NORMAL, pkg) == PackageManager.PERMISSION_GRANTED
			assertTrue("$pkg should request basic CDS access", addon.cdsNormalRequested)
			assertEquals("$pkg basic CDS grant", granted, addon.cdsNormalGranted)
			if (name == "screenmirror") {
				assertFalse(addon.cdsPersonalRequested)
				assertFalse(addon.cdsPersonalGranted)
			}
			assertEquals(name == "screenmirror", addon.intentConnectionService != null)
			assertEquals(name != "screenmirror", addon.intentDataService != null)
		}
	}

	private fun sample(speed: Int, torque: Int, engine: Int, oil: Int) {
		val cds = CarInformation.cdsData
		cds.onPropertyChangedEvent(CDS.DRIVING.SPEEDACTUAL, JsonObject().apply { addProperty("speedActual", speed) })
		cds.onPropertyChangedEvent(CDS.ENGINE.TORQUE, JsonObject().apply { addProperty("torque", torque) })
		cds.onPropertyChangedEvent(CDS.ENGINE.TEMPERATURE, JsonObject().apply {
			addProperty("engine", engine)
			addProperty("oil", oil)
		})
	}

	private fun assertSpeed(uri: Uri, expected: Int) {
		requireNotNull(context.contentResolver.query(uri, null, null, null, null)).use { cursor ->
			assertTrue(cursor.moveToFirst())
			val payload = cursor.getString(cursor.getColumnIndexOrThrow("value"))
			assertEquals(expected, JsonParser.parseString(payload).asJsonObject["speedActual"].asInt)
		}
	}

	@Test fun speedNotifiesBothNameAndId() {
		val property = CDS.DRIVING.SPEEDACTUAL
		val resolver = context.contentResolver
		val base = CDSContentProvider.CONTENT_PROVIDER_CDS
		val names = listOf(property.propertyName, property.ident.toString()).map { Uri.parse("$base/$it") }
		val changed = names.associateWith { CountDownLatch(1) }
		val observer = object: ContentObserver(null) {
			override fun onChange(selfChange: Boolean, uri: Uri?) { changed[uri]?.countDown() }
		}
		try {
			sample(36, 90, 62, 70)
			names.forEach { assertSpeed(it, 36) }
			names.forEach { resolver.registerContentObserver(it, false, observer) }
			sample(72, 230, 91, 103)
			changed.forEach { (uri, signal) ->
				assertTrue("No update on $uri", signal.await(5, TimeUnit.SECONDS))
			}
			names.forEach { assertSpeed(it, 72) }
		} finally {
			resolver.unregisterContentObserver(observer)
			CarInformation.cdsData.clear()
		}
	}

	// The gauges use a custom canvas. Inspect the two captures for the expected values.
	private fun capture(name: String) {
		val ui = instrumentation.uiAutomation
		val end = SystemClock.elapsedRealtime() + 10000
		while (ui.rootInActiveWindow?.packageName != gauges && SystemClock.elapsedRealtime() < end) {
			SystemClock.sleep(200)
		}
		SystemClock.sleep(3000)
		assertEquals(gauges, ui.rootInActiveWindow?.packageName)
		val image = requireNotNull(ui.takeScreenshot())
		try {
			assertEquals(gauges, ui.rootInActiveWindow?.packageName)
			File(context.filesDir, "$name.png").outputStream().use { out ->
				check(image.compress(Bitmap.CompressFormat.PNG, 100, out))
			}
		} finally { image.recycle() }
	}

	@Test fun captureTwoGaugeSamples() {
		val app = AddonDiscovery(context.packageManager).discoverApps().single { it.packageName == gauges }
		assertTrue("Install CDS Gauges after the host so it has basic CDS access", app.cdsNormalGranted)
		val launch = requireNotNull(app.intentOpen)
		assertEquals(gauges, launch.component?.packageName)
		try {
			CarInformation.cdsData.onPropertyChangedEvent(CDS.VEHICLE.UNITS, JsonObject().apply { addProperty("distance", 1) })
			sample(36, 90, 62, 70)
			context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
			capture("gauges-36")
			sample(72, 230, 91, 103)
			capture("gauges-72")
		} finally { CarInformation.cdsData.clear() }
	}
}
