package me.hufman.androidautoidrive.carapp.guidance

import android.util.Log
import de.bmw.idrive.BMWRemoting
import de.bmw.idrive.BaseBMWRemotingClient
import io.bimmergestalt.idriveconnectkit.IDriveConnection
import io.bimmergestalt.idriveconnectkit.RHMIDimensions
import io.bimmergestalt.idriveconnectkit.RHMIUtils.rhmi_setResourceCached
import io.bimmergestalt.idriveconnectkit.android.CarAppResources
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionStatus
import io.bimmergestalt.idriveconnectkit.rhmi.*
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIProperty.PropertyId
import io.bimmergestalt.idriveconnectkit.rhmi.deserialization.loadFromXML
import me.hufman.androidautoidrive.carapp.AMCategory
import me.hufman.androidautoidrive.carapp.FocusTriggerController
import me.hufman.androidautoidrive.carapp.FullImageView

private const val APP_ID = "androidautoidrive.guidance"
private const val IDENT = "me.hufman.$APP_ID"

/** A single read-only RHMI image. Only an explicit open requests car focus. */
class GuidanceApp(status: IDriveConnectionStatus, sign: (ByteArray) -> ByteArray, assets: CarAppResources,
                  dimensions: RHMIDimensions, name: String, icon: ByteArray,
                  private val render: (Int, Int) -> ByteArray) {
	private val width = dimensions.visibleWidth.coerceAtLeast(1)
	private val height = dimensions.visibleHeight.coerceAtLeast(1)
	private val connection = IDriveConnection.getEtchConnection(status.host ?: "127.0.0.1", status.port ?: 8003, Listener())
	private val state: RHMIState
	private val image: RHMIModel.RaImageModel
	private val focus: FocusTriggerController
	private var active = false
	private var disconnected = false
	private val generation = java.util.concurrent.atomic.AtomicLong()

	init {
		try {
			val certificate = requireNotNull(assets.getAppCertificate(status.brand ?: "")).use { it.readBytes() }
			val challenge = connection.sas_certificate(certificate)
			connection.sas_login(sign(challenge))
			val description = requireNotNull(assets.getUiDescription()).use { it.readBytes() }
			val handle = connection.rhmi_create(null, BMWRemoting.RHMIMetaData(IDENT, BMWRemoting.VersionInfo(0, 1, 0), IDENT, "me.hufman"))
			connection.rhmi_setResourceCached(handle, BMWRemoting.RHMIResourceType.DESCRIPTION, description.inputStream())
			connection.rhmi_setResourceCached(handle, BMWRemoting.RHMIResourceType.IMAGEDB, assets.getImagesDB("common"))
			connection.rhmi_initialize(handle)
			val app = RHMIApplicationSynchronized(RHMIApplicationIdempotent(RHMIApplicationEtch(connection, handle)), connection)
			app.loadFromXML(description)
			state = app.states.values.first { FullImageView.fits(it) }
			focus = FocusTriggerController(app.events.values.filterIsInstance<RHMIEvent.FocusEvent>().first()) {}
			val component = state.componentsList.filterIsInstance<RHMIComponent.Image>().first()
			image = requireNotNull(component.getModel()?.asRaImageModel())
			state.getTextModel()?.asRaDataModel()?.value = name
			state.setProperty(PropertyId.HMISTATE_TABLETYPE, 3)
			state.setProperty(PropertyId.HMISTATE_TABLELAYOUT, "1,0,7")
			state.componentsList.forEach { it.setVisible(it == component) }
			component.setProperty(PropertyId.POSITION_X.id, -dimensions.paddingLeft)
			component.setProperty(PropertyId.POSITION_Y.id, -dimensions.paddingTop)
			component.setProperty(PropertyId.WIDTH.id, width)
			component.setProperty(PropertyId.HEIGHT.id, height)
			// The XML entry is a synchronous combined action: acknowledge its RA half
			// so the head unit can follow the HMI target without another focus request.
			app.components.values.filterIsInstance<RHMIComponent.EntryButton>().forEach {
				val action = it.getAction()
				action?.asHMIAction()?.getTargetModel()?.asRaIntModel()?.value = state.id
				action?.asRAAction()?.let { ra -> connection.rhmi_addActionEventHandler(handle, IDENT, ra.id) }
			}
			state.focusCallback = FocusCallback { focused ->
				synchronized(connection) {
					// Losing focus must not discard an in-flight privacy clear. The active
					// check still rejects ordinary frames. Regaining focus starts a new render.
					active = focused && !disconnected
					if (active) generation.incrementAndGet()
				}
				if (focused) refresh()
			}
			connection.rhmi_addHmiEventHandler(handle, IDENT, state.id, -1)

			val am = connection.am_create("0", byteArrayOf(0, 0, 0, 0, 0, 2, 0, 0))
			connection.am_addAppEventHandler(am, IDENT)
			val info = mutableMapOf<Int, Any>(
				0 to 145, 1 to name, 2 to icon, 3 to AMCategory.NAVIGATION.value,
				4 to true, 5 to 800, 8 to state.id
			)
			for (language in 101..123) info[language] = name
			connection.am_registerApp(am, APP_ID, info)
		} catch (e: Exception) {
			disconnect()
			throw e
		}
	}

	fun open() {
		synchronized(connection) {
			if (disconnected) return
			active = try {
				focus.focusState(state, false)
			} catch (e: Exception) {
				false
			}
		}
		refresh()
	}

	fun invalidate() { generation.incrementAndGet() }

	fun refresh(clear: Boolean = false) {
		val request = synchronized(connection) {
			if ((!active && !clear) || disconnected) return
			generation.incrementAndGet()
		}
		try {
			// Rendering may overlap a newer car-handler update, focus loss or teardown.
			val bytes = render(width, height)
			synchronized(connection) {
				if ((active || clear) && !disconnected && request == generation.get()) image.value = bytes
			}
		} catch (e: Exception) {
			Log.w("GuidanceApp", "Could not update guidance image")
		}
	}

	fun disconnect() {
		synchronized(connection) {
			if (disconnected) return
			disconnected = true
			active = false
		}
		try {
			IDriveConnection.disconnectEtchConnection(connection)
		} catch (_: java.io.IOError) {
		} catch (_: Exception) {}
	}

	private inner class Listener: BaseBMWRemotingClient() {
		override fun am_onAppEvent(handle: Int?, ident: String?, appId: String?, event: BMWRemoting.AMEvent?) {
			if (appId == APP_ID && event == BMWRemoting.AMEvent.AM_APP_START) open()
		}

		override fun rhmi_onActionEvent(handle: Int?, ident: String?, actionId: Int?, args: MutableMap<*, *>?) {
			synchronized(connection) {
				if (!disconnected) connection.rhmi_ackActionEvent(handle, actionId, 1, true)
			}
		}

		override fun rhmi_onHmiEvent(handle: Int?, ident: String?, componentId: Int?, eventId: Int?, args: MutableMap<*, *>?) {
			if (componentId == state.id) state.onHmiEvent(eventId, args)
		}
	}
}
