package me.hufman.androidautoidrive

import org.mockito.kotlin.*
import io.bimmergestalt.idriveconnectkit.GenericRHMIDimensions
import me.hufman.androidautoidrive.carapp.*
import me.hufman.androidautoidrive.carapp.maps.FrameUpdater
import me.hufman.androidautoidrive.carapp.maps.MapAppMode
import me.hufman.androidautoidrive.carapp.maps.views.MenuView
import me.hufman.androidautoidrive.utils.removeFirst
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIApplicationConcrete
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIProperty
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIState
import io.bimmergestalt.idriveconnectkit.rhmi.deserialization.loadFromXML
import me.hufman.androidautoidrive.carapp.music.MusicAppMode
import me.hufman.androidautoidrive.cds.CDSDataProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.*

class FullImageViewTest {
	private lateinit var fullImageState: RHMIState
	private lateinit var carApp: RHMIApplicationConcrete

	@Before
	fun setUp() {
		val widgetStream = this.javaClass.classLoader!!.getResourceAsStream("ui_description_onlineservices_v2.xml")
		this.carApp = RHMIApplicationConcrete()
		this.carApp.loadFromXML(widgetStream?.readBytes() as ByteArray)
		val unclaimedStates = LinkedList(carApp.states.values)
		this.fullImageState = unclaimedStates.removeFirst { FullImageView.fits(it) }
	}

	@Test fun discoveryUpdatesOpenMapAndMenuWithoutRefocusing() {
		val current = CarInformation.currentCapabilities
		val cached = CarInformation.cachedCapabilities
		val settings = MockAppSettings()
		val wide = AppSettings.KEYS.MAP_WIDESCREEN
		settings[wide] = "true"
		val updater = CarInformationUpdater(settings)
		try {
			CarInformation.currentCapabilities = emptyMap()
			CarInformation.cachedCapabilities = mapOf("hmi.version" to "EntryEvo_ID5_1907")
			val mode = MapAppMode.build(GenericRHMIDimensions(1280, 480), settings, CDSDataProvider(), MusicAppMode.TRANSPORT_PORTS.USB)
			val frames = mock<FrameUpdater>()
			val image = FullImageView(fullImageState, "Map", mode, mock(), frames)
			val menu = MenuView(carApp.states.values.first { MenuView.fits(it) }, mock(), mock(), frames, mode)
			image.initWidgets()
			menu.initWidgets(fullImageState, mock())
			mode.observeCapabilities { menu.refreshSettings(); image.refreshWindow() }
			fullImageState.focusCallback!!.onFocus(true)
			verify(frames).showWindow(743, 480, image.imageModel)
			assertFalse(wide in menu.settingsView.settings)
			updater.onCapabilities(mapOf("hmi.version" to "NBTevo_ID5_1907"))
			verify(frames).showWindow(1211, 480, image.imageModel)
			assertTrue(wide in menu.settingsView.settings)
			updater.onCapabilities(mapOf("hmi.version" to "EntryEvo_ID5_2007"))
			verify(frames, times(2)).showWindow(743, 480, image.imageModel)
			assertFalse(wide in menu.settingsView.settings)
			assertEquals("true", settings[wide])
			fullImageState.focusCallback!!.onFocus(false)
			updater.onCapabilities(mapOf("hmi.version" to "NBTevo_ID5_1907"))
			verify(frames, times(1)).showWindow(1211, 480, image.imageModel)
			assertTrue(wide in menu.settingsView.settings)
			mode.observeCapabilities(null)
			updater.onCapabilities(mapOf("hmi.version" to "EntryEvo_ID5_2007"))
			assertTrue(wide in menu.settingsView.settings)
		} finally {
			CarInformation.currentCapabilities = current
			CarInformation.cachedCapabilities = cached
		}
	}

	@Test
	fun testInitialize() {
		val appSettings = MockAppSettings()
		appSettings[AppSettings.KEYS.MAP_WIDESCREEN] = "false"
		val fullImageConfig = MapAppMode.build(GenericRHMIDimensions(1280, 480), appSettings, CDSDataProvider(), MusicAppMode.TRANSPORT_PORTS.USB)
		val fullImageView = FullImageView(this.fullImageState, "Map", fullImageConfig, mock(), mock())
		fullImageView.initWidgets()
		assertEquals(743, fullImageView.imageComponent.properties[RHMIProperty.PropertyId.WIDTH.id]?.value)
		assertEquals(480, fullImageView.imageComponent.properties[RHMIProperty.PropertyId.HEIGHT.id]?.value)

		appSettings[AppSettings.KEYS.MAP_WIDESCREEN] = "true"
		val current = CarInformation.currentCapabilities
		try {
			CarInformation.currentCapabilities = mapOf("hmi.version" to "NBTevo_ID5_1907")
			fullImageView.initWidgets()
		} finally {
			CarInformation.currentCapabilities = current
		}
		assertEquals(1211, fullImageView.imageComponent.properties[RHMIProperty.PropertyId.WIDTH.id]?.value)
		assertEquals(480, fullImageView.imageComponent.properties[RHMIProperty.PropertyId.HEIGHT.id]?.value)
	}

	@Test
	fun testInteraction() {
		val appSettings = MockAppSettings()
		appSettings[AppSettings.KEYS.MAP_INVERT_SCROLL] = "false"
		val fullImageConfig = MapAppMode.build(GenericRHMIDimensions(1280, 480), appSettings, CDSDataProvider(), MusicAppMode.TRANSPORT_PORTS.USB)
		val mockInteraction = mock<FullImageInteraction> {
			on { getClickState() } doReturn RHMIState.PlainState(carApp, 99)
		}

		val fullImageView = FullImageView(this.fullImageState, "Map", fullImageConfig, mockInteraction, mock())
		fullImageView.initWidgets()

		// handle a bookmark click
		fullImageView.inputList.getAction()?.asRAAction()?.rhmiActionCallback?.onActionEvent(mapOf(1.toByte() to 3, 43.toByte() to 2))
		assertEquals(fullImageState.id, carApp.triggeredEvents[6]?.get(0))
		verify(mockInteraction, never()).click()

		// navigate up
		fullImageView.inputList.getSelectAction()?.asRAAction()?.rhmiActionCallback?.onActionEvent(mapOf(1.toByte() to 2))
		verify(mockInteraction).navigateUp()
		// it should reset the focus back to the middle of the list
		assertEquals("Reset scroll back to neutral" , 3, carApp.triggeredEvents[6]?.get(41))
		assertEquals("Reset scroll back to neutral" , fullImageView.inputList.id, carApp.triggeredEvents[6]?.get(0))
		// navigate down
		fullImageView.inputList.getSelectAction()?.asRAAction()?.rhmiActionCallback?.onActionEvent(mapOf(1.toByte() to 4))
		verify(mockInteraction).navigateUp()
		// it should reset the focus back to the middle of the list
		assertEquals("Reset scroll back to neutral" , 3, carApp.triggeredEvents[6]?.get(41))
		assertEquals("Reset scroll back to neutral" , fullImageView.inputList.id, carApp.triggeredEvents[6]?.get(0))

		// try inverted mode
		appSettings[AppSettings.KEYS.MAP_INVERT_SCROLL] = "true"
		fullImageView.inputList.getSelectAction()?.asRAAction()?.rhmiActionCallback?.onActionEvent(mapOf(1.toByte() to 2))
		verify(mockInteraction, times(2)).navigateDown()      // inverted

		// try to click
		fullImageView.inputList.getAction()?.asRAAction()?.rhmiActionCallback?.onActionEvent(mapOf(1.toByte() to 3))
		assertEquals(99, carApp.triggeredEvents[6]?.get(0))
		verify(mockInteraction).getClickState()
		verify(mockInteraction).click()
	}
}