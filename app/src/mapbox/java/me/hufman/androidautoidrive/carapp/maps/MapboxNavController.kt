package me.hufman.androidautoidrive.carapp.maps

import me.hufman.androidautoidrive.drive.RouteRequests

import android.util.Log
import com.mapbox.api.directions.v5.DirectionsCriteria
import com.mapbox.api.directions.v5.MapboxDirections
import com.mapbox.api.directions.v5.models.DirectionsResponse
import com.mapbox.core.constants.Constants.PRECISION_6
import com.mapbox.geojson.LineString
import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.drive.RouteProgress
import me.hufman.androidautoidrive.drive.RouteStep
import com.mapbox.geojson.Point
import me.hufman.androidautoidrive.BuildConfig
import me.hufman.androidautoidrive.maps.CarLocationProvider
import me.hufman.androidautoidrive.maps.LatLong
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

fun LatLong.toPoint(): Point {
	return Point.fromLngLat(this.longitude, this.latitude)
}

class MapboxNavController(val client: MapboxDirections.Builder, val locationProvider: CarLocationProvider, val callback: (MapboxNavController) -> Unit) {
	companion object {
		fun getInstance(locationProvider: CarLocationProvider, callback: (MapboxNavController) -> Unit): MapboxNavController {
			val client = MapboxDirections.builder()
					.overview(DirectionsCriteria.OVERVIEW_FULL)
					.steps(true)
					.language(java.util.Locale.getDefault())
					.profile(DirectionsCriteria.PROFILE_DRIVING_TRAFFIC)
					.accessToken(BuildConfig.MapboxAccessToken)
			return MapboxNavController(client, locationProvider, callback)
		}
	}

	var currentNavDestination: LatLong? = null
		private set
	var currentNavRoute: LineString? = null
		private set

	var progress: RouteProgress? = null
		private set
	private val requests = RouteRequests()
	private var awaitingLocation = false

	fun navigateTo(dest: LatLong) {
		requests.cancel()
		currentNavRoute = null
		progress = null
		currentNavDestination = dest
		awaitingLocation = true
		callback(this)
		onLocationAvailable()
	}

	fun onLocationAvailable() {
		if (!awaitingLocation) return
		val here = locationProvider.currentLocation ?: return
		val dest = currentNavDestination ?: return
		awaitingLocation = false
		routeNavigation(LatLong(here.latitude, here.longitude), dest)
	}

	fun stopNavigation() {
		requests.cancel()
		awaitingLocation = false
		currentNavDestination = null
		currentNavRoute = null
		progress = null
		callback(this)
	}

	private fun routeNavigation(start: LatLong, dest: LatLong) {
		val requestId = requests.begin()
		val request = client.waypoints(ArrayList())     // clear any previous origin/destination
				.bearings(ArrayList())
				.origin(start.toPoint())
				.destination(dest.toPoint())
//				.addBearing(bearing.toDouble(), 90.0)
				.build()
		request.enqueueCall(object: Callback<DirectionsResponse> {
			override fun onResponse(call: Call<DirectionsResponse>, response: Response<DirectionsResponse>) {
				if (!requests.current(requestId)) return
				val route = response.body()?.routes()?.firstOrNull()
				val geometry = route?.geometry()
				if (geometry.isNullOrEmpty()) return stopNavigation()
				try {
					val line = LineString.fromPolyline(geometry, PRECISION_6)
					if (line.coordinates().size < 2) return stopNavigation()
					currentNavRoute = line
				} catch (_: RuntimeException) {
					Log.w(TAG, "Could not decode route geometry")
					return stopNavigation()
				}
				// Step guidance is optional. A broken maneuver must not erase a valid overview.
				progress = try {
					val steps = route.legs().orEmpty().flatMap { leg -> leg.steps().orEmpty() }
					RouteProgress(steps.map { step ->
						val points = step.geometry()?.takeIf { it.isNotBlank() }?.let {
							LineString.fromPolyline(it, PRECISION_6).coordinates()
						}.orEmpty()
						RouteStep(points.map { RoutePoint(it.latitude(), it.longitude()) },
							step.duration(), step.maneuver().instruction().orEmpty(), step.distance())
					})
				} catch (_: RuntimeException) {
					null
				}
				callback(this@MapboxNavController)
			}

			override fun onFailure(call: Call<DirectionsResponse>, t: Throwable) {
				if (requests.current(requestId)) stopNavigation()
			}
		})
	}
}