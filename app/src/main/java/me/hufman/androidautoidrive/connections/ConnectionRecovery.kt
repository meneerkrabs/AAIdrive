package me.hufman.androidautoidrive.connections

internal class ConnectionRecovery {
	companion object {
		const val ACTION_START = "me.hufman.androidautoidrive.MainService.start"
		const val ACTION_STOP = "me.hufman.androidautoidrive.MainService.stop"
	}

	enum class Command { START, REFRESH, STOP, IGNORE }

	private var deferred = false
	var probing = false
		private set

	var running = false
		private set
	private var stopped = false

	// Only a null Intent (not an Intent missing its action) represents START_STICKY.
	fun command(action: String?): Command {
		if (action == ACTION_STOP) {
			stop()
			return Command.STOP
		}
		if (action != ACTION_START && (action != null || stopped)) return Command.IGNORE
		if (running) return Command.REFRESH
		stopped = false
		recoveringSession = action == null
		running = true
		return Command.START
	}

	fun stop() {
		running = false
		stopped = true
		probing = false
	}

	// Only the first disconnected callback arms the deadline.
	fun beginProbe(): Boolean {
		if (!running || probing) return false
		probing = true
		deferred = false
		debounceGranted = false
		return true
	}

	private var debounceGranted = false
	fun allowDebounce(linkReady: Boolean): Boolean {
		if (!probing || !linkReady || debounceGranted) return false
		debounceGranted = true
		return true
	}

	private var recoveringSession = false
	fun connected() {
		probing = false
		recoveringSession = true
	}

	fun extendProbe(bluetoothConnected: Boolean, usbAccessory: Boolean = false, gatewayConfigured: Boolean = false): Boolean {
		if (!probing || deferred) return false
		// A saved address alone is not evidence that the car is present on a cold start.
		if (!bluetoothConnected && !usbAccessory && !(recoveringSession && gatewayConfigured)) return false
		deferred = true
		return true
	}
}
