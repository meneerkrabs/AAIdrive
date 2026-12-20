package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class RouteChoiceTest {
	private val start = RoutePoint(52.0, 5.0)
	private val end = RoutePoint(52.001, 5.002)
	private val left = """[{"valid":true},{"valid":false}]"""
	private val right = """[{"valid":false},{"valid":true}]"""
	private fun route(x: String = "5.001", junctions: String = "[]") = """{"legs":[{"steps":[
		{"distance":69,"duration":8,"maneuver":{"type":"depart","location":[5,52]},"geometry":{"coordinates":[[5,52],[$x,52]]}},
		{"distance":111,"duration":12,"intersections":$junctions,"maneuver":{"type":"turn","modifier":"left","location":[$x,52]},"geometry":{"coordinates":[[$x,52],[$x,52.001]]}},
		{"distance":69,"duration":7,"maneuver":{"type":"turn","modifier":"right","location":[$x,52.001]},"intersections":[{"location":[$x,52.001],"lanes":$right}],"geometry":{"coordinates":[[$x,52.001],[5.002,52.001]]}},
		{"distance":0,"duration":0,"maneuver":{"type":"arrive","location":[5.002,52.001]}}
	]}]}"""

	private fun response(vararg routes: String) = """{"code":"Ok","routes":[${routes.joinToString()}]}"""

	@Test fun alternativesOnlyChangeTheQuery() {
		val base = "https://example.org/routed-car/"
		assertEquals("${RoadRouter.requestUrl(start, end, base)}&alternatives=true",
				RoadRouter.alternativesUrl(start, end, base).toString())
		assertThrows(IllegalArgumentException::class.java) { RoadRouter.alternativesUrl(start, end, "http://example.org") }
	}

	@Test fun distinctGeometryInProviderOrderAndSingleParserStaysStrict() {
		val json = response(route(), route().replace("\"duration\":8", "\"duration\":9"),
				route("5.0009"), route("5.0011"), route("5.0012"))
		val trips = RoadRouter.parseRoutes(json, start, end)
		assertEquals(listOf(5.001, 5.0009, 5.0011), trips.map { it.legs.first().path.last().lon })
		assertEquals(RoadRouter.parse(response(route())), trips.first())
		assertThrows(IllegalArgumentException::class.java) { RoadRouter.parse(json) }
	}

	@Test fun guardsApplyToAlternativesToo() {
		val shifted = route().replace("[5,52]", "[5.0001,52]")
		val snapped = response(route(), shifted).replace("\"routes\"", """"waypoints":[{"location":[5,52]},{"location":[5.002,52.001]}],"routes"""")
		for (bad in listOf(response(), snapped, response(route(), route().replace("arrive", "turn")),
				response(route(), route().replace("111", "-1")), response(route(), route().replace("5.00", "6.00").replace("[5,52]", "[6,52]")))) {
			assertThrows(IllegalArgumentException::class.java) { RoadRouter.parseRoutes(bad, start, end) }
		}
	}

	@Test fun lanesBelongToUpcomingTurnNotFollowingTravel() {
		val junctions = """[{"lanes":$left,"location":[5.001,52]},{"location":[5.001,52.0005],"lanes":$right}]"""
		val trips = RoadRouter.parseRoutes(response(route(junctions = junctions), route("5.0009")), start, end)
		assertEquals(listOf(listOf(true, false), listOf(false, true), emptyList()), trips.first().legs.map { it.lanes })
		assertTrue(trips.last().legs.first().lanes.isEmpty())
	}

	@Test fun noGuessingFromNearbyOrAmbiguousJunctions() {
		val junction = """{"location":[5.001,52],"lanes":$left}"""
		for (data in listOf("[]", "[$junction,$junction]",
				"""[{"location":[],"lanes":$left}]""", """[{"location":[5.001,null],"lanes":$left}]""", """[{"lanes":$left}]""",
				"""[{"location":[5.001,52.00001],"lanes":$left}]""",
				"""[{"location":[5.001,52.0005],"lanes":$right},$junction]""",
				"""[{"location":[5.001,52]},{"location":[5.001,52.0005],"lanes":$right}]""")) {
			assertTrue(RoadRouter.parse(response(route(junctions = data))).legs.first().lanes.isEmpty())
		}
		val missing = route(junctions = "[$junction]").replace("\"left\",\"location\":[5.001,52]", "\"left\"")
		assertTrue(RoadRouter.parse(response(missing)).legs.first().lanes.isEmpty())
	}

	@Test fun invalidLaneSuppressesWholeRowWithoutShiftingOtherTurns() {
		val tooMany = List(17) { """{"valid":true}""" }.joinToString()
		for (lanes in listOf("""[{"valid":true},{}]""", """[{"valid":"false"},{"valid":true}]""",
				"""[{"valid":false},{"valid":false}]""", "[null,{\"valid\":true}]", "[$tooMany]")) {
			val data = """[{"location":[5.001,52],"lanes":$lanes}]"""
			val legs = RoadRouter.parse(response(route(junctions = data))).legs
			assertTrue(legs.first().lanes.isEmpty())
			assertEquals(listOf(false, true), legs[1].lanes)
		}
	}
}