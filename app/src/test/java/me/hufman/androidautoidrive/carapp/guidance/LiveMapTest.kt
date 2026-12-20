package me.hufman.androidautoidrive.carapp.guidance

import org.junit.Assert.*
import org.junit.Test

class LiveMapTest {
	@Test fun portraitKeepsBothTheTurnBannerAndArrivalBar() {
		assertEquals(MapRect(280, 0, 240, 480), mapRect(900, 1800, 800, 480))
	}

	@Test fun wideMapKeepsBothEdgesAndCentersOnNarrowDisplay() {
		assertEquals(MapRect(0, 40, 800, 400), mapRect(1800, 900, 800, 480))
		assertEquals(MapRect(0, 0, 800, 480), mapRect(800, 480, 800, 480))
	}
}
