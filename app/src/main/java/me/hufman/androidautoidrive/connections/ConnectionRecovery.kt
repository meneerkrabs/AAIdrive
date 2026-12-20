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

	fun connected() {
		probing = false
	}

	fun extendProbe(bluetoothConnected: Boolean): Boolean {
		if (!probing || !bluetoothConnected || deferred) return false
		deferred = true
		return true
	}
}
