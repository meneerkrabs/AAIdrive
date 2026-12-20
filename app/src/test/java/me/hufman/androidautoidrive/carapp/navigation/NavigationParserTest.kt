package me.hufman.androidautoidrive.carapp.navigation

import android.location.Address
import android.location.Geocoder
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.mockito.Mockito.mockConstruction
import me.hufman.androidautoidrive.drive.NavigationInput
import me.hufman.androidautoidrive.drive.PhoneRoute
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
	fun googleMapsManifestAuthorities() = runBlocking {
		mockConstruction(Address::class.java).use {
			for (host in listOf("ditu.google.cn", "ditu.google.com", "local.google.com", "maps.google.cat",
					"www.google.cat", "maps.google.co.uk", "www.google.nl", "google.com")) {
				assertNotNull(host, parser.parseUrl("https://$host/maps/search/52.09,5.12"))
			}
		}
	}

	@Test
	fun googleMapsExceptionsAreExactAuthorities() = runBlocking {
		whenever(parser.addressSearcher.searchAsync("Main")) doReturn address
		for (host in listOf("ditu.google.nl", "local.google.cn", "google.cat", "mail.google.cat",
				"maps.google.cat.example", "ditu.google.com:443", "user@local.google.com", "x.ditu.google.cn")) {
			assertNull(host, parser.parseUrl("https://$host/maps/search/Main"))
		}
		verifyNoInteractions(parser.addressSearcher, redirector)
	}

	@Test
	fun malformedCoordinatesAreNotDestinations() = runBlocking {
		for (url in listOf("geo:--1,2", "geo:0,0?q=1,2.3.4", "google.navigation:q=1,.",
				"https://maps.google.com/maps/search/91,1", "https://maps.google.com/?q=1,-181")) {
			assertNull(url, parser.parseUrl(url))
		}
	}

	@Test
	fun sharedWazeCoordinatesSkipGeocoding() = runBlocking {
		mockConstruction(Address::class.java).use {
			val share = NavigationInput.extract("Destination\n${PhoneRoute.waze("52.09, -5.12")}")
			for (url in listOf(share, "https://www.waze.com/ul?ll=52.09,-5.12&q=Label")) {
				val result = requireNotNull(parser.parseUrl(url))
				verify(result).latitude = 52.09
				verify(result).longitude = -5.12
			}
			verifyNoInteractions(parser.addressSearcher, redirector)
		}
	}

	@Test
	fun wazeQueryIsDecodedOnceAndUsesAsyncSearch() = runBlocking {
		val query = "R&D + CS %20"
		whenever(parser.addressSearcher.searchAsync(query)) doReturn address
		assertSame(address, parser.parseUrl(PhoneRoute.waze(query)))
		verify(parser.addressSearcher).searchAsync(query)
		Unit
	}

	@Test
	fun ambiguousAndInvalidWazeLinksDoNotFallBackToSearch() = runBlocking {
		for (url in listOf("https://waze.com.invalid/ul?q=Main", "https://waze.com@invalid.com/ul?q=Main",
				"https://waze.com/ul?ll=91,2&q=Main", "https://waze.com/ul?ll=0,0",
				"https://waze.com/ul?ll=1,2&ll=3,4", "https://waze.com/ul?q=First&q=Second",
				"https://waze.com/ul?ll=1,2foo", "https://waze.com/ul?favorite=home")) {
			assertNull(url, parser.parseUrl(url))
		}
		verifyNoInteractions(parser.addressSearcher, redirector)
	}

	@Test
	fun explicitProviderDestinationsIgnoreViewport() = runBlocking {
		mockConstruction(Address::class.java).use {
			for (url in listOf(PhoneRoute.here("52.09,-5.12"), PhoneRoute.osmand("52.09,-5.12"),
					PhoneRoute.openStreetMap("52.09,-5.12"), "geo:0,0?q=52.09,-5.12%28Main+Street%29",
					"https://share.here.com/l/52.09,-5.12,Utrecht?z=16",
					"https://share.here.com/r/mylocation/1,2/52.09,-5.12?m=d",
					"https://share.here.com/g/1,2/52.09%2C-5.12",
					"https://wego.here.com/directions/drive/mylocation/52.09,-5.12?map=1,2,14,normal",
					"https://wego.here.com/?destination=52.09%2C-5.12",
					"https://www.openstreetmap.org/?mlon=-5.12&mlat=52.09#map=15/1/2",
					"https://openstreetmap.org/?mlat=52.09&mlon=-5.12",
					"https://osmand.net/map/?pin=52.09,-5.12#9/1/2",
					"https://osmand.net/map/?start=1,2&finish=52.09,-5.12&profile=car&pin=3,4#9/1/2")) {
				val share = NavigationInput.extract("Share\n${requireNotNull(url)}")
				val result = requireNotNull(parser.parseUrl(share)) { url }
				verify(result).latitude = 52.09
				verify(result).longitude = -5.12
			}
			verifyNoInteractions(parser.addressSearcher, redirector)
		}
	}

	@Test
	fun phoneSearchRoundTripsEscapesOnce() = runBlocking {
		val query = "R&D + CS %20"
		whenever(parser.addressSearcher.searchAsync(query)) doReturn address
		assertSame(address, parser.parseUrl(PhoneRoute.here(query)))
		assertSame(address, parser.parseUrl(PhoneRoute.osmand(query)))
		verify(parser.addressSearcher, times(2)).searchAsync(query)
		Unit
	}

	@Test
	fun invalidProviderLinksNeverResolveAsSearch() = runBlocking {
		for (url in listOf("https://share.here.com/l/52,5junk", "https://share.here.com/l/52,5,6",
				"https://share.here.com/r/mylocation/52,5/bad", "https://share.here.com/g/91,5/1,2",
				"https://share.here.com/r/mylocation/1,2?destination=3,4", "https://wego.here.com/?map=1,2,14,normal",
				"https://share.here.com:443/l/1,2", "https://user@share.here.com/l/1,2",
				"https://share.here.com.google.example/l/1,2?q=Main", "https://invalid.example/849VQJQ5+XX?plus.codes",
				"https://openstreetmap.org/#map=15/1/2", "https://openstreetmap.org/?mlat=1#map=15/1/2",
				"https://openstreetmap.org/?mlat=1&mlon=2&%6Dlat=3", "https://osmand.net/map/#9/1/2",
				"https://osmand.net/map/?finish=1,181&pin=1,2", "https://osmand.net/map/?pin=1,2&pin=2,3",
				"geo:0,0?q=https%3A%2F%2Funsupported.example", "geo:0,0?q=1,2junk", "geo:0,0?q=A&q=B")) {
			assertNull(url, parser.parseUrl(url))
		}
		verifyNoInteractions(parser.addressSearcher, redirector)
	}

	@Test
	fun shortLinkIoFailureIsAMiss() = runBlocking {
		whenever(redirector.tryRedirect(any())) doAnswer { throw IOException("offline") }
		assertNull(parser.parseUrl("https://maps.app.goo.gl/example"))
		assertNull(parser.parseUrl("https://goo.gl/maps/example"))
	}
}
