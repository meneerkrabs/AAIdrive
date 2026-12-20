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
	@Test fun gearIsNotInferredFromChassisMode() {
		assertEquals(listOf("N", "R", "P", "-", "1", "12", "-"), listOf(1,2,3,4,5,16,17).map { gearLabel(it) })
	}
}
