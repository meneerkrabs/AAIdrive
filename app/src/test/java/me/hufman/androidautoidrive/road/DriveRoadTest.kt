package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class DriveRoadTest {
	@Test fun voiceKeepsAnAddressButNeverStartsNavigationByItself() {
		assertEquals("Domplein 9 Utrecht", RoadPolicy.destination(" Navigeer naar Domplein 9 Utrecht "))
		assertEquals("Station Zuid", RoadPolicy.destination("Route naar Station Zuid"))
		assertEquals("Baker Street", RoadPolicy.destination("Navigate to Baker Street"))
		assertEquals("Naarstraat", RoadPolicy.destination("Naarstraat"))
		assertEquals("", RoadPolicy.destination(" "))
	}

	@Test fun coordinatesUseLatitudeFirstAndRejectInvalidTargets() {
		assertEquals(RoutePoint(52.09, 5.12), RoadPolicy.point("52.09, 5.12"))
		assertNull(RoadPolicy.point("95, 4"))
		assertNull(RoadPolicy.point("52, 181"))
		assertNull(RoadPolicy.point("NaN, 4"))
		assertNull(RoadPolicy.point("Dam 3, Amsterdam"))
		assertFalse(RoadPolicy.maySearch("95, 4"))
		assertFalse(RoadPolicy.maySearch("https://example.com"))
		assertTrue(RoadPolicy.maySearch("Dam 3, Amsterdam"))
	}

	@Test fun cameraFollowsTheManeuverUnlessDriverZooms() {
		assertTrue(RoadPolicy.zoom(65.0, 8.0, 0) > RoadPolicy.zoom(800.0, 8.0, 0))
		assertTrue(RoadPolicy.zoom(800.0, 8.0, 1) > RoadPolicy.zoom(800.0, 8.0, 0))
		assertTrue(RoadPolicy.zoom(800.0, 31.0, 0) < RoadPolicy.zoom(800.0, 8.0, 0))
		assertTrue(RoadPolicy.zoom(15.0, 1.0, 4) <= 18.0)
	}

	@Test fun neverReuseAStaleOrImpreciseFix() {
		val fix = RoadFix(RoutePoint(52.0, 5.0), 12.0, 13000)
		assertTrue(RoadPolicy.fresh(fix, 19000))
		assertFalse(RoadPolicy.fresh(fix, 40000))
		assertFalse(RoadPolicy.fresh(fix, 12999))
		assertFalse(RoadPolicy.fresh(fix.copy(accuracy = 120.0), 14000))
	}
}
