package me.hufman.androidautoidrive.cds

import com.google.gson.JsonObject
import me.hufman.androidautoidrive.cds.CDSMetrics.WindowState
import me.hufman.androidautoidrive.cds.CDSMetrics.WindowState.State.*
import org.junit.Assert.assertEquals
import org.junit.Test

class CDSMetricsTest {
	private fun assertCompass(heading: Float?, label: String, arrow: String) {
		assertEquals("Heading $heading", label to arrow,
			CDSMetrics.compassDirection(heading) to CDSMetrics.compassArrow(heading))
	}

	@Test
	fun northwestAt300() = assertCompass(300f, "NW", "↖")

	@Test
	fun northAt340() = assertCompass(340f, "N", "↑")

	@Test
	fun compassTiesStayInPrecedingSector() {
		val labels = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW", "N")
		val arrows = "↑↗→↘↓↙←↖↑"
		for (i in 0..7) {
			val boundary = 45f * i + 22.5f
			assertCompass(45f * i, labels[i], arrows[i].toString())
			assertCompass(boundary, labels[i], arrows[i].toString())
			assertCompass(Math.nextUp(boundary), labels[i + 1], arrows[i + 1].toString())
		}
		assertCompass(360f, "N", "↑")
	}

	@Test
	fun invalidHeadings() {
		for (heading in listOf(null, Float.NaN, -1f, 361f)) {
			assertCompass(heading, "-", "")
		}
	}

	@Test
	fun fullyOpenWithoutPosition() {
		val window = JsonObject().apply { addProperty("status", 2) }
		assertEquals(WindowState(OPENED, 100), CDSMetrics.parseWindowState(window))
	}

	@Test
	fun partialWindowAndSunroof() {
		for (key in listOf("position", "openPosition")) {
			val window = JsonObject().apply {
				addProperty("status", 1)
				addProperty(key, 17)
			}
			assertEquals(WindowState(OPENED, 34), CDSMetrics.parseWindowState(window))
		}
	}

	@Test
	fun tiltedSunroof() {
		val roof = JsonObject().apply {
			addProperty("status", 0)
			addProperty("tiltPosition", 5)
		}
		assertEquals(WindowState(TILTED, 0), CDSMetrics.parseWindowState(roof))
	}

	@Test
	fun missingWindowOrPosition() {
		assertEquals(WindowState(CLOSED, 0), CDSMetrics.parseWindowState(null))
		val window = JsonObject().apply { addProperty("status", 1) }
		assertEquals(WindowState(CLOSED, 0), CDSMetrics.parseWindowState(window))
	}
}
