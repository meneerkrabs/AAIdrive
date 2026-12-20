package me.hufman.androidautoidrive.maps

import android.location.Address
import android.location.Geocoder
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.carapp.navigation.AndroidGeocoderSearcher
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*

class AddressPlaceSearchTest {
	private val geocoder = mock<Geocoder>()
	private val listener = CompletableDeferred<Geocoder.GeocodeListener>()

	private fun search(scope: CoroutineScope): Deferred<List<MapResult>> {
		doAnswer { listener.complete(it.getArgument(2)); Unit }
			.whenever(geocoder).getFromLocationName(eq("Main"), eq(5), any())
		return AddressPlaceSearch(AndroidGeocoderSearcher(geocoder, 33), mock(), scope).searchLocationsAsync("Main")
	}

	@Test
	fun missingFieldsAndIncompleteCoordinates() = runBlocking {
		val results = search(this)
		val address = mock<Address> {
			on { hasLatitude() } doReturn true
			on { hasLongitude() } doReturn true
			on { latitude } doReturn 45.0
			on { longitude } doReturn 2.0
		}
		withTimeout(2000) { listener.await() }.onGeocode(listOf(mock(), address))
		assertEquals(listOf(MapResult("", "", "", LatLong(45.0, 2.0))), results.await())
	}

	@Test
	fun lifecycleCancellationDiscardsLateResult() = runBlocking {
		val owner = Job()
		val results = search(CoroutineScope(owner))
		val callback = withTimeout(2000) { listener.await() }
		owner.cancelAndJoin()
		callback.onGeocode(emptyList())
		assertTrue(results.isCancelled)
	}
}
