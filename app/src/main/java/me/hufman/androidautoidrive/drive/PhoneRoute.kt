package me.hufman.androidautoidrive.drive

import java.net.URLEncoder

object PhoneRoute {
	fun maps(query: String): String? = query.trim().takeIf { it.isNotEmpty() }?.let {
		"google.navigation:q=${URLEncoder.encode(it, "UTF-8")}&mode=d"
	}

	private fun coordinates(text: String): String? {
		val parts = text.split(',').map { it.trim() }
		if (parts.size != 2 || parts[0].toDoubleOrNull()?.let { it in -90.0..90.0 } != true ||
			parts[1].toDoubleOrNull()?.let { it in -180.0..180.0 } != true) return null
		return parts.joinToString(",")
	}
	private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

	fun waze(query: String): String? = query.trim().takeIf { it.isNotEmpty() }?.let {
		val ll = coordinates(it)
		val target = if (ll == null) "q=${encode(it)}" else "ll=${encode(ll)}"
		"https://waze.com/ul?$target&navigate=yes"
	}

	fun flitsmeister(query: String): String? = query.trim().takeIf { it.isNotEmpty() }?.let {
		val ll = coordinates(it)
		"geo:${ll ?: "0,0"}?q=${encode(ll ?: it)}"
	}
}
