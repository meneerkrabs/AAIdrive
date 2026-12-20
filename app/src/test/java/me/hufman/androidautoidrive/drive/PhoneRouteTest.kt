package me.hufman.androidautoidrive.drive

import org.junit.Assert.*
import org.junit.Test

class PhoneRouteTest {
	@Test fun plainTextBecomesOneNavigationQuery() {
		assertEquals("google.navigation:q=A%26B+%2B+Utrecht&mode=d", PhoneRoute.maps("  A&B + Utrecht "))
		assertNull(PhoneRoute.maps("  "))
	}
	@Test fun wazeAndFlitsmeisterDestinationsAreEncoded() {
		assertEquals("https://waze.com/ul?q=R%26D%20%2B%20CS&navigate=yes", PhoneRoute.waze("R&D + CS"))
		assertEquals("https://waze.com/ul?ll=52.09%2C5.12&navigate=yes", PhoneRoute.waze("52.09, 5.12"))
		assertEquals("geo:0,0?q=R%26D%20%2B%20CS", PhoneRoute.flitsmeister("R&D + CS"))
		assertEquals("geo:52.09,5.12?q=52.09%2C5.12", PhoneRoute.flitsmeister("52.09,5.12"))
		assertNull(PhoneRoute.waze(" "))
		assertNull(PhoneRoute.flitsmeister(""))
	}
	@Test fun hereAndOsmHandoffs() {
		val point = " 52.09, -5.12 "
		assertEquals("https://share.here.com/r/mylocation/52.09,-5.12?m=d", PhoneRoute.here(point))
		assertEquals("https://osmand.net/map/?finish=52.09,-5.12&profile=car", PhoneRoute.osmand(point))
		assertEquals("https://www.openstreetmap.org/?mlat=52.09&mlon=-5.12#map=16/52.09/-5.12", PhoneRoute.openStreetMap(point))
		val query = "R&D + CS"
		assertEquals("geo:0,0?q=R%26D%20%2B%20CS", PhoneRoute.here(query))
		assertEquals(PhoneRoute.here(query), PhoneRoute.osmand(query))
		assertEquals("https://www.openstreetmap.org/search?query=R%26D%20%2B%20CS", PhoneRoute.openStreetMap(query))
	}

	@Test fun neverForwardLinksOrBrokenCoordinates() {
		for (query in listOf(" ", "0,0", "91,1", "1,-181", "1,2junk", "1,2,3", "NaN,2", "1e1,2", "1.1,bad", ",2", "1;2",
				"https://unsupported.example/", "Share HTTPS://share.here.com/l/1,2", "geo:1,2", "//invalid.org/")) {
			for (route in listOf(PhoneRoute::here, PhoneRoute::osmand, PhoneRoute::openStreetMap,
					PhoneRoute::maps, PhoneRoute::waze, PhoneRoute::flitsmeister)) assertNull(query, route(query))
		}
	}

	@Test fun gearIsNotInferredFromChassisMode() {
		assertEquals(listOf("N", "R", "P", "-", "1", "12", "-"), listOf(1,2,3,4,5,16,17).map { gearLabel(it) })
	}
}
