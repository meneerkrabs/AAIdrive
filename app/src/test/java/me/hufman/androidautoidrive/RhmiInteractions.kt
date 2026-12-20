package me.hufman.androidautoidrive

import de.bmw.idrive.BMWRemotingClient

/** Send head-unit interactions through the real callback path, including focus loss. */
internal class RhmiInteractions(private val client: BMWRemotingClient, private val handle: Int) {
	fun focus(stateId: Int, focused: Boolean = true) {
		client.rhmi_onHmiEvent(handle, "test", stateId, 1, mapOf(4.toByte() to focused))
	}

	fun navigate(from: Int, to: Int) {
		focus(from, false)
		focus(to)
	}

	fun leave(stateId: Int) {
		focus(stateId, false)
		client.rhmi_onHmiEvent(handle, "test", stateId, 11, mapOf(4.toByte() to false))
	}

	fun select(actionId: Int, row: Int, bookmark: Boolean = false) {
		val args = mutableMapOf<Byte, Any>(1.toByte() to row)
		if (bookmark) args[43.toByte()] = 2
		client.rhmi_onActionEvent(handle, "test", actionId, args)
	}
}
