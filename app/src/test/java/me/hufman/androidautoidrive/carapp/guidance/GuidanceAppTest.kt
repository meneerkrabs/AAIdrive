package me.hufman.androidautoidrive.carapp.guidance

import de.bmw.idrive.BMWRemoting
import de.bmw.idrive.BMWRemotingClient
import io.bimmergestalt.idriveconnectkit.GenericRHMIDimensions
import io.bimmergestalt.idriveconnectkit.IDriveConnection
import io.bimmergestalt.idriveconnectkit.android.CarAppResources
import io.bimmergestalt.idriveconnectkit.android.security.SecurityAccess
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIComponent
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIProperty.PropertyId
import me.hufman.androidautoidrive.MockBMWRemotingServer
import me.hufman.androidautoidrive.projection.MapOutput
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.*

class GuidanceAppTest {
	private val server = spy(MockBMWRemotingServer())
	private val dimensions = GenericRHMIDimensions(800, 480)
	private val icon = byteArrayOf(1, 2, 3)
	private val sizes = mutableListOf<Pair<Int, Int>>()
	private var frame = byteArrayOf(10)
	private var duringRender: () -> Unit = {}
	private lateinit var app: GuidanceApp
	private lateinit var client: BMWRemotingClient
	private val image get() = server.rhmiApp.components.getValue(132) as RHMIComponent.Image
	private val sent get() = (server.data[image.model] as BMWRemoting.RHMIResourceData).data

	@Before fun setUp() {
		val assets = mock<CarAppResources> {
			on { getAppCertificate(any()) } doAnswer { ByteArray(0).inputStream() }
			on { getUiDescription() } doAnswer { javaClass.classLoader!!.getResourceAsStream("ui_description_onlineservices_v2.xml") }
			on { getImagesDB("common") } doAnswer { ByteArray(0).inputStream() }
		}
		val security = mock<SecurityAccess> {
			on { signChallenge(any(), any()) } doReturn ByteArray(512)
		}
		IDriveConnection.mockRemotingServer = server
		app = GuidanceApp(mock(), { security.signChallenge(challenge = it) }, assets, dimensions, "Route", icon) { width, height ->
			sizes.add(width to height)
			frame.also { duringRender() }
		}
		client = IDriveConnection.mockRemotingClient!!
	}

	@After fun tearDown() {
		if (::app.isInitialized) app.disconnect()
		IDriveConnection.mockRemotingServer = null
		IDriveConnection.mockRemotingClient = null
	}

	private fun focus(active: Boolean) {
		client.rhmi_onHmiEvent(1, "", 19, 1, mapOf(4.toByte() to active))
	}

	private val input by lazy { server.rhmiApp.components.getValue(133) as RHMIComponent.List }
	private val select get() = input.getSelectAction()!!.asRAAction()!!.id
	private val click get() = input.getAction()!!.asRAAction()!!.id
	private fun turn(row: Int) = client.rhmi_onActionEvent(1, "", select, mapOf(1.toByte() to row))
	private fun press(source: Int = 0) = client.rhmi_onActionEvent(1, "", click, mapOf(1.toByte() to 3, 43.toByte() to source))

	private fun assertCentered() {
		assertEquals(input.id, server.triggeredEvents[6]?.get(0.toByte()))
		assertEquals(3, server.triggeredEvents[6]?.get(41.toByte()))
		server.triggeredEvents.clear()
	}

	@Test fun rotaryRecentersOnlyOnRealMovementAndClickRepeats() {
		val steps = mutableListOf<Int>()
		var repeats = 0
		app.setMapControls({ steps.add(it) }, { repeats++ })
		assertTrue(server.triggeredEvents.isEmpty())
		focus(true)
		assertCentered()
		verify(server).rhmi_addActionEventHandler(eq(1), any(), eq(select))
		verify(server).rhmi_addActionEventHandler(eq(1), any(), eq(click))
		assertEquals(true, server.properties[input.id]?.get(PropertyId.VISIBLE.id))
		assertEquals(7, server.listData.getValue(input.model).single().totalRows)
		turn(0) // initial default selection before the head unit applies focus
		turn(3)
		turn(-1)
		turn(7)
		client.rhmi_onActionEvent(1, "", select, null)
		assertTrue(server.triggeredEvents.isEmpty())
		turn(4)
		assertCentered()
		turn(3)
		turn(2)
		assertCentered()
		turn(3)
		press(2) // bookmark
		press()
		verify(server, times(2)).rhmi_ackActionEvent(1, click, 1, true)
		assertEquals(listOf(1, -1), steps)
		assertEquals(1, repeats)
		assertTrue(server.triggeredEvents.isEmpty())
	}

	@Test fun replacingControlsDoesNotRefocusOrRequireACenterEcho() {
		focus(true)
		app.setMapControls({ fail("Old zoom") }, { fail("Old repeat") })
		assertCentered()
		val steps = mutableListOf<Int>()
		app.setMapControls({ steps.add(it) }, { error("Voice unavailable") })
		focus(true)
		press()
		assertTrue(server.triggeredEvents.isEmpty())
		turn(4)
		assertCentered()
		turn(4)
		assertCentered()
		assertEquals(listOf(1, 1), steps)
		verify(server).rhmi_addActionEventHandler(eq(1), any(), eq(select))
	}

	@Test fun controlsRequireConfirmedFocusAndStopOnDetachOrDisconnect() {
		val unexpected = { fail("Inactive control") }
		fun attach() = app.setMapControls({ unexpected() }, unexpected)
		fun ignored() {
			turn(3); turn(4); press()
			assertTrue(server.triggeredEvents.isEmpty())
		}
		attach()
		app.open()
		server.triggeredEvents.clear()
		ignored()
		focus(true)
		assertCentered()
		focus(false)
		ignored()
		focus(true)
		assertCentered()
		app.clearMapControls()
		assertEquals(false, server.properties[input.id]?.get(PropertyId.VISIBLE.id))
		ignored()
		attach()
		assertCentered()
		app.disconnect()
		attach()
		focus(true)
		ignored()
	}

	@Test fun idleCardCanAppearBeforeAnyFocusAndANumericFocusKeyRestoresUpdates() {
		// The initial empty card is allowed before focus. A live frame is not.
		app.refresh(clear = true)
		assertEquals(MapOutput.CLOSED, app.output.value)
		val idle = frame
		frame = byteArrayOf(21)
		app.refresh()
		assertArrayEquals(idle, sent)
		client.rhmi_onHmiEvent(1, "", 19, 1, mapOf(4 to true))
		assertEquals(MapOutput.READY, app.output.value)
		assertArrayEquals("The explicit focus signal must replace the idle card", frame, sent)
		client.rhmi_onHmiEvent(1, "", 19, 1, mapOf(4 to false))
		assertEquals(MapOutput.CLOSED, app.output.value)
		frame = byteArrayOf(22)
		app.refresh()
		assertArrayEquals(byteArrayOf(21), sent)
	}

	@Test fun unrelatedFocusNeverEnablesMapImages() {
		app.refresh(clear = true)
		frame = byteArrayOf(23)
		client.rhmi_onHmiEvent(2, "", 19, 1, mapOf(4.toByte() to true))
		client.rhmi_onHmiEvent(1, "", 132, 1, mapOf(4 to true))
		client.rhmi_onHmiEvent(1, "", 19, 1, mapOf(4 to "true"))
		client.rhmi_onHmiEvent(1, "", 19, 1, mapOf(4.toByte() to false, 4 to true))
		client.rhmi_onHmiEvent(1, "", 19, 1, mapOf(4.toByte() to true, 4 to false))
		app.refresh()
		assertArrayEquals(byteArrayOf(10), sent)
	}

	@Test fun navigationEntryOpensOnlyOnExplicitStart() {
		val id = server.amApps.single()
		verify(server).am_registerApp(eq(1), eq(id), argThat<MutableMap<*, *>> {
			get(1) == "Route" && get(2) == icon && get(3) == "Navigation" && get(8) == 19
		})
		app.refresh()
		client.am_onAppEvent(1, "", "other", BMWRemoting.AMEvent.AM_APP_START)
		assertTrue(server.triggeredEvents.isEmpty())
		assertTrue(sizes.isEmpty())
		client.am_onAppEvent(1, "", id, BMWRemoting.AMEvent.AM_APP_START)
		assertEquals(19, server.triggeredEvents[6]?.get(0.toByte()))
		assertArrayEquals(frame, sent)
	}

	@Test fun focusShowsLatestCardWithoutStealingFocus() {
		focus(true)
		assertEquals(dimensions.visibleWidth to dimensions.visibleHeight, sizes.single())
		val properties = server.properties.getValue(image.id)
		assertEquals(dimensions.visibleWidth, properties[PropertyId.WIDTH.id])
		assertEquals(dimensions.visibleHeight, properties[PropertyId.HEIGHT.id])
		assertEquals(true, properties[PropertyId.VISIBLE.id])
		assertEquals(false, server.properties[133]?.get(PropertyId.VISIBLE.id))
		frame = byteArrayOf(20)
		app.refresh()
		assertArrayEquals(frame, sent)
		focus(false)
		frame = byteArrayOf(30)
		app.refresh()
		assertEquals(2, sizes.size)
		assertArrayEquals(byteArrayOf(20), sent)
		focus(true)
		assertArrayEquals(frame, sent)
		assertTrue(server.triggeredEvents.isEmpty())
	}

	@Test fun xmlEntryAcknowledgesWithoutForcingFocus() {
		assertEquals(19, server.data[384])
		verify(server).rhmi_addActionEventHandler(eq(1), any(), eq(382))
		client.rhmi_onActionEvent(1, "", 382, null)
		verify(server).rhmi_ackActionEvent(1, 382, 1, true)
		assertTrue(server.triggeredEvents.isEmpty())
	}

	@Test fun dropsFramesOvertakenByAnUpdateOrFocusLoss() {
		duringRender = {
			duringRender = {}
			frame = byteArrayOf(50)
			app.refresh()
		}
		focus(true)
		assertArrayEquals(byteArrayOf(50), sent)
		duringRender = { focus(false) }
		frame = byteArrayOf(60)
		app.refresh()
		assertArrayEquals(byteArrayOf(50), sent)
	}

	@Test fun focusLossDoesNotCancelClear() {
		app.open()
		frame = byteArrayOf(0)
		duringRender = { focus(false) }
		app.refresh(clear = true)
		assertArrayEquals(frame, sent)
	}

	@Test fun aRefocusPrefersTheNewestFrame() {
		app.open()
		frame = byteArrayOf(21)
		duringRender = {
			duringRender = {}
			focus(false)
			frame = byteArrayOf(22)
			focus(true)
		}
		app.refresh()
		assertArrayEquals(byteArrayOf(22), sent)
	}

	@Test fun clearSupersedesRunningRenderAndWritesWhileUnfocused() {
		app.open()
		frame = byteArrayOf(88)
		duringRender = { app.invalidate() }
		app.refresh()
		assertArrayEquals(byteArrayOf(10), sent)
		duringRender = {}
		focus(false)
		frame = byteArrayOf(0)
		app.refresh(clear = true)
		assertArrayEquals(frame, sent)
	}

	@Test fun simulatorOpenAndLateCallbacksAfterDisconnect() {
		app.open()
		assertArrayEquals(frame, sent)
		frame = byteArrayOf(40)
		app.refresh()
		assertArrayEquals(frame, sent)
		app.disconnect()
		server.triggeredEvents.clear()
		app.open()
		focus(true)
		app.refresh()
		assertEquals(2, sizes.size)
		assertTrue(server.triggeredEvents.isEmpty())
	}

	@Test fun menuDismissalRequiresRealFocusLossOrFocusedDisconnect() {
		var dismissed = 0
		app.setMapControls({}, {}, { dismissed++ })
		app.open()
		focus(false)
		assertEquals(0, dismissed)
		focus(true)
		client.rhmi_onHmiEvent(2, "", 19, 1, mapOf(4 to false))
		client.rhmi_onHmiEvent(1, "", 132, 1, mapOf(4 to false))
		assertEquals(0, dismissed)
		focus(false)
		focus(false)
		assertEquals(1, dismissed)
		focus(true)
		app.disconnect()
		focus(false)
		app.disconnect()
		assertEquals(2, dismissed)
	}

	@Test fun detachedControlsCannotDismissAnotherMenu() {
		focus(true)
		app.setMapControls({}, {}, { fail("Detached menu") })
		app.clearMapControls()
		focus(false)
		app.disconnect()
	}
}