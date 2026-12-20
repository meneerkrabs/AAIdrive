package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class RouteRoadRouterTest {
	private val start = RoutePoint(52.0, 5.0)
	private val end = RoutePoint(52.001, 5.002)
	private val response = """{"code":"Ok","routes":[{"legs":[{"steps":[
		{"distance":68.5,"duration":8,"maneuver":{"type":"depart"},"geometry":{"type":"LineString","coordinates":[[5,52],[5,52],[5.001,52]]}},
		{"distance":111,"duration":13,"name":"","ref":"N1","maneuver":{"type":"roundabout","exit":2,"modifier":"right"},"geometry":{"coordinates":[[5.001,52],[5.001,52.001]]}},
		{"distance":68,"duration":6,"name":"Kade","maneuver":{"type":"exit roundabout"},"geometry":{"coordinates":[[5.001,52.001],[5.002,52.001]]}},
		{"distance":0,"duration":0,"maneuver":{"type":"arrive","location":[5.002,52.001]},"geometry":{"coordinates":[[5.002,52.001],[5.002,52.001]]}}
	]}]}]}"""

	@Test fun upcomingManeuversKeepPreviousTravel() {
		val legs = RoadRouter.parse(response).legs
		assertEquals(3, legs.size)
		assertEquals(RoadLeg(listOf(start, RoutePoint(52.0, 5.001)), 68.5, 8.0, "roundabout", "right", "N1", 2), legs.first())
		assertEquals("exit roundabout", legs[1].kind)
		assertEquals("Kade", legs[1].street)
		assertEquals("arrive", legs.last().kind)
		assertEquals(end, legs.last().path.last())
	}

	@Test fun ordinaryTurnAndEmptyArrivalGeometry() {
		val turn = response.replace("\"roundabout\",\"exit\":2", "\"turn\"")
				.replace("[5.002,52.001],[5.002,52.001]", "")
		val legs = RoadRouter.parse(turn).legs
		assertEquals("turn", legs.first().kind)
		assertNull(legs.first().exit)
		assertEquals("arrive", legs.last().kind)
		assertThrows(IllegalArgumentException::class.java) {
			RoadRouter.parse(turn.replace("[5,52],[5,52]", "[5,52],[35,52]"))
		}
	}

	@Test fun ignoresEmptyMarkersButNotMissingTravel() {
		val marker = """{"distance":0,"duration":0,"maneuver":{"type":"continue"},"geometry":{"coordinates":[]}},"""
		val extra = response.replace("{\"distance\":111", marker + "{\"distance\":111")
		assertEquals(RoadRouter.parse(response), RoadRouter.parse(extra))
		assertThrows(IllegalArgumentException::class.java) { RoadRouter.parse(extra.replace("\"distance\":0", "\"distance\":1")) }
	}

	@Test fun rejectsBrokenOrUnusableRoutes() {
		for (bad in listOf("{", "{}", response + "{}", response.replace("Ok", "NoRoute"),
				response.replace("arrive", "turn"), response.replace("[5,52]", "[5,91]"),
				response.replace("68.5", "1e999"), response.replace("68.5", "-1"), response.replace("68.5", "999999999"),
				response.replace("\"duration\":8", "\"duration\":NaN"), response.replace("[5.001,52.001],[5.002", "[6,52],[5.002"),
				response.replace("\"exit\":2", "\"exit\":2.5"), response.replace("Kade", "x".repeat(5 * 1024 * 1024)))) {
			assertThrows(IllegalArgumentException::class.java) { RoadRouter.parse(bad) }
		}
	}

	@Test fun checksBothRequestedEndpointsOffline() {
		assertEquals(RoadRouter.parse(response), RoadRouter.parse(response, start, end))
		val far = RoutePoint(52.01, 5.0)
		assertThrows(IllegalArgumentException::class.java) { RoadRouter.parse(response, far, end) }
		assertThrows(IllegalArgumentException::class.java) { RoadRouter.parse(response, start, far) }
	}

	@Test fun rejectsExtraStopsAndMismatchedSnaps() {
		val waypoints = """"waypoints":[{"location":[5,52]},{"location":[5.002,52.001]}],"""
		val snapped = response.replace("\"routes\"", waypoints + "\"routes\"")
		assertEquals(RoadRouter.parse(response), RoadRouter.parse(snapped))
		for (bad in listOf(snapped.replace("[5,52]}", "[6,52]}"),
				snapped.replace("[5,52]}", "[5,52]},{\"location\":[5,52]}"),
				snapped.replace("\"legs\":[", "\"legs\":[{},"),
				snapped.replace("[5,52]}", "[5,52],\"distance\":501}"))) {
			assertThrows(IllegalArgumentException::class.java) { RoadRouter.parse(bad) }
		}
	}

	@Test fun buildsOnlyHttpsOsrmRequests() {
		val base = "https://routing.openstreetmap.de/routed-car"
		assertEquals("$base/route/v1/driving/5.0,52.0;5.002,52.001?steps=true&overview=false&geometries=geojson",
				RoadRouter.requestUrl(start, end, "$base/").toString())
		for (bad in listOf("http://example.org", "https://user@example.org", "$base?x", "$base#", "https:///path")) {
			assertThrows(IllegalArgumentException::class.java) { RoadRouter.requestUrl(start, end, bad) }
		}
	}
}