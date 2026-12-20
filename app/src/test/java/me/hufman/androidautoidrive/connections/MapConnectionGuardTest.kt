package me.hufman.androidautoidrive.connections

import io.bimmergestalt.idriveconnectkit.GenericRHMIDimensions
import me.hufman.androidautoidrive.AppSettings
import me.hufman.androidautoidrive.CarInformation
import me.hufman.androidautoidrive.MockAppSettings
import me.hufman.androidautoidrive.carapp.maps.MapAppMode
import me.hufman.androidautoidrive.carapp.music.MusicAppMode
import me.hufman.androidautoidrive.cds.CDSDataProvider
import org.junit.Assert.*
import org.junit.Test

class MapConnectionGuardTest {
	@Test fun cachedWideCarDoesNotEnableWideFramesBeforeDiscovery() {
		val current = CarInformation.currentCapabilities
		val cached = CarInformation.cachedCapabilities
		try {
			CarInformation.cachedCapabilities = mapOf("hmi.version" to "NBTevo_ID5_1907")
			CarInformation.currentCapabilities = emptyMap()
			val settings = MockAppSettings()
			settings[AppSettings.KEYS.MAP_WIDESCREEN] = "true"
			val mode = MapAppMode.build(GenericRHMIDimensions(1280, 480), settings, CDSDataProvider(), MusicAppMode.TRANSPORT_PORTS.USB)
			assertFalse(mode.isWidescreen)
			assertFalse(AppSettings.KEYS.MAP_WIDESCREEN in mode.settings)
			CarInformation.currentCapabilities = mapOf("hmi.version" to "EntryEvo_ID5_2007")
			assertFalse(mode.isWidescreen)
		} finally {
			CarInformation.currentCapabilities = current
			CarInformation.cachedCapabilities = cached
		}
	}

	@Test fun entryEvoUsesNarrowWindowWithoutChangingOtherCars() {
		val settings = MockAppSettings()
		val wide = AppSettings.KEYS.MAP_WIDESCREEN
		settings[wide] = "true"
		val original = CarInformation.currentCapabilities
		fun mode() = MapAppMode.build(GenericRHMIDimensions(1280, 480), settings, CDSDataProvider(), MusicAppMode.TRANSPORT_PORTS.USB)
		try {
			CarInformation.currentCapabilities = mapOf("hmi.version" to "EntryEvo_ID5_1907_Release", "hmi.type" to "BMW ID6L")
			val guarded = mode()
			assertFalse(guarded.isWidescreen)
			assertFalse(wide in guarded.settings)
			assertEquals("true", settings[wide])
			CarInformation.currentCapabilities = mapOf("hmi.version" to "NBTevo_ID5_1907")
			val other = mode()
			assertTrue(other.isWidescreen)
			assertTrue(wide in other.settings)
			assertTrue(guarded.rhmiDimensions.visibleWidth < other.rhmiDimensions.visibleWidth)
			CarInformation.currentCapabilities = mapOf("hmi.version" to "EntryEvo_ID5_2007")
			assertFalse(other.isWidescreen) // discovery can finish after map startup
			assertFalse(wide in other.settings)
		} finally {
			CarInformation.currentCapabilities = original
		}
	}
}
