package me.hufman.androidautoidrive.drive

import org.junit.Assert.*
import org.junit.Test

class RouteProgressTest {
	private fun point(x: Double) = RoutePoint(52.0 + x / 111195.0, 5.0)
	private val route = RouteProgress(listOf(
		RouteStep(listOf(point(0.0), point(100.0)), 10.0, "Depart"),
		RouteStep(listOf(point(100.0), point(300.0)), 20.0, "Turn left"),
		RouteStep(listOf(point(300.0)), 0.0, "Arrive")
	))
	@Test fun projectsBetweenVerticesAndCountsDownToNextTurn() {
		val info = requireNotNull(route.at(point(25.0)))
		assertEquals("Turn left", info.instruction)
		assertEquals(75.0, info.turnMeters, 0.2)
		assertEquals(275.0, info.remainingMeters, 0.2)
		assertEquals(27.5, info.remainingSeconds, 0.1)
		assertEquals("Arrive", route.at(point(125.0))?.instruction)
		assertEquals(0.0, requireNotNull(route.at(point(300.0))).remainingMeters, 0.1)
	}
	@Test fun suppressesMisleadingGuidanceOffRouteOrWithoutGeometry() {
		assertNull(route.at(RoutePoint(52.0, 6.0)))
		assertNull(route.at(RoutePoint(Double.NaN, 5.0)))
		assertNull(RouteProgress(emptyList()).at(point(0.0)))
	}
	@Test fun doesNotGuessWhichLegOfAnOutAndBackIsActive() {
		val bothWays = RouteProgress(listOf(
			RouteStep(listOf(point(0.0), point(300.0)), 30.0, "Depart"),
			RouteStep(listOf(point(300.0), point(0.0)), 40.0, "Return")
		))
		assertNull(bothWays.at(point(50.0)))
		assertEquals("Arrive", route.at(point(100.0))?.instruction)
	}

	@Test fun noEtaForMissingGeometryOrUnknownDuration() {
		val leg = RouteStep(listOf(point(0.0), point(100.0)), 10.0, "Depart")
		assertNull(RouteProgress(listOf(leg, RouteStep(emptyList(), 30.0, "Continue"))).at(point(0.0)))
		assertNull(RouteProgress(listOf(leg.copy(seconds = Double.NaN))).at(point(0.0)))
	}

	@Test fun dateLineIsNotARouteThroughGreenwich() {
		val leg = RouteStep(listOf(RoutePoint(0.0, 179.999), RoutePoint(0.0, -179.999)), 20.0, "Depart")
		val crossing = RouteProgress(listOf(leg))
		assertNull(crossing.at(RoutePoint(0.0, 0.0)))
		val info = requireNotNull(crossing.at(RoutePoint(0.0, -180.0)))
		assertEquals(111.2, info.remainingMeters, 0.1)
		assertEquals(10.0, info.remainingSeconds, 0.1)
	}

	@Test fun scalesDistanceByReportedStepLengthWithoutChangingTimeFraction() {
		val progress = RouteProgress(listOf(
			RouteStep(listOf(point(0.0), point(100.0)), 20.0, "Depart", 120.0),
			RouteStep(listOf(point(100.0), point(300.0)), 30.0, "Turn left", 250.0)
		))
		val info = requireNotNull(progress.at(point(25.0)))
		assertEquals(90.0, info.turnMeters, 0.1)
		assertEquals(340.0, info.remainingMeters, 0.1)
		assertEquals(45.0, info.remainingSeconds, 0.1)
	}

	@Test fun laterRequestOrStopInvalidatesCallbacks() {
		val requests = RouteRequests()
		val first = requests.begin()
		val second = requests.begin()
		assertFalse(requests.current(first))
		assertTrue(requests.current(second))
		requests.cancel()
		assertFalse(requests.current(second))
	}
}
