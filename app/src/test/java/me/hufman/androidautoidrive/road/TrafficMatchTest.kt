package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class TrafficMatchTest {
	private fun p(lon: Double, lat: Double = 52.1) = RoutePoint(lat, lon)
	private fun leg(meters: Double, vararg points: RoutePoint) =
		RoadLeg(points.toList(), meters, 60.0, "turn", "", "")
	private fun line(vararg points: RoutePoint) = TrafficLine("jam", points.toList(), 600, 10L, 20L)
	private val trip = RoadTrip(listOf(leg(1366.0, p(5.0), p(5.02))))
	private val jam = line(p(5.005), p(5.015))

	@Test fun sparseInteriorOverlapCountsOnce() {
		val hit = TrafficMatch.delays(trip, listOf(jam, jam)).single()
		assertEquals("jam", hit.id)
		assertEquals(10L, hit.start)
		assertEquals(20L, hit.end)
		assertEquals(341.5, hit.fromMeters, 6.0)
		assertEquals(1024.5, hit.toMeters, 6.0)
		assertEquals(600.0, hit.seconds, 1.0)
	}

	@Test fun rejectsReverseParallelCrossingBriefAndDistantReports() {
		for (report in listOf(line(p(5.015), p(5.005)), line(p(5.0, 52.10045), p(5.02, 52.10045)),
			line(p(5.01, 52.099), p(5.01, 52.101)), line(p(5.01), p(5.011)),
			line(p(5.02), p(5.03)), line(p(6.0), p(6.02)))) {
			assertTrue(report.toString(), TrafficMatch.delays(trip, listOf(report)).isEmpty())
		}
	}

	@Test fun clipsBothEndsUsingFullReportLengthNotVertexCount() {
		val report = line(p(4.99), p(5.002), p(5.003), p(5.004), p(5.03))
		val hit = TrafficMatch.delays(trip, listOf(report)).single()
		assertEquals(0.0, hit.fromMeters, 6.0)
		assertEquals(1366.0, hit.toMeters, 6.0)
		assertEquals(300.0, hit.seconds, 5.0)
	}

	@Test fun followsBendAcrossStepsWithDifferentNominalScales() {
		val corner = p(5.01)
		val route = RoadTrip(listOf(leg(400.0, p(5.0), corner), leg(1200.0, corner, p(5.01, 52.11))))
		val report = line(p(5.005), corner, corner, p(5.01, 52.105))
		val hit = TrafficMatch.delays(route, listOf(report)).single()
		assertEquals(200.0, hit.fromMeters, 6.0)
		assertEquals(1000.0, hit.toMeters, 6.0)
		assertEquals(600.0, hit.seconds, 1.0)
	}

	@Test fun doesNotChargeForLoopBetweenMatchedHalves() {
		val middle = p(5.01)
		val route = RoadTrip(listOf(leg(500.0, p(5.0), middle),
			leg(800.0, middle, p(5.01, 52.104), middle), leg(500.0, middle, p(5.02))))
		val hits = TrafficMatch.delays(route, listOf(jam)).sortedBy { it.fromMeters }
		assertEquals(2, hits.size)
		assertEquals(500.0, hits.first().toMeters, 6.0)
		assertEquals(1300.0, hits.last().fromMeters, 6.0)
		for (hit in hits) assertEquals(300.0, hit.seconds, 6.0)
		val plan = TrafficPlan(route, 10L, hits.map { it.copy(end = Long.MAX_VALUE) })
		assertEquals(600.0, plan.extraSeconds(1800.0, 10L), 6.0)
		assertEquals(300.0, plan.extraSeconds(900.0, 10L), 6.0)
	}
}