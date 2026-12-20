package me.hufman.androidautoidrive.phoneui

import java.io.IOException
import java.io.OutputStream

internal fun saveDiagnostics(preview: String, open: () -> OutputStream?): Boolean {
	return try {
		val stream = open() ?: return false
		stream.use { it.write(preview.toByteArray(Charsets.UTF_8)) }
		true
	} catch (_: IOException) {
		false
	} catch (_: SecurityException) {
		false
	}
}

// Keep this allowlist typed: never serialize raw preferences, car data or logs.
internal fun supportDiagnostics(
	versionName: String, versionCode: Int, androidApi: Int,
	securityInstalled: Boolean, securityConnecting: Boolean, securityConnected: Boolean,
	idriveConnected: Boolean, notifications: Boolean, calendar: Boolean, maps: Boolean
): String = buildString {
	// Git-derived versions may include arbitrary tag text or a commit hash.
	val release = Regex("""^v?(\d{1,3}\.\d{1,3}(?:\.\d{1,3})?)(?:-|$)""")
		.find(versionName)?.groupValues?.get(1) ?: "unknown"
	appendLine("AAIdrive $release ($versionCode)")
	appendLine("Android API: $androidApi")
	appendLine("Security service installed: $securityInstalled")
	appendLine("Security service connecting: $securityConnecting")
	appendLine("Security service connected: $securityConnected")
	appendLine("iDrive connected: $idriveConnected")
	appendLine("Notifications enabled: $notifications")
	appendLine("Calendar enabled: $calendar")
	append("Maps enabled: $maps")
}
