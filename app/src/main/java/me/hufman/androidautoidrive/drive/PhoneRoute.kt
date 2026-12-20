package me.hufman.androidautoidrive.drive

import java.net.URLEncoder

object PhoneRoute {
	const val HERE_PACKAGE = "com.here.app.maps"
	const val OSMAND_PACKAGE = "net.osmand"
	const val OSMAND_PLUS_PACKAGE = "net.osmand.plus"

	private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
	private fun geoSearch(text: String) = "geo:0,0?q=${encode(text)}"

	private fun route(query: String, search: (String) -> String = ::geoSearch, point: (String) -> String): String? {
		val value = query.trim()
		val coordinates = ProviderLinks.coordinates(value.split(',').joinToString(",") { it.trim() })
		return if (coordinates != null) point(coordinates) else ProviderLinks.searchText(value)?.let(search)
	}

	fun here(query: String) = route(query) { "https://share.here.com/r/mylocation/$it?m=d" }

	fun osmand(query: String) = route(query) { "https://osmand.net/map/?finish=$it&profile=car" }

	fun openStreetMap(query: String) = route(query, { "https://www.openstreetmap.org/search?query=${encode(it)}" }) {
		val (lat, lon) = it.split(',')
		"https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon"
	}

	fun maps(query: String): String? {
		fun navigation(text: String) = "google.navigation:q=${URLEncoder.encode(text, "UTF-8")}&mode=d"
		return route(query, ::navigation, ::navigation)
	}

	fun waze(query: String) = route(query, { "https://waze.com/ul?q=${encode(it)}&navigate=yes" }) {
		"https://waze.com/ul?ll=${encode(it)}&navigate=yes"
	}

	fun flitsmeister(query: String) = route(query) { "geo:$it?q=${encode(it)}" }
}
