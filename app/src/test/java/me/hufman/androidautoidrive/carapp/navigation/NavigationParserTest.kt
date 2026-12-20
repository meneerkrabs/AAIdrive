package me.hufman.androidautoidrive.carapp.navigation

import android.location.Address
import android.location.Geocoder
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*
import java.io.IOException

class NavigationParserTest {
	private val geocoder = mock<Geocoder>()
	private val address = mock<Address> {
		on { hasLatitude() } doReturn true
		on { hasLongitude() } doReturn true
	}
	private val redirector = mock<URLRedirector>()

	@Test
	fun callbackCompletesOnlyOnce() = runBlocking {
		doAnswer {
			val listener = it.getArgument<Geocoder.GeocodeListener>(2)
			listener.onGeocode(listOf(address))
			listener.onError(null)
		}.whenever(geocoder).getFromLocationName(eq("Main"), eq(1), any())
		assertSame(address, AndroidGeocoderSearcher(geocoder, 33).searchAsync("Main"))
	}

	@Test
	fun callbackErrorAndMissingCallbackAreMisses() = runBlocking {
		doAnswer { it.getArgument<Geocoder.GeocodeListener>(2).onError(null) }
			.whenever(geocoder).getFromLocationName(eq("error"), eq(1), any())
		val searcher = AndroidGeocoderSearcher(geocoder, 33, 200)
		assertNull(searcher.searchAsync("error"))
		assertNull(withTimeout(2000) { searcher.searchAsync("timeout") })
	}

	@Test
	fun cancellingParserDoesNotWaitForCallback() = runBlocking {
		val listener = CompletableDeferred<Geocoder.GeocodeListener>()
		doAnswer { listener.complete(it.getArgument(2)); Unit }
			.whenever(geocoder).getFromLocationName(eq("Main"), eq(1), any())
		val parser = NavigationParser(AndroidGeocoderSearcher(geocoder, 33), redirector)
		val result = async { parser.parseUrl("geo:0,0?q=Main") }
		val callback = withTimeout(2000) { listener.await() }
		withTimeout(2000) { result.cancelAndJoin() }
		callback.onGeocode(listOf(address))
		assertTrue(result.isCancelled)
	}

	@Suppress("DEPRECATION")
	@Test
	fun calendarAndLegacyLookup() {
		val caller = Thread.currentThread()
		whenever(geocoder.getFromLocationName("Main", 1)) doAnswer {
			assertNotSame(caller, Thread.currentThread())
			listOf(address)
		}
		whenever(geocoder.getFromLocationName("offline", 1)) doThrow IOException()
		val searcher = AndroidGeocoderSearcher(geocoder, 32)
		assertSame(address, searcher.search("Main"))
		assertNull(searcher.search("offline"))
	}

	@Test
	fun rejectedRequestIsAMiss() = runBlocking {
		doThrow(IllegalArgumentException()).whenever(geocoder).getFromLocationName(eq("invalid"), eq(1), any())
		assertNull(AndroidGeocoderSearcher(geocoder, 33).searchAsync("invalid"))
	}

	@Suppress("DEPRECATION")
	@Test
	fun legacyTimeoutInterruptsBlockedWorker() = runBlocking {
		val interrupted = CompletableDeferred<Unit>()
		whenever(geocoder.getFromLocationName("slow", 1)) doAnswer {
			try {
				Thread.sleep(5000)
			} catch (e: InterruptedException) {
				interrupted.complete(Unit)
			}
			listOf(address)
		}
		withTimeout(2000) {
			assertNull(AndroidGeocoderSearcher(geocoder, 32, 250).searchAsync("slow"))
			interrupted.await()
		}
	}

	private val parser = NavigationParser(mock(), redirector)

	@Test
	fun malformedCoordinatesAreNotDestinations() = runBlocking {
		for (url in listOf("geo:--1,2", "geo:0,0?q=1,2.3.4", "google.navigation:q=1,.",
				"https://maps.google.com/maps/search/91,1", "https://maps.google.com/?q=1,-181")) {
			assertNull(url, parser.parseUrl(url))
		}
	}

	@Test
	fun shortLinkIoFailureIsAMiss() = runBlocking {
		whenever(redirector.tryRedirect(any())) doAnswer { throw IOException("offline") }
		assertNull(parser.parseUrl("https://maps.app.goo.gl/example"))
		assertNull(parser.parseUrl("https://goo.gl/maps/example"))
	}
}
