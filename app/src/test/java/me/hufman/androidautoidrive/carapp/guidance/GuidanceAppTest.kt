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
}
