package me.hufman.androidautoidrive.drive

import org.junit.Assert.*
import org.junit.Test

class NavigationInputTest {
	@Test fun extractsSharedTextWithoutTrailingLines() {
		val url = "https://maps.app.goo.gl/example?g_st=ac"
		for (uri in listOf(url, "google.navigation:q=52.1,5.1", "geo:0,0?q=Utrecht+CS")) {
			assertEquals(uri, NavigationInput.extract("Utrecht\n$uri\r\nLater"))
			assertEquals(uri, NavigationInput.extract("$uri\tother"))
		}
		assertNull(NavigationInput.extract("not a link"))
		assertNull(NavigationInput.extract("mygeo:0,0"))
	}
	@Test fun customRouteRequiresAcknowledgementForTheRequestedDestination() {
		assertFalse(NavigationInput.confirmed(true, true, false))
		assertTrue(NavigationInput.confirmed(true, false, true))
		assertFalse(NavigationInput.confirmed(false, false, true))
		assertTrue(NavigationInput.confirmed(false, true, false))
	}
}
