package me.hufman.androidautoidrive.phoneui

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import kotlinx.coroutines.delay
import me.hufman.androidautoidrive.CarInformation
import me.hufman.androidautoidrive.CarInformationUpdater
import me.hufman.androidautoidrive.MockAppSettings
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.TestCoroutineRule
import me.hufman.androidautoidrive.connections.CarConnectionDebugging
import me.hufman.androidautoidrive.phoneui.viewmodels.ConnectionStatusModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.*

class ConnectionWizardTest {
	@get:Rule val executor = InstantTaskExecutorRule()
	@get:Rule val coroutines = TestCoroutineRule()
	private val connection = mock<CarConnectionDebugging>()
	private val info = mock<CarInformation>()
	private val model = ConnectionStatusModel(connection, info)
	private val context = mock<Context> { on { getString(any()) } doReturn "hint" }

	@Test fun newModelAfterReconnectWaitsForDiscovery() {
		val updater = CarInformationUpdater(MockAppSettings())
		val connected = updater.isConnected
		val current = updater.currentCapabilities
		val cached = CarInformation.cachedCapabilities
		try {
			updater.isConnected = true
			updater.onCapabilities(mapOf("hmi.type" to "BMW ID7"))
			updater.isConnected = false
			assertTrue(updater.currentCapabilities.isEmpty())
			assertEquals("BMW ID7", updater.capabilities["hmi.type"])
			updater.isConnected = true
			whenever(connection.isBCLConnected).thenReturn(true)
			val fresh = ConnectionStatusModel(connection, CarInformation())
			fresh.update()
			assertFalse(fresh.isBmwId7.value!!)
			updater.onCapabilities(mapOf("hmi.type" to "BMW ID7"))
			fresh.update()
			assertTrue(fresh.isBmwId7.value!!)
		} finally {
			CarInformation.isConnected = connected
			CarInformation.currentCapabilities = current
			CarInformation.cachedCapabilities = cached
		}
	}

	@Test fun onlyLiveExplicitBmwId7IsIdentified() {
		whenever(info.capabilities).thenReturn(mapOf("hmi.type" to "BMW ID7"))
		whenever(connection.isA2dpConnected).thenReturn(true)
		whenever(connection.btCarBrand).thenReturn("BMW")
		model.update()
		assertFalse(model.isBmwId7.value!!)
		context.run(model.bluetoothAppsHint.value!!)
		verify(context).getString(R.string.connection_check_id7)
		whenever(connection.isBCLConnected).thenReturn(true)
		for (type in listOf("BMW ID70", "BMW ID6L", "J29 ID7", "MINI ID7", "BMW ID7")) {
			whenever(info.currentCapabilities).thenReturn(mapOf("hmi.type" to type))
			model.update()
			assertEquals(type == "BMW ID7", model.isBmwId7.value)
		}
		whenever(connection.isBCLConnected).thenReturn(false)
		model.update()
		assertFalse(model.isBmwId7.value!!)
		whenever(connection.isBCLConnected).thenReturn(true)
		model.update()
		assertFalse(model.isBmwId7.value!!) // no fresh capabilities yet
	}

	@Test fun usbAccessoryGuidanceSeparatesAppConflictsFromMissingTunnel() = coroutines.runBlockingTest {
		whenever(connection.isUsbConnected).thenReturn(true)
		whenever(connection.isUsbAccessoryConnected).thenReturn(true)
		whenever(connection.isBMWMineInstalled).thenReturn(true)
		model.update()
		delay(10500)
		context.run(model.hintBclDisconnected.value!!)
		verify(context).getString(R.string.connection_usb_waiting)
		whenever(connection.isBMWConnectedInstalled).thenReturn(true)
		model.update()
		context.run(model.hintBclDisconnected.value!!)
		verify(context).getString(R.string.connection_app_conflict)
	}

	@Test fun visibleAccessoryOverridesMissingUsbBroadcast() {
		whenever(connection.isUsbAccessoryConnected).thenReturn(true)
		model.update()
		assertTrue(model.isUsbConnected.value!!)
		assertTrue(model.isUsbAccessory.value!!)
		assertFalse(model.isUsbCharging.value!!)
	}

	@Test fun bmwNearbyHintClearsOnTunnelConnection() = coroutines.runBlockingTest {
		whenever(connection.isSPPAvailable).thenReturn(true)
		whenever(connection.btCarBrand).thenReturn("BMW")
		whenever(connection.isBMWMineInstalled).thenReturn(true)
		whenever(connection.requiresNearbyPermission).thenReturn(true)
		model.update()
		delay(10500)
		context.run(model.hintBclDisconnected.value!!)
		verify(context).getString(R.string.connection_bmw_nearby)
		whenever(connection.isBCLConnected).thenReturn(true)
		model.update()
		assertEquals("", context.run(model.hintBclDisconnected.value!!))
	}

	@Test fun miniPermissionHintRequiresMatchingBrand() = coroutines.runBlockingTest {
		whenever(connection.isSPPAvailable).thenReturn(true)
		whenever(connection.btCarBrand).thenReturn("MINI")
		whenever(connection.isMiniMineInstalled).thenReturn(true)
		whenever(connection.requiresNearbyPermission).thenReturn(true)
		model.update()
		delay(10500)
		context.run(model.hintBclDisconnected.value!!)
		verify(context).getString(R.string.connection_mini_nearby)
		whenever(connection.isMiniMineDevicePermission).thenReturn(true)
		model.update()
		context.run(model.hintBclDisconnected.value!!)
		verify(context).getString(R.string.txt_setup_enable_minimine)
	}
}
