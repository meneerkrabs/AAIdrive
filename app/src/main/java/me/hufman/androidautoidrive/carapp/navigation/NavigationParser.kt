package me.hufman.androidautoidrive.carapp.navigation

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.util.Log
import com.google.openlocationcode.OpenLocationCode
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.drive.ProviderLinks
import me.hufman.androidautoidrive.maps.LatLong
import java.io.IOException
import java.net.*
import java.util.*
import java.util.concurrent.FutureTask

private const val LOOKUP_TIMEOUT_MS = 5000L

// A legacy Geocoder or URLConnection can ignore interruption. Bound the caller's wait
// independently, and let CompletableDeferred discard late or duplicate callbacks.
private suspend fun <T> awaitLookup(timeoutMs: Long, start: (CompletableDeferred<T>) -> Unit): T? {
	return withTimeoutOrNull(timeoutMs) {
		val result = CompletableDeferred<T>()
		val task = FutureTask {
			try {
				start(result)
			} catch (e: Throwable) {
				// Transfer failures to the waiting coroutine rather than losing them in FutureTask.
				result.completeExceptionally(e)
			}
		}
		Dispatchers.IO.asExecutor().execute(task)
		try {
			result.await()
		} catch (e: IOException) {
			null
		} catch (e: IllegalArgumentException) {
			null
		} finally {
			if (result.isActive) {
				result.cancel()
				task.cancel(true)
			}
		}
	}
}

interface AddressSearcher {
	suspend fun searchAsync(query: String): Address?

	// The car calendar still resolves addresses synchronously on its worker thread.
	fun search(query: String): Address? = runBlocking { searchAsync(query) }
}

class AndroidGeocoderSearcher internal constructor(private val geocoder: Geocoder,
		private val sdk: Int, private val timeoutMs: Long = LOOKUP_TIMEOUT_MS): AddressSearcher {
	constructor(context: Context): this(Geocoder(context), Build.VERSION.SDK_INT)

	override suspend fun searchAsync(query: String): Address? = searchAll(query, 1).firstOrNull()

	@Suppress("DEPRECATION", "NewApi") // sdk is Build.VERSION.SDK_INT outside tests
	suspend fun searchAll(query: String, limit: Int): List<Address> {
		if (query.isBlank()) return emptyList()
		val addresses = awaitLookup<List<Address>>(timeoutMs) { result ->
			if (sdk >= Build.VERSION_CODES.TIRAMISU) {
				geocoder.getFromLocationName(query, limit, object: Geocoder.GeocodeListener {
					override fun onGeocode(addresses: List<Address>) {
						result.complete(addresses)
					}

					override fun onError(errorMessage: String?) {
						result.complete(emptyList())
					}
				})
			} else {
				result.complete(geocoder.getFromLocationName(query, limit).orEmpty())
			}
		}
		return addresses.orEmpty().filter {
			it.hasLatitude() && it.hasLongitude() && it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0
		}
	}
}

class NavigationParser(val addressSearcher: AddressSearcher, val redirector: URLRedirector) {
	companion object {
		val TAG = "NavigationParser"
		val NUM_MATCHER = Regex("^([0-9]+)\\s+(.*)")
		val LATLNG_LABEL_MATCHER = Regex("""(-?\d+(?:\.\d+)?\s*,\s*-?\d+(?:\.\d+)?)\s*(?:\((.*)\))?""")
		val PLUSCODE_SPLITTER = Regex("^([2-9CFGHJMPQRVWX+]+)([, ](.*))?")
		val PLUSCODE_URL_MATCHER = Regex("^/+([2-9CFGHJMPQRVWX+]+([, ](.*))?)$")
		val GOOGLE_OLC_MATCHER = Regex("^/maps/dir/+([2-9CFGHJMPQRVWX+]+([, ](.*))?)")
		val GOOGLE_Q_MATCHER = Regex("^(.*[&?])?q=([^&]*).*")
		val GOOGLE_QLL_MATCHER = Regex("^(.*[&?])?q=([-0-9.]+,\\s*[-0-9.]+).*")
		val GOOGLE_LL_MATCHER = Regex("^(.*[&?])?ll=([-0-9.]+,\\s*[-0-9.]+).*")
		val GOOGLE_SEARCHPATHLL_MATCHER = Regex("/maps/search/+()([-0-9.]+\\s*,\\s*[-0-9.]+\\s*).*")
		val GOOGLE_PLACEPATHLL_MATCHER = Regex("/maps/place/([^/]*)/+@([-0-9.]+\\s*,\\s*[-0-9.]+\\s*).*")
		val GOOGLE_DIRPATHLL_MATCHER = Regex("/maps/dir/[^/]*/+()([-0-9.]+\\s*,\\s*[-0-9.]+\\s*).*")
		val GOOGLE_DIRPATH_MATCHER = Regex("/maps/dir/[^/]*/+([^/]+).*")
		val GOOGLE_PLACEPATH_MATCHER = Regex("/maps/place/+([^/]+).*")
		val GOOGLE_SEARCHPATH_MATCHER = Regex("/maps/search/+([^/]+).*")
		val GOOGLE_QUERYLL_MATCHER = Regex("^(.*[&?])?(q|query|daddr|destination)=(loc:\\s+)?([-0-9.]+\\s*,\\s*[-0-9.]+\\s*).*")
		val GOOGLE_QUERY_MATCHER = Regex("^(.*[&?])?(q|query|daddr|destination)=([^&]*).*")

		private fun parseCoordinates(value: String): LatLong? {
			val parts = value.split(',', limit = 2)
			val latitude = parts[0].trim().toDoubleOrNull() ?: return null
			val longitude = parts.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return null
			if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
			return LatLong(latitude, longitude)
		}

		fun latlongToAddress(latlong: String, label: String = ""): Address? {
			return parseCoordinates(latlong)?.let { latlongToAddress(it, label) }
		}

		fun latlongToAddress(latlong: LatLong, label: String = ""): Address {
			return Address(Locale.ROOT).apply {
				latitude = latlong.latitude
				longitude = latlong.longitude
				featureName = label
			}
		}

		fun parseUri(url: String): URI {
			try {
				return URI(url)
			} catch (e: URISyntaxException) {
				return URI(URLEncoder.encode(url, "UTF-8"))
			}
		}
	}

	suspend fun parseUrl(url: String?): Address? {
		currentCoroutineContext().ensureActive()
		url ?: return null
		if (url.startsWith("geo:")) return parseGeoUrl(url)
		if (url.startsWith("google.navigation:")) return parseGoogleUri(url)
		val uri = parseUri(url)
		val host = uri.host?.lowercase() ?: return null
		if (uri.scheme !in listOf("https", "http") || uri.rawAuthority != uri.host) return null
		return when {
			host == "waze.com" || host == "www.waze.com" -> parseWazeUrl(uri)
			host == "plus.codes" -> parsePlusUrl(uri)
			host == "goo.gl" || host == "maps.app.goo.gl" || isGoogleMaps(uri) -> parseGoogleUrl(url)
			uri.scheme == "https" -> ProviderLinks.destination(uri)?.let { latlongToAddress(it) }
			else -> null
		}
	}

	private fun isGoogleMaps(uri: URI): Boolean {
		val host = uri.host ?: return false
		if (uri.rawAuthority != host || uri.scheme !in listOf("http", "https")) return false
		return when (val name = host.lowercase()) {
			"ditu.google.cn", "ditu.google.com", "local.google.com", "maps.google.cat", "www.google.cat" -> true
			else -> Regex("""(?:www\.|maps\.)?google\.(?:com|[a-z]{2}|(?:co|com)\.[a-z]{2})""").matches(name)
		}
	}

	private suspend fun searchText(value: String): Address? {
		return addressSearcher.searchAsync(ProviderLinks.searchText(value) ?: return null)
	}

	// Public Waze deep links only. Don't infer destinations from opaque share IDs or favorites.
	private suspend fun parseWazeUrl(uri: URI): Address? {
		if (uri.scheme != "https" || uri.rawUserInfo != null || uri.port != -1 ||
				uri.rawPath !in listOf("/ul", "/ul/")) return null
		val params = mutableMapOf<String, String>()
		for (field in uri.rawQuery?.split('&') ?: return null) {
			val key = URLDecoder.decode(field.substringBefore('='), "UTF-8")
			if (key != "q" && key != "ll") continue
			if (key in params) return null
			params[key] = URLDecoder.decode(field.substringAfter('=', ""), "UTF-8").trim()
		}
		params["ll"]?.let {
			val point = parseCoordinates(it) ?: return null
			if (point.latitude == 0.0 && point.longitude == 0.0) return null
			return latlongToAddress(point)
		}
		val query = params["q"]?.takeIf { it.isNotBlank() } ?: return null
		return searchText(query)
	}

	private suspend fun parseGeoUrl(url: String): Address? {
		val uri = parseUri(url.replace(" ", "%20"))
		if (uri.scheme != "geo" || uri.rawFragment != null) return null
		val data = uri.rawSchemeSpecificPart
		val base = URLDecoder.decode(data.substringBefore('?').substringBefore(';'), "UTF-8").trim()
		if (!LATLNG_LABEL_MATCHER.matches(base)) return null
		val origin = parseCoordinates(base) ?: return null
		val params = ProviderLinks.parameters(if ('?' in data) data.substringAfter('?') else null) ?: return null
		val query = params["q"]
		val queryResult = query?.let { LATLNG_LABEL_MATCHER.matchEntire(it) }
		if (query != null && queryResult == null) return searchText(query)
		val latlong = if (queryResult == null) origin else parseCoordinates(queryResult.groupValues[1]) ?: return null
		if (latlong.latitude == 0.0 && latlong.longitude == 0.0) return null
		val label = queryResult?.groupValues?.getOrNull(2) ?: ""
		return latlongToAddress(latlong, label)
	}

	private suspend fun parsePlusUrl(uri: URI): Address? {
		val matcher = PLUSCODE_URL_MATCHER.matchEntire(uri.path) ?: return null
		return parsePlusCode(matcher.groupValues[1])
	}

	private suspend fun parsePlusCode(plusCode: String): Address? {
		val parsed = PLUSCODE_SPLITTER.matchEntire(plusCode) ?: return null
		val code = parsed.groupValues[1]
		val reference = parsed.groupValues[3]
		var olc = try {
			OpenLocationCode(code)
		} catch (e: IllegalArgumentException) {
			return null
		}
		if (olc.isShort && reference.isNotBlank()) {
			val referenceName = reference.replace('+', ' ').trim()
			val result = searchText(referenceName) ?: return null
			olc = olc.recover(result.latitude, result.longitude)
		} else if (olc.isShort) {
			// can't resolve short code
			return null
		}

		val area = olc.decode()
		return latlongToAddress(LatLong(area.centerLatitude, area.centerLongitude))
	}

	private suspend fun parseGoogleUri(url: String): Address? {
		// https://developers.google.com/maps/documentation/urls/android-intents
		// google.navigation:q=Taronga+Zoo,+Sydney+Australia
		val uri = parseUri(url)
		val data = uri.schemeSpecificPart.replace('+', ' ')
		val googleQLL = GOOGLE_QLL_MATCHER.matchEntire(data)
		if (googleQLL != null) {
			return latlongToAddress(googleQLL.groupValues[2])
		}

		val googleQ = GOOGLE_Q_MATCHER.matchEntire(data)
		if (googleQ != null) {
			val q = googleQ.groupValues[2]
			val result = searchText(q)
			if (result != null) {
				Log.i(TAG, "Parsed $q to $result")
				return result
			}
		}

		return null
	}

	private suspend fun parseGoogleUrl(url: String): Address? {
		val origUri = parseUri(url)
		// try one level of redirect
		val uri = if (origUri.authority == "goo.gl" || origUri.authority == "maps.app.goo.gl") {
			val target = awaitLookup<String?>(LOOKUP_TIMEOUT_MS) { it.complete(redirector.tryRedirect(url)) }
			parseUri(target ?: return null)
		} else { origUri }
		if (!isGoogleMaps(uri)) return null

		val path = uri.path?.replace('+', ' ') ?: ""
		// https://www.google.com/maps/dir/Current+Location/47.5951518,-122.3316393
		// http://maps.google.com/maps/place/<name>/@47.5951518,-122.3316393,15z
		// https://www.google.com/maps/search/47.5951518,-122.3316393
		val googlePathLL = GOOGLE_DIRPATHLL_MATCHER.matchEntire(path) ?: GOOGLE_PLACEPATHLL_MATCHER.matchEntire(path) ?: GOOGLE_SEARCHPATHLL_MATCHER.matchEntire(path)
		if (googlePathLL != null) {
			return latlongToAddress(googlePathLL.groupValues[2], googlePathLL.groupValues[1])
		}
		// https://www.google.com/maps/dir//QJQ5+XX,San%20Francisco
		val googleOlc = GOOGLE_OLC_MATCHER.matchEntire(uri.path ?: "")
		if (googleOlc != null) {
			return parsePlusCode(googleOlc.groupValues[1])
		}

		// https://www.google.com/maps/search/1970+Naglee+Ave+San+Jose,+CA
		// https://www.google.com/maps/dir/Current+Location/1970+Naglee+Ave+San+Jose,+CA
		val googlePath = GOOGLE_DIRPATH_MATCHER.matchEntire(path) ?:GOOGLE_PLACEPATH_MATCHER.matchEntire(path) ?: GOOGLE_SEARCHPATH_MATCHER.matchEntire(path)
		if (googlePath != null) {
			val result = searchText(googlePath.groupValues[1])
			if (result != null) {
				Log.i(TAG, "Parsed ${googlePath.groupValues[1]} to $result")
				return result
			}
		}

		val query = uri.query?.replace('+', ' ') ?: ""

		// https://developers.google.com/maps/documentation/urls/get-started
		// https://www.google.com/maps/search/?api=1&query=47.5951518,-122.3316393
		// https://www.google.com/maps/dir/?api=1&destination=47.5951518,-122.3316393
		val googleQueryLL = GOOGLE_QUERYLL_MATCHER.matchEntire(query)
		val googleQuery = GOOGLE_QUERY_MATCHER.matchEntire(query)
		if (googleQueryLL != null) {
			return latlongToAddress(googleQueryLL.groupValues[4], "")
		}

		// some urls can include an &ll parameter, use that instead of conducting a search
		// http://maps.google.com/maps?q=1970+Naglee+Ave+San+Jose,+CA+95126&ie=UTF8&hl=en&hq=&hnear=1970+Naglee+Ave,+San+Jose,+Santa+Clara,+California+95126&ll=37.335378,-121.931098&spn=0,359.967062&z=16&layer=c&cbll=37.328304,-121.931342&panoid=kfyFC9pOgbTvYFIkHYnsMQ&cbp=12,193.03,,0,2.36
		// http://maps.google.com/maps?q=loc:47.5951518,-122.3316393&z=15
		val googleLL = GOOGLE_LL_MATCHER.matchEntire(query)
		if (googleLL != null) {
			return latlongToAddress(googleLL.groupValues[2], googleQuery?.groupValues?.getOrNull(3) ?: "")
		}

		// https://developers.google.com/maps/documentation/urls/get-started
		// https://www.google.com/maps/search/?api=1&query=pizza+seattle+wa
		// https://www.google.com/maps/dir/?api=1&destination=pizza+seattle+wa
		if (googleQuery != null) {
			val result = searchText(googleQuery.groupValues[3])
			if (result != null) {
				Log.i(TAG, "Parsed ${googleQuery.groupValues[3]} to $result")
				return result
			}
		}

		return null
	}
}

class URLRedirector {
	fun tryRedirect(url: String): String? {
		val connection = URL(url).openConnection() as? HttpURLConnection ?: return null
		return try {
			connection.connectTimeout = LOOKUP_TIMEOUT_MS.toInt()
			connection.readTimeout = LOOKUP_TIMEOUT_MS.toInt()
			connection.instanceFollowRedirects = false
			connection.getHeaderField("Location")
		} finally {
			connection.disconnect()
		}
	}
}