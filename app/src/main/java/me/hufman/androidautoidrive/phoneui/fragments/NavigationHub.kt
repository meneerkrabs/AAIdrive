package me.hufman.androidautoidrive.phoneui.fragments

import me.hufman.androidautoidrive.maps.MapResult
import me.hufman.androidautoidrive.projection.MapOutput

internal object NavigationHub {
	fun destination(text: String, selection: MapResult?): String {
		val point = selection?.takeIf { it.toString() == text }?.location ?: return text
		return "${point.latitude},${point.longitude}"
	}

	fun showWaiting(output: MapOutput, connected: Boolean, hasPanel: Boolean) =
		output == MapOutput.OFFLINE && !connected && !hasPanel
}