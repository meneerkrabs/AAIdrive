package me.hufman.androidautoidrive.phoneui

import org.junit.Assert.assertEquals
import org.junit.Test

class SupportDiagnosticsTest {
	private fun report(version: String, connected: Boolean = true) = supportDiagnostics(
		versionName = version, versionCode = 123, androidApi = 35,
		securityInstalled = true, securityConnecting = !connected, securityConnected = connected,
		idriveConnected = connected, notifications = true, calendar = false, maps = true
	)

	@Test fun saveWritesExactlyTheReviewedReport() {
		val preview = report("v1.5.2-private")
		val destination = java.io.ByteArrayOutputStream()
		assertEquals(true, saveDiagnostics(preview) { destination })
		assertEquals(preview, destination.toString("UTF-8"))
		assertEquals(false, saveDiagnostics(preview) { null })
		assertEquals(false, saveDiagnostics(preview) { throw java.io.IOException() })
		assertEquals(false, saveDiagnostics(preview) { throw SecurityException() })
	}

	@Test fun onlyApprovedFieldsAreShared() {
		assertEquals("""AAIdrive 1.5.2 (123)
			|Android API: 35
			|Security service installed: true
			|Security service connecting: false
			|Security service connected: true
			|iDrive connected: true
			|Notifications enabled: true
			|Calendar enabled: false
			|Maps enabled: true""".trimMargin(), report("v1.5.2-15-gabcdef-dirty"))
	}

	@Test fun disconnectedReportDoesNotIncludeFreeText() {
		val expected = """AAIdrive unknown (123)
			|Android API: 35
			|Security service installed: true
			|Security service connecting: true
			|Security service connected: false
			|iDrive connected: false
			|Notifications enabled: true
			|Calendar enabled: false
			|Maps enabled: true""".trimMargin()
		assertEquals(expected, report("private-build\nDevice: personal phone", false))
		assertEquals(expected, report("", false))
	}
}
