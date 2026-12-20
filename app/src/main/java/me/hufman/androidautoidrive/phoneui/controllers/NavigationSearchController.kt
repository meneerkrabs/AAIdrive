package me.hufman.androidautoidrive.phoneui.controllers

import me.hufman.androidautoidrive.drive.NavigationInput

import android.location.Address
import me.hufman.androidautoidrive.maps.LatLong
import androidx.lifecycle.Observer
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.DefaultDispatcherProvider
import me.hufman.androidautoidrive.DispatcherProvider
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.carapp.navigation.NavigationParser
import me.hufman.androidautoidrive.carapp.navigation.NavigationTrigger
import me.hufman.androidautoidrive.maps.MapPlaceSearch
import me.hufman.androidautoidrive.maps.MapResult
import me.hufman.androidautoidrive.phoneui.viewmodels.NavigationStatusModel
import java.net.URLEncoder

class NavigationSearchController(val scope: CoroutineScope, val parser: NavigationParser, val mapPlaceSearch: MapPlaceSearch,
                                 val navigationTrigger: NavigationTrigger, val navigationStatusModel: NavigationStatusModel,
                                 val dispatchers: DispatcherProvider = DefaultDispatcherProvider()) {
	var job: Job? = null

	companion object {
		const val TRIES = 3
		const val TIMEOUT = 5000L
		const val SUCCESS = 3000L
	}

	fun startNavigation() {
		startNavigation(navigationStatusModel.query.value ?: "")
	}

	@Suppress("BlockingMethodInNonBlockingContext")
	fun startNavigation(result: MapResult) {
		job?.cancel()   // cancel a previous search or pending state
		job = scope.launch(dispatchers.Main) {
			// show that we are searching while resolving the full MapResult
			navigationStatusModel.isSearching.value = true
			navigationStatusModel.searchStatus.value = { getString(R.string.lbl_navigation_listener_searching) }
			navigationStatusModel.searchFailed.value = false

			val expandedResult = if (result.location != null) {
				result
			} else {
				mapPlaceSearch.resultInformationAsync(result.id).await() ?: result
			}
			if (expandedResult.address != null) {
				navigationStatusModel.query.value = expandedResult.toString()
			}

			// convert to a geo: search url for NavigationTrigger
			// Google Place results don't include a location, for some reason
			val query = if (expandedResult.location != null) {
				"geo:0,0?q=${expandedResult.location.latitude},${expandedResult.location.longitude}+%28${URLEncoder.encode(expandedResult.toString(),"UTF-8")}%29"
			} else {
				"geo:0,0?q=${URLEncoder.encode(result.address, "UTF-8")}"
			}
			startNavigationUpdates(query)
		}
	}

	fun startNavigation(query: CharSequence): Boolean {
		job?.cancel()   // cancel a previous search or pending state
		job = scope.launch(dispatchers.Main) {
			startNavigationUpdates(query)
		}
		return false    // hide the keyboard after clicking the search button
	}

	/**
	 * Run the navigation process, and update the status module at different phases
	 */
	private suspend fun startNavigationUpdates(query: CharSequence) {
		navigationStatusModel.isSearching.value = true
		navigationStatusModel.searchStatus.value = { getString(R.string.lbl_navigation_listener_searching) }
		navigationStatusModel.searchFailed.value = false
		val result = searchAddress(query)

		// start navigation in the car
		if (result == null) {
			navigationStatusModel.searchStatus.value = { getString(R.string.lbl_navigation_listener_parsefailure) }
			navigationStatusModel.searchFailed.value = true
		} else {
			navigationStatusModel.searchStatus.value = { getString(R.string.lbl_navigation_listener_pending) }

			if (triggerNavigation(result)) {
				navigationStatusModel.searchStatus.value = { getString(R.string.lbl_navigation_listener_success) }
			} else {
				navigationStatusModel.searchFailed.value = true
				navigationStatusModel.searchStatus.value = { getString(R.string.lbl_navigation_listener_unsuccess) }
			}
		}

		// clear the progress text
		navigationStatusModel.isSearching.value = false
		delay(SUCCESS)
		navigationStatusModel.searchStatus.value = { "" }
	}

	suspend fun searchAddress(query: CharSequence): Address? {
		val url = if (query.startsWith("geo:") ||
				query.startsWith("google.navigation:") ||
				query.startsWith("http")) {
			query
		} else {
			"geo:0,0?q=${URLEncoder.encode(query.toString(), "UTF-8")}"
		}

		val result = withContext(dispatchers.IO) {
			parser.parseUrl(url.toString()) ?:
			parser.parseUrl(url.toString()) // try a second time
		}
		return result
	}

	suspend fun triggerNavigation(destination: Address): Boolean {
		val model = navigationStatusModel
		val observer = Observer<Boolean> {}
		model.isCarNavigating.observeForever(observer)
		model.isCustomNaviSupportedAndPreferred.observeForever(observer)
		val custom = model.isCustomNaviSupportedAndPreferred.value == true
		val expected = LatLong(destination.latitude, destination.longitude)
		var acknowledged = false
		val confirmation = Observer<LatLong?> { acknowledged = it == expected }
		try {
			model.customNavDestination.observeForever(confirmation)
			// Ignore the initial LiveData replay, even when re-requesting the same place.
			acknowledged = false
			// Never restart an in-flight network route just because it takes >5 seconds.
			val attempts = if (custom) 1 else TRIES
			val seconds = (TIMEOUT * TRIES / attempts / 1000).toInt()
			repeat(attempts) {
				withContext(dispatchers.IO) { navigationTrigger.triggerNavigation(destination) }
				repeat(seconds) {
					delay(1000)
					if (NavigationInput.confirmed(custom, model.isCarNavigating.value == true, acknowledged)) return true
				}
			}
			return false
		} finally {
			model.customNavDestination.removeObserver(confirmation)
			model.isCarNavigating.removeObserver(observer)
			model.isCustomNaviSupportedAndPreferred.removeObserver(observer)
		}
	}
}