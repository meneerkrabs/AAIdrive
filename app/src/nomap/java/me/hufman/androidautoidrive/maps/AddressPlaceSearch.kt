package me.hufman.androidautoidrive.maps

import android.content.Context
import android.location.Address
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.CarInformation
import me.hufman.androidautoidrive.carapp.navigation.AndroidGeocoderSearcher

fun Address.addressLines(): List<String> {
	return (0..maxAddressLineIndex).mapNotNull { getAddressLine(it) }
}

class AddressPlaceSearch(private val searcher: AndroidGeocoderSearcher, private val locationProvider: CarLocationProvider,
                         private val scope: CoroutineScope): MapPlaceSearch {
	companion object {
		fun getInstance(context: Context): AddressPlaceSearch {
			val scope = (context as? LifecycleOwner)?.lifecycleScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)
			return AddressPlaceSearch(AndroidGeocoderSearcher(context.applicationContext),
					CdsLocationProvider(CarInformation.cachedCdsData, false), scope)
		}
	}

	override fun searchLocationsAsync(query: String): Deferred<List<MapResult>> = scope.async(Dispatchers.IO) {
		val currentLocation = locationProvider.currentLocation?.let {
			LatLong(it.latitude, it.longitude)
		}
		searcher.searchAll(query, 5).map {
			val lines = it.addressLines()
			val feature = it.featureName.orEmpty()
			val name = if (lines.firstOrNull()?.startsWith(feature) == true) "" else feature
			val placeLocation = LatLong(it.latitude, it.longitude)
			MapResult(it.url ?: "", name, lines.joinToString(", "),
					placeLocation, currentLocation?.distanceFrom(placeLocation)?.toFloat())
		}
	}

	override fun resultInformationAsync(resultId: String): Deferred<MapResult?> {
		return CompletableDeferred(null as? MapResult?)
	}
}
