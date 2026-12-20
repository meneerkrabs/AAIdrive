package me.hufman.androidautoidrive.carapp.maps

import me.hufman.androidautoidrive.drive.RouteRequests

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.google.android.gms.maps.model.LatLng
import com.google.maps.DirectionsApi
import com.google.maps.GeoApiContext
import com.google.maps.PendingResult
import com.google.maps.model.DirectionsResult
import com.google.maps.model.TravelMode
import me.hufman.androidautoidrive.maps.CarLocationProvider
import me.hufman.androidautoidrive.maps.LatLong
import java.util.concurrent.TimeUnit

class GMapsNavController(val geoClient: GeoApiContext, val locationProvider: CarLocationProvider, var callback: (GMapsNavController) -> Unit) {
	companion object {
		fun getInstance(context: Context, locationProvider: CarLocationProvider, callback: (GMapsNavController) -> Unit): GMapsNavController {
			val api_key = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
					.metaData.getString("com.google.android.geo.API_KEY") ?: ""
			val geoClient = GeoApiContext().setQueryRateLimit(3)
					.setApiKey(api_key)
					.setConnectTimeout(5, TimeUnit.SECONDS)
					.setReadTimeout(5, TimeUnit.SECONDS)
					.setWriteTimeout(5, TimeUnit.SECONDS)
			return GMapsNavController(geoClient, locationProvider, callback)
		}
	}

	var currentNavDestination: LatLong? = null
		private set
	var currentNavRoute: List<LatLng>? = null
		private set

	private val requests = RouteRequests()
	private var awaitingLocation = false

	fun navigateTo(dest: LatLong) {
		requests.cancel()
		currentNavRoute = null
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
		callback(this)
	}

	private fun routeNavigation(start: LatLong, dest: LatLong) {
		val requestId = requests.begin()
		// start a route search
		val origin = com.google.maps.model.LatLng(start.latitude, start.longitude)
		val routeDest = com.google.maps.model.LatLng(dest.latitude, dest.longitude)

		val directionsRequest = DirectionsApi.newRequest(geoClient)
				.mode(TravelMode.DRIVING)
				.origin(origin)
				.destination(routeDest)
		directionsRequest.setCallback(object: PendingResult.Callback<DirectionsResult> {
			override fun onFailure(e: Throwable?) {
				android.os.Handler(android.os.Looper.getMainLooper()).post {
					if (requests.current(requestId)) stopNavigation()
				}
			}

			override fun onResult(result: DirectionsResult?) {
				val points = try {
					result?.routes?.firstOrNull()?.overviewPolyline?.decodePath()?.map { LatLng(it.lat, it.lng) }
				} catch (_: RuntimeException) { null }
				android.os.Handler(android.os.Looper.getMainLooper()).post {
					if (!requests.current(requestId)) return@post
					if (points == null || points.size < 2) return@post stopNavigation()
					currentNavRoute = points
					callback(this@GMapsNavController)
				}
			}
		})
	}
}