package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class RoadTrafficTest {
	private val now = 1735689600000L
	private fun p(lon: Double) = RoutePoint(52.1, lon)
	private fun leg(a: Double, b: Double) = RoadLeg(listOf(p(a), p(b)), 1000.0, 60.0, "turn", "", "")
	private val trip = RoadTrip(listOf(leg(5.0, 5.05), leg(5.05, 5.15), leg(5.15, 5.5)))
	private val progress = RoadProgress(1, 500.0, 1500.0, 90.0, false, false, false, p(5.1))
	private val line = "<loc:posList>52.1 5.12  52.1 5.13 </loc:posList>"
	private fun point(lon: Double) = "<loc:pointCoordinates><loc:latitude>52.1</loc:latitude><loc:longitude>$lon</loc:longitude></loc:pointCoordinates>"
	private fun record(location: String = line, type: String = "AbnormalTraffic", probability: String = "certain") = """
		<sit:situationRecord id="one" xsi:type="sit:$type">
		<sit:probabilityOfOccurrence>$probability</sit:probabilityOfOccurrence>
		<sit:validity><com:validityStatus>definedByValidityTimeSpec</com:validityStatus>
		<com:validityTimeSpecification><com:overallStartTime>2024-12-31T23:59:00.123456Z</com:overallStartTime>
		<com:overallEndTime>2025-01-01T01:01:00+01:00</com:overallEndTime></com:validityTimeSpecification></sit:validity>
		<sit:impact><sit:delays><sit:delayTimeValue>300.0</sit:delayTimeValue></sit:delays></sit:impact>
		<sit:locationReference>$location</sit:locationReference>
		${if (type == "AbnormalTraffic") "<sit:abnormalTrafficType>stationaryTraffic</sit:abnormalTrafficType>" else ""}
		</sit:situationRecord>"""

	private fun feed(records: String, publication: String = "2025-01-01T00:00:00Z") =
		"""<publication xmlns:sit="s" xmlns:loc="l" xmlns:com="c" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
		<com:publicationTime>$publication</com:publicationTime><sit:situation>$records</sit:situation></publication>"""

	private fun gzip(text: String) = ByteArrayOutputStream().apply {
		GZIPOutputStream(this).use { it.write(text.toByteArray()) }
	}.toByteArray().inputStream()

	private fun summary(records: String, dutch: Boolean = true, at: Long = now) =
		RoadTraffic.parse(gzip(feed(records))).summary(trip, progress, dutch, at)

	@Test fun longTrafficLinesAreMatchedBetweenVerticesButSeparatePointsAreNotJoined() {
		assertEquals("In de buurt: file · 5 min gemeld",
			summary(record("<loc:posList>52.1 5.06 52.1 5.41</loc:posList>")))
		assertEquals("", summary(record(point(5.06) + point(5.41))))
	}

	@Test fun oneNearbyReportNotSummedOrAddedToEta() {
		assertEquals("In de buurt: file · 5 min gemeld", summary(record() + record()))
		assertEquals("Nearby: accident · 5 min reported", summary(record(point(5.16), "Accident"), false))
		assertEquals("In de buurt: incident", summary(record(type = "RoadOrCarriagewayOrLaneManagement").replace("300.0", "0.0")))
		assertEquals("In de buurt: file", summary(record().replace("300.0", "NaN")))
	}

	@Test fun riskIsNotAnActualJamOrDelay() {
		val risk = record(probability = "probable")
		assertEquals("In de buurt: kans op file", summary(risk))
		assertEquals("Nearby: congestion risk", summary(risk, false))
		assertTrue(summary(risk + record(point(5.16), "Accident")).contains("ongeval"))
		assertEquals("", summary(record().replace("stationaryTraffic", "trafficFlowNormal")))
	}

	@Test fun onlyUpcomingGeometry() {
		for (lon in listOf(5.01, 5.08, 5.0999, 5.48, 9.0)) assertEquals("", summary(record(point(lon))))
		assertEquals("", summary(record().replace("52.1 ", "52.2 ")))
		assertEquals("", summary(record().replace("52.1 5.13", "52.1")))
		val snapshot = RoadTraffic.parse(gzip(feed(record())))
		assertEquals("", snapshot.summary(trip, progress.copy(offRoute = true), true, now))
		assertEquals("", snapshot.summary(trip, progress.copy(arrived = true), true, now))
	}

	@Test fun validityAndPublicationCheckedAgainOnCacheHit() {
		assertEquals("", summary(record(), at = now + 60000))
		for (value in listOf("2024-12-31T23:00:00Z", "2025-01-02T00:00:00Z", "bad")) {
			assertEquals("", RoadTraffic.parse(gzip(feed(record(), value))).summary(trip, progress, true, now))
		}
		for ((from, to) in listOf("definedByValidityTimeSpec" to "suspended", "23:59:00" to "25:59:00",
				"2024-12-31" to "2025-01-01", "01:01:00" to "invalid", "certain" to "unknown",
				"</com:validityTimeSpecification>" to "<com:validPeriod><com:startOfPeriod>2025-01-01T00:00:30Z</com:startOfPeriod></com:validPeriod></com:validityTimeSpecification>")) {
			assertEquals(from, "", summary(record().replace(from, to)))
		}
	}

	@Test fun malformedPublicationTimeCannotBeReplacedByALaterTimestamp() {
		val duplicate = feed(record()).replace("<com:publicationTime>",
			"<com:publicationTime>bad</com:publicationTime><com:publicationTime>")
		assertThrows(IllegalArgumentException::class.java) { RoadTraffic.parse(gzip(duplicate)) }
	}

	@Test fun aCachedReportDisappearsAsTheCarPassesIt() {
		val snapshot = RoadTraffic.parse(gzip(feed(record(point(5.12)))))
		assertTrue(snapshot.summary(trip, progress, true, now).contains("file"))
		val later = progress.copy(nextMeters = 200.0, snapped = p(5.13))
		assertEquals("", snapshot.summary(trip, later, true, now))
		assertEquals("", snapshot.summary(trip, progress, true, now + 60000))
	}

	@Test fun rejectDtdTruncationAndBothByteLimits() {
		val xml = feed(record())
		assertThrows(Exception::class.java) { RoadTraffic.parse(gzip("<!DOCTYPE publication>" + xml)) }
		assertThrows(Exception::class.java) { RoadTraffic.parse(gzip(xml.dropLast(10))) }
		assertThrows(Exception::class.java) { RoadTraffic.parse(gzip(xml), compressedLimit = 64) }
		assertThrows(Exception::class.java) { RoadTraffic.parse(gzip(xml), expandedLimit = 256) }
	}

	@Test fun excludesNeighbouringCountriesBeforeNetworking() {
		assertTrue(RoadTraffic.inNetherlands(p(5.1)))
		assertFalse(RoadTraffic.inNetherlands(RoutePoint(51.22, 4.4)))
		assertFalse(RoadTraffic.inNetherlands(RoutePoint(51.43, 6.77)))
		assertFalse(RoadTraffic.inNetherlands(RoutePoint(52.52, 13.4)))
	}
}