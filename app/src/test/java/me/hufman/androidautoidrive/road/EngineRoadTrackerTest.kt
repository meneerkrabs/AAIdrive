package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class EngineRoadTrackerTest {
	private fun p(x: Int, y: Int = 0) = RoutePoint(y / 111195.0, x / 111195.0)
	private fun leg(vararg points: RoutePoint, meters: Double = 200.0, seconds: Double = 20.0) =
		RoadLeg(points.toList(), meters, seconds, "turn", "left", "")
	private fun tracker(vararg legs: RoadLeg) = RoadTracker(RoadTrip(legs.toList()))
	private fun straight() = tracker(leg(p(0), p(200)))
	private fun RoadTracker.at(ms: Long, x: Int, y: Int = 0, accuracy: Double = 5.0) =
		requireNotNull(update(RoadFix(p(x, y), accuracy, ms)))

	@Test fun scalesGeometryByEachLegsOwnDistanceAndTime() {
		val t = tracker(leg(p(0), p(50), p(50), p(50, 50)),
			leg(p(50, 50), p(150, 50), meters = 120.0, seconds = 60.0))
		val a = t.at(0, 53, 25)
		assertEquals(0, a.leg)
		assertEquals(50.0, a.nextMeters, 0.01)
		assertEquals(170.0, a.remainingMeters, 0.01)
		assertEquals(65.0, a.seconds, 0.01)
		assertEquals(p(50).lon, a.snapped.lon, 1e-8)
		val b = t.at(6000, 100, 50)
		assertEquals(1, b.leg)
		assertEquals(60.0, b.remainingMeters, 0.01)
		assertEquals(30.0, b.seconds, 0.01)
	}

	@Test fun rejectsInvalidOrOldFixesWithoutAdvancingClock() {
		val t = straight()
		val f = RoadFix(p(10), 50.0, 100)
		assertNotNull(t.update(f))
		assertNull(t.update(f))
		assertNull(t.update(f.copy(elapsedMs = 99)))
		for (a in listOf(-1.0, Double.NaN, 50.1)) assertNull(t.update(f.copy(accuracy = a, elapsedMs = 200)))
		assertNull(t.update(f.copy(point = RoutePoint(91.0, 0.0), elapsedMs = 200)))
		assertNotNull(t.update(f.copy(elapsedMs = 150)))
		assertNull(tracker(leg(p(0), p(0))).update(f))
	}

	@Test fun freezesOffRouteDebouncesRetriesAndResetsOnReturn() {
		val t = straight()
		val start = t.at(0, 50)
		val away = t.at(1000, 200, 80)
		assertEquals(start.copy(offRoute = true), away)
		assertFalse(t.at(5999, 200, 80).reroute)
		assertTrue(t.at(6000, 200, 80).reroute)
		assertFalse(t.at(30000, 200, 80).reroute)
		assertTrue(t.at(31000, 200, 80).reroute)
		assertFalse(t.at(32000, 120).offRoute)
		assertFalse(t.at(60000, 150, 80).reroute)
	}

	@Test fun poorAccuracyWidensCorridorButDoesNotRequestRerouting() {
		val t = straight()
		assertFalse(t.at(0, 0, 55, 50.0).offRoute)
		assertTrue(t.at(1000, 0, 55).offRoute)
		assertFalse(t.at(7000, 0, 100, 48.0).reroute)
	}

	@Test fun staysOnOutboundRoadEvenWhenCloserToReturnAndArrivesOnlyAfterLoop() {
		val t = tracker(leg(p(0), p(200)), leg(p(200), p(200, 10), p(0, 10)))
		assertEquals(0, t.at(0, 0, 9).leg)
		assertEquals(0, t.at(2000, 30, 10).leg)
		assertFalse(t.at(12000, 200).arrived)
		assertEquals(1, t.at(16000, 150, 10).leg)
		assertFalse(t.at(24000, 2, 100).arrived)
		assertTrue(t.at(25000, 2, 10).arrived)
	}

	@Test fun slowTurnaroundDoesNotSnapBackToCompletedRoad() {
		val t = tracker(leg(p(0), p(200)), leg(p(200), p(0)))
		assertEquals(0, t.at(0, 0).leg)
		assertEquals(1, t.at(15000, 200).leg)
		assertEquals(1, t.at(16000, 195).leg)
		assertTrue(t.at(30000, 5).arrived)
	}

	@Test fun confirmsReturnWhenTurnaroundFixWasMissed() {
		val t = tracker(leg(p(0), p(200)), leg(p(200), p(0)))
		assertEquals(0, t.at(0, 0).leg)
		assertEquals(0, t.at(15000, 180).leg)
		assertEquals(0, t.at(16000, 170).leg)
		assertEquals(1, t.at(17000, 160).leg)
		assertTrue(t.at(30000, 10).arrived)
	}

	@Test fun jitterNearTurnaroundStaysOutbound() {
		val t = tracker(leg(p(0), p(200)), leg(p(200), p(0)))
		t.at(0, 0)
		assertEquals(0, t.at(15000, 195).leg)
		assertEquals(0, t.at(16000, 193).leg)
		assertEquals(0, t.at(17000, 191).leg)
		assertEquals(0, t.at(18000, 196).leg)
	}

	@Test fun reversingCannotSkipFiveKilometersToOverlappingReturn() {
		val t = tracker(leg(p(0), p(200)),
			leg(p(200), p(200, 2500), p(200), p(0), meters = 5200.0))
		t.at(0, 0)
		t.at(15000, 180)
		assertEquals(0, t.at(16000, 170).leg)
		assertEquals(0, t.at(17000, 160).leg)
		assertFalse(t.at(30000, 10).arrived)
	}

	@Test fun rejectsShortcutAtCrossing() {
		val t = tracker(leg(p(-100), p(100)), leg(p(100), p(100, 300), p(0, 300), p(0, -100)))
		t.at(0, -20)
		assertEquals(0, t.at(1000, 0, 4).leg)
	}

	@Test fun projectsAcrossDateLineAtHighLatitude() {
		val t = tracker(leg(RoutePoint(85.0, 179.99), RoutePoint(85.0, -179.99)))
		val a = requireNotNull(t.update(RoadFix(RoutePoint(85.0, -179.995), 4.0, 0)))
		assertFalse(a.offRoute)
		assertEquals(50.0, a.nextMeters, 0.01)
		assertEquals(-179.995, a.snapped.lon, 1e-7)
	}
}