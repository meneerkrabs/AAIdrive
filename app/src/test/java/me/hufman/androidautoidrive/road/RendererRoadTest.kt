package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class RendererRoadTest {
	private val origin = RoutePoint(0.0, 0.0)
	private val base = RoadProjection(origin, 10.0)

	@Test fun northUpAtNativeTileScale() {
		assertEquals(0.0, base.x(origin), 0.001)
		assertEquals(512.0, base.x(RoutePoint(0.0, 360.0 / 1024)), 0.001)
		assertEquals(-512.0, base.y(RoutePoint(0.35156029399, 0.0)), 0.001)
		assertTrue(base.y(RoutePoint(90.0, 0.0)).isFinite())
	}

	@Test fun wrapsAcrossDateLine() {
		val edge = RoadProjection(RoutePoint(0.0, 179.99), 10.0)
		assertEquals(29.127, edge.x(RoutePoint(0.0, -179.99)), 0.001)
	}

	@Test fun refreshBeforeRunningOutOfOverscan() {
		val near = RoutePoint(0.0, 0.04)
		val moving = RoutePoint(0.0, 0.16)
		assertFalse(base.refresh(near, 10.0))
		assertTrue(base.refresh(near, 11.0))
		assertTrue(base.refresh(moving, 10.0))
		assertTrue(base.covers(moving, 10.0))
		assertFalse(base.covers(near, 11.0))
		assertFalse(base.covers(RoutePoint(0.3, 0.0), 10.0))
	}

	@Test fun maneuverShapesAndMirroring() {
		assertEquals(-90, turnAngle("left"))
		assertEquals(45, turnAngle("slight right"))
		assertEquals(-135, turnAngle("sharp left"))
		assertEquals(180, kotlin.math.abs(turnAngle("uturn")))
		assertEquals(0, turnAngle("straight"))
	}

	@Test fun wrapRespectsRowsAndLeavesFinalOverflowForEllipsis() {
		assertEquals(listOf("Sla", "rechtsaf", "naar de Dorpsstraat"),
			roadLines("Sla rechtsaf naar de Dorpsstraat", 3) { minOf(it.length, 8) })
		assertEquals(listOf("Main", "road"), roadLines("Main road", 3) { minOf(it.length, 5) })
	}

	@Test fun alertSupersedesTurnAndStreet() {
		val leg = RoadLeg(listOf(origin), 0.0, 0.0, "turn", "right", "Dam")
		val view = RoadView(RoadTrip(listOf(leg)), RoadFix(origin, 1.0, 0),
			RoadProgress(0, 20.0, 20.0, 4.0, false, false, false, origin),
			"Rechtsaf", "20 m", "12:10", "20 m", false, 15.0)
		assertEquals(leg, view.upcoming())
		assertNull(view.copy(alert = "Geen GPS").upcoming())
		assertNull(view.copy(progress = view.progress.copy(offRoute = true)).upcoming())
	}
}