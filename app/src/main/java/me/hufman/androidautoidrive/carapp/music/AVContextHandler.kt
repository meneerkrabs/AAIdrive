package me.hufman.androidautoidrive.carapp.music

import android.util.Log
import de.bmw.idrive.BMWRemoting
import de.bmw.idrive.BMWRemotingServer
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionStatus
import me.hufman.androidautoidrive.music.MusicAppInfo
import me.hufman.androidautoidrive.music.MusicController
import me.hufman.androidautoidrive.utils.GraphicsHelpers

class AVContextHandler(val iDriveConnectionStatus: IDriveConnectionStatus, val carConnection: BMWRemotingServer, val controller: MusicController, val graphicsHelpers: GraphicsHelpers, val musicAppMode: MusicAppMode) {
	val MY_IDENT = "me.hufman.androidautoidrive.music"  // AM and AV ident string
	val TAG = "AVContextHandler"
	private val contextLock = Any()
	private var earlyGrant: Int? = null
	private var released = false
	@Volatile var avHandle: Int? = null
		private set
	@Volatile var currentContext = false  // whether we are the current playing app.. the car doesn't grantConnection if we are already connected
		private set
	@Volatile var currentState: BMWRemoting.AVPlayerState? = null // what state the car wishes we had
		private set

	/**
	 * Creates the avHandle
	 */
	fun createAvHandle() {
		if (avHandle != null) {
			// already done
			return
		}
		val instanceId = iDriveConnectionStatus.instanceId ?: 0
		if (instanceId <= 0) {
//			Log.w(TAG, "instanceId is null! skipping av handle creation for now")
		} else if (musicAppMode.shouldRequestAudioContext()) {
			Log.d(TAG, "instanceId == ${iDriveConnectionStatus.instanceId}")
			synchronized(carConnection) {
				if (avHandle != null) return
				val created = carConnection.av_create(instanceId, MY_IDENT)
				synchronized(contextLock) {
					if (earlyGrant != null && earlyGrant != created) {
						controller.invalidatePlaybackRequests()
						currentState = null
						currentContext = false
						released = false
					}
					avHandle = created
					earlyGrant = null
				}
			}
			Log.d(TAG, "AV handle: $avHandle")
		}
	}

	fun av_requestContext(app: MusicAppInfo) {
		controller.connectAppManually(app)  // prepare the music controller, so that av_connectionGranted can use it
		if (musicAppMode.shouldRequestAudioContext()) {
			synchronized(carConnection) {
				createAvHandle()    // make sure we have an avHandle
				val avHandle = avHandle
				if (!currentContext && avHandle != null) {
					Log.i(TAG, "Sending requestContext to car for ${app.name}")
					carConnection.av_requestConnection(avHandle, BMWRemoting.AVConnectionType.AV_CONNECTION_TYPE_ENTERTAINMENT)
				} else if (!currentContext && avHandle == null) {
					Log.i(TAG, "avHandle is not set up yet, not requesting context")
				}
			}
			synchronized(contextLock) {
				if ((currentContext && currentState == BMWRemoting.AVPlayerState.AV_PLAYERSTATE_PLAY) || avHandle == null) {
					enactPlayerState(BMWRemoting.AVPlayerState.AV_PLAYERSTATE_PLAY)
				}
			}
		} else {
			// acting as just a fancy controller for Bluetooth music, just play the app
			enactPlayerState(BMWRemoting.AVPlayerState.AV_PLAYERSTATE_PLAY)
		}
	}

	// A reconnect can grant audio before av_create. Only that grant (or our own handle)
	// identifies the session. Never treat an unknown session as a wildcard for STOP.
	private fun matches(handle: Int?) = handle != null && handle == (avHandle ?: earlyGrant)

	fun av_connectionGranted(handle: Int?) {
		synchronized(contextLock) {
			if (handle == null || (avHandle != null && avHandle != handle)) return
			if (avHandle == null) {
				if (currentContext && earlyGrant != handle) return
				if (earlyGrant != null && earlyGrant != handle) {
					controller.invalidatePlaybackRequests()
					currentState = null
				}
				earlyGrant = handle
			}
			currentContext = true
			released = false
		}
		Log.i(TAG, "Car declares current audio connection to us")

		val desiredAppInfo = controller.currentAppInfo
		if (desiredAppInfo != null && controller.currentAppController == null) {
			// MusicController wants to play an app, but the controller isn't ready yet
			controller.connectAppAutomatically(desiredAppInfo)
		}
		// otherwise, the controller.currentApp was set in an av_requestContext call
	}

	fun av_requestPlayerState(handle: Int?, connectionType: BMWRemoting.AVConnectionType?, playerState: BMWRemoting.AVPlayerState?) {
		if (playerState == null) return
		synchronized(contextLock) {
			if (!matches(handle)) return
			// A matching explicit PLAY is authoritative: app switches can resume without a
			// new grant and the car supplies no sequence number to distinguish a replay.
			if (playerState == BMWRemoting.AVPlayerState.AV_PLAYERSTATE_PLAY) {
				currentContext = true
				released = false
			}
			// Acknowledge late STOP/PAUSE, but don't interrupt a new session on the phone.
			if (!released) {
				currentState = playerState
				enactPlayerState(playerState)
			}
		}
		// Never hold the state lock while making a synchronous call back to the head unit.
		av_playerStateChanged(handle, connectionType, playerState)
	}

	private fun av_playerStateChanged(handle: Int?, connectionType: BMWRemoting.AVConnectionType?, playerState: BMWRemoting.AVPlayerState?) {
		// helper function to help synchronize car accesses
		synchronized(carConnection) {
			if (handle != null) {
				carConnection.av_playerStateChanged(handle, connectionType, playerState)
			}
		}
	}

	private fun enactPlayerState(playerState: BMWRemoting.AVPlayerState) {
		when (playerState) {
			BMWRemoting.AVPlayerState.AV_PLAYERSTATE_PAUSE -> controller.pause()
			BMWRemoting.AVPlayerState.AV_PLAYERSTATE_STOP -> controller.pause()
			BMWRemoting.AVPlayerState.AV_PLAYERSTATE_PLAY -> controller.play()
		}
	}

	fun av_connectionDeactivated(handle: Int?) {
		synchronized(contextLock) {
			if (!currentContext || !matches(handle)) return
			currentContext = false
			released = true
			controller.invalidatePlaybackRequests()
			currentState = null
			controller.pause()
		}
	}

	fun av_multimediaButtonEvent(event: BMWRemoting.AVButtonEvent?) {
		when (event) {
			BMWRemoting.AVButtonEvent.AV_EVENT_SKIP_UP -> controller.skipToNext()
			BMWRemoting.AVButtonEvent.AV_EVENT_SKIP_DOWN -> controller.skipToPrevious()
			BMWRemoting.AVButtonEvent.AV_EVENT_SKIP_LONG_UP -> controller.startFastForward()
			BMWRemoting.AVButtonEvent.AV_EVENT_SKIP_LONG_DOWN -> controller.startRewind()
			BMWRemoting.AVButtonEvent.AV_EVENT_SKIP_LONG_STOP -> controller.stopSeeking()
			null -> {}
		}
	}
}