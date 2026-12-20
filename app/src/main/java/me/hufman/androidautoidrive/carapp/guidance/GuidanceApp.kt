package me.hufman.androidautoidrive.carapp.guidance

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import me.hufman.androidautoidrive.projection.MapOutput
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

private const val CENTER = 3

/** Read-only by default. Only an explicit open requests state focus. */
class GuidanceApp(status: IDriveConnectionStatus, sign: (ByteArray) -> ByteArray, assets: CarAppResources,
                  dimensions: RHMIDimensions, name: String, icon: ByteArray,
                  private val render: (Int, Int) -> ByteArray) {
	private val width = dimensions.visibleWidth.coerceAtLeast(1)
	private val height = dimensions.visibleHeight.coerceAtLeast(1)
	private val connection = IDriveConnection.getEtchConnection(status.host ?: "127.0.0.1", status.port ?: 8003, Listener())
	private val state: RHMIState
	private val image: RHMIModel.RaImageModel
	private val focus: FocusTriggerController
	private val handle: Int
	private val input: RHMIComponent.List
	private class Controls(val zoom: (Int) -> Unit, val repeatTurn: () -> Unit, val onFocusLost: () -> Unit)
	private var controls: Controls? = null
	private var inputReady = false
	private var initialSelection = true
	private var stateFocused = false // open() permits rendering before actual HMI focus
	private val display = MutableStateFlow(MapOutput.CLOSED)
	internal val output: StateFlow<MapOutput> = display
	private var active = false
		set(value) {
			field = value
			display.value = if (value) MapOutput.READY else MapOutput.CLOSED
		}
	private var disconnected = false
	private val generation = java.util.concurrent.atomic.AtomicLong()

	init {
		try {
			val certificate = requireNotNull(assets.getAppCertificate(status.brand ?: "")).use { it.readBytes() }
			val challenge = connection.sas_certificate(certificate)
			connection.sas_login(sign(challenge))
			val description = requireNotNull(assets.getUiDescription()).use { it.readBytes() }
			handle = connection.rhmi_create(null, BMWRemoting.RHMIMetaData(IDENT, BMWRemoting.VersionInfo(0, 1, 0), IDENT, "me.hufman"))
			connection.rhmi_setResourceCached(handle, BMWRemoting.RHMIResourceType.DESCRIPTION, description.inputStream())
			connection.rhmi_setResourceCached(handle, BMWRemoting.RHMIResourceType.IMAGEDB, assets.getImagesDB("common"))
			connection.rhmi_initialize(handle)
			val app = RHMIApplicationSynchronized(RHMIApplicationIdempotent(RHMIApplicationEtch(connection, handle)), connection)
			app.loadFromXML(description)
			state = app.states.values.first { FullImageView.fits(it) }
			focus = FocusTriggerController(app.events.values.filterIsInstance<RHMIEvent.FocusEvent>().first()) {}
			input = state.componentsList.filterIsInstance<RHMIComponent.List>().first()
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
				val dismiss = synchronized(connection) {
					// Losing focus must not discard an in-flight privacy clear. The active
					// check still rejects ordinary frames. Regaining focus starts a new render.
					active = focused && !disconnected
					val wasFocused = stateFocused
					stateFocused = active
					if (active && !wasFocused && controls != null) centerInput(initial = true)
					if (active) generation.incrementAndGet()
					if (wasFocused && !active) controls?.onFocusLost else null
				}
				dismiss?.invoke()
				if (focused) refresh()
			}
			// Match MapApp's wildcard subscription; only accept our own state below.
			connection.rhmi_addHmiEventHandler(handle, IDENT, -1, -1)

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

	/** Callbacks run on the RHMI listener thread. Clockwise is +1. */
	fun setMapControls(zoom: (Int) -> Unit, repeatTurn: () -> Unit) =
			setMapControls(zoom, repeatTurn) {}

	internal fun setMapControls(zoom: (Int) -> Unit, repeatTurn: () -> Unit, onFocusLost: () -> Unit) {
		synchronized(connection) {
			if (disconnected) return
			try {
				if (!inputReady) {
					val select = input.getSelectAction()?.asRAAction() ?: return
					val click = input.getAction()?.asRAAction() ?: return
					val model = input.getModel()?.asRaListModel() ?: return
					// Same off-screen rotary list as FullImageView, without bookmark navigation.
					input.setProperty(PropertyId.POSITION_X.id, -50000)
					input.setProperty(PropertyId.POSITION_Y.id, 0)
					model.value = RHMIModel.RaListModel.RHMIListConcrete(3).apply {
						for (i in -CENTER..CENTER) addRow(arrayOf(i.toString(), "", ""))
					}
					connection.rhmi_addActionEventHandler(handle, IDENT, select.id)
					connection.rhmi_addActionEventHandler(handle, IDENT, click.id)
					inputReady = true
				}
				val attaching = controls == null
				if (attaching) input.setVisible(true)
				controls = Controls(zoom, repeatTurn, onFocusLost)
				if (attaching && stateFocused) centerInput(initial = true)
			} catch (_: Exception) {
				Log.w("GuidanceApp", "Could not enable map controls")
			}
		}
	}

	fun clearMapControls() {
		synchronized(connection) {
			if (controls == null) return
			controls = null
			try {
				input.setVisible(false)
			} catch (_: Exception) {
				Log.w("GuidanceApp", "Could not hide map controls")
			}
		}
	}

	private fun centerInput(initial: Boolean) {
		initialSelection = initial
		try {
			focus.focusComponent(input, CENTER)
		} catch (_: Exception) {
			Log.w("GuidanceApp", "Could not center map controls")
		}
	}

	private fun mapAction(actionId: Int, args: Map<*, *>?): (() -> Unit)? {
		val current = controls ?: return null
		if (!stateFocused) return null
		return when (actionId) {
			input.getAction()?.asRAAction()?.id -> {
				if ((args?.get(43.toByte()) as? Number)?.toInt() == 2) null else current.repeatTurn
			}
			input.getSelectAction()?.asRAAction()?.id -> {
				val row = (args?.get(1.toByte()) as? Number)?.toInt() ?: return null
				// Some units announce row zero before centering; others never echo the center.
				if (row !in 0..2 * CENTER || (initialSelection && row == 0)) return null
				initialSelection = false
				if (row == CENTER) return null
				centerInput(initial = false)
				return { current.zoom(if (row > CENTER) 1 else -1) }
			}
			else -> null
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
				if ((active || clear) && !disconnected && request == generation.get()) {
					image.value = bytes
					if (active) display.value = MapOutput.READY
				}
			}
		} catch (e: Exception) {
			synchronized(connection) {
				if (active && !disconnected && request == generation.get()) display.value = MapOutput.ERROR
			}
			Log.w("GuidanceApp", "Could not update guidance image")
		}
	}

	fun disconnect() {
		val dismiss = synchronized(connection) {
			if (disconnected) return
			val callback = if (stateFocused) controls?.onFocusLost else null
			disconnected = true
			controls = null
			stateFocused = false
			active = false
			callback
		}
		try {
			IDriveConnection.disconnectEtchConnection(connection)
		} catch (_: java.io.IOError) {
		} catch (_: Exception) {}
		dismiss?.invoke()
	}

	private inner class Listener: BaseBMWRemotingClient() {
		override fun am_onAppEvent(handle: Int?, ident: String?, appId: String?, event: BMWRemoting.AMEvent?) {
			if (appId == APP_ID && event == BMWRemoting.AMEvent.AM_APP_START) open()
		}

		override fun rhmi_onActionEvent(handle: Int?, ident: String?, actionId: Int?, args: MutableMap<*, *>?) {
			try {
				val callback = synchronized(connection) {
					if (disconnected || handle != this@GuidanceApp.handle || actionId == null) return
					connection.rhmi_ackActionEvent(handle, actionId, 1, true)
					mapAction(actionId, args)
				}
				// Never hold the remoting lock across service callbacks.
				callback?.invoke()
			} catch (_: Exception) {
				Log.w("GuidanceApp", "Could not handle guidance action")
			}
		}

		override fun rhmi_onHmiEvent(handle: Int?, ident: String?, componentId: Int?, eventId: Int?, args: MutableMap<*, *>?) {
			if (handle != this@GuidanceApp.handle || componentId != state.id || eventId != 1) return
			// The library only reads Byte keys. Accept the same Int key, but never
			// turn ambiguous or non-Boolean focus reports into permission to render.
			val byteKey = 4.toByte()
			val focused = args != null && if (args.containsKey(byteKey)) {
				args[byteKey] == true && (!args.containsKey(4) || args[4] == true)
			} else args[4] == true
			state.onHmiEvent(eventId, mapOf(byteKey to focused))
		}
	}
}