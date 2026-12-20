package me.hufman.androidautoidrive.carapp.maps

import android.location.Location
import com.mapbox.api.directions.v5.MapboxDirections
import com.mapbox.api.directions.v5.models.DirectionsResponse
import com.mapbox.api.directions.v5.models.DirectionsRoute
import com.mapbox.api.directions.v5.models.LegStep
import com.mapbox.api.directions.v5.models.RouteLeg
import com.mapbox.api.directions.v5.models.StepManeuver
import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.maps.CarLocationProvider
import me.hufman.androidautoidrive.maps.LatLong
import org.junit.Assert.*
import org.junit.Test
import org.mockito.Answers
import org.mockito.kotlin.*
import retrofit2.Callback
import retrofit2.Response

class MapboxNavControllerTest {
	private val request = mock<MapboxDirections>()
	private val client = mock<MapboxDirections.Builder>(defaultAnswer = Answers.RETURNS_SELF) {
		on { build() } doReturn request
	}
	private val fix = mock<Location> { on { latitude } doReturn 0.0005 }
	private val locations = mock<CarLocationProvider>()
	private val controller = MapboxNavController(client, locations) {}
	private val destination = LatLong(0.001, 0.0)
	// Two synthetic polyline6 points from (0,0) to (0.001,0).
	private val line = "??o}@?"

	private fun respond(stepGeometry: String) {
		val maneuver = mock<StepManeuver> { on { instruction() } doReturn "Depart" }
		val step = mock<LegStep> {
			on { geometry() } doReturn stepGeometry
			on { duration() } doReturn 20.0
			on { distance() } doReturn 150.0
			on { maneuver() } doReturn maneuver
		}
		val leg = mock<RouteLeg> { on { steps() } doReturn listOf(step) }
		val route = mock<DirectionsRoute> {
			on { geometry() } doReturn line
			on { legs() } doReturn listOf(leg)
		}
		val body = mock<DirectionsResponse> { on { routes() } doReturn listOf(route) }
		val callback = argumentCaptor<Callback<DirectionsResponse>>()
		verify(request).enqueueCall(callback.capture())
		callback.lastValue.onResponse(mock(), Response.success(body))
	}

	@Test fun waitsForFixAndUsesReportedDistanceForProgress() {
		controller.navigateTo(destination)
		verifyNoInteractions(request)
		whenever(locations.currentLocation) doReturn fix
		controller.onLocationAvailable()
		controller.onLocationAvailable()
		respond(line)
		val info = requireNotNull(controller.progress?.at(RoutePoint(0.0005, 0.0)))
		assertEquals(75.0, info.remainingMeters, 0.1)
		assertEquals(10.0, info.remainingSeconds, 0.1)
	}

	@Test fun brokenStepDoesNotEraseValidOverview() {
		whenever(locations.currentLocation) doReturn fix
		controller.navigateTo(destination)
		respond("_")
		assertEquals(destination, controller.currentNavDestination)
		assertNotNull(controller.currentNavRoute)
		assertNull(controller.progress)
	}

	@Test fun responseAfterStopDoesNotRestoreRoute() {
		whenever(locations.currentLocation) doReturn fix
		controller.navigateTo(destination)
		controller.stopNavigation()
		respond(line)
		assertNull(controller.currentNavRoute)
		assertNull(controller.progress)
	}
}
