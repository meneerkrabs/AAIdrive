package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class RoadDisplayTest {
	private val origin = RoutePoint(0.0, 0.0)
	private val moving = RoadFix(origin, 3.0, 1000, 350.0, 12.0)

	@Test fun zoomChangeRequestsFreshTilesButRetainsAStillCoveringMap() {
		val old = RoadProjection(origin, 15.0)
		assertTrue(old.refresh(origin, 16.0))
		assertTrue(old.canDraw(origin))
		assertFalse(old.canDraw(RoutePoint(0.0, 0.02)))
	}

	@Test fun crossesNorthBothWaysAndKeepsMarkerRelativeToFilteredMap() {
		val heading = RoadHeading()
		assertEquals(350.0, heading.update(moving, true).up, 0.001)
		val east = moving.copy(bearing = 10.0, elapsedMs = 2000)
		val turn = heading.update(east, true)
		assertEquals(0.0, turn.up, 0.001)
		assertEquals(10.0, requireNotNull(turn.marker), 0.001)
		assertEquals(turn, heading.update(east, true)) // snapshot callback, not another fix
		val west = heading.update(moving.copy(elapsedMs = 3000), true)
		assertEquals(355.0, west.up, 0.001)
		assertEquals(-5.0, requireNotNull(west.marker), 0.001)
	}

	@Test fun stoppedAndInvalidFixesDoNotSpinMapOrMarker() {
		val heading = RoadHeading()
		val stopped = moving.copy(speed = 0.4, bearing = 120.0)
		assertNull(heading.update(stopped, true).marker)
		val steady = heading.update(moving, true)
		assertEquals(steady, heading.update(stopped.copy(elapsedMs = 2000), true))
		assertEquals(steady, heading.update(moving.copy(bearing = Double.NaN, elapsedMs = 3000), true))
		val north = heading.update(moving.copy(bearing = null, elapsedMs = 4000), false)
		assertEquals(0.0, north.up, 0.001)
		assertEquals(-10.0, requireNotNull(north.marker), 0.001)
	}

	@Test fun coveredPositionsLeaveRoomForEveryRotatedCorner() {
		val projection = RoadProjection(origin, 10.0)
		val radius = hypot(300.0, 243.0)
		for (i in -300..300) {
			val point = RoutePoint(i / 1456.0, i / 1456.0)
			if (!projection.covers(point, 10.0)) continue
			assertTrue(kotlin.math.abs(projection.x(point)) + radius + 1 <= BASE_WIDTH / 2)
			assertTrue(kotlin.math.abs(projection.y(point)) + radius + 1 <= BASE_HEIGHT / 2)
		}
	}

	@Test fun menuScrollsAroundSelectionAndStopsAtEdges() {
		assertTrue(menuWindow(0, 0).isEmpty())
		assertEquals(0..2, menuWindow(3, 2))
		assertEquals(0..4, menuWindow(10, 0))
		assertEquals(2..6, menuWindow(10, 4))
		assertEquals(5..9, menuWindow(10, 9))
	}

	@Test fun exploreAndRerouteSuppressEvenPreviouslyAvailableLanes() {
		val leg = RoadLeg(listOf(origin), 40.0, 4.0, "turn", "right", "Dam", lanes = listOf(false, true))
		val view = RoadView(RoadTrip(listOf(leg)), moving,
			RoadProgress(0, 40.0, 40.0, 4.0, false, false, false, origin),
			"Rechtsaf", "40 m", "12:10", "40 m", false, 15.0)
		assertEquals(listOf(false, true), view.upcoming()?.lanes)
		assertNull(view.copy(explore = true).upcoming())
		assertNull(view.copy(progress = view.progress.copy(reroute = true)).upcoming())
		assertNull(view.copy(progress = view.progress.copy(arrived = true)).upcoming())
	}
}