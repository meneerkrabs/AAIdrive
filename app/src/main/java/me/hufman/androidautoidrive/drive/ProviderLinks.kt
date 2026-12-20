package me.hufman.androidautoidrive.drive

import java.net.URI
import java.net.URLDecoder

internal object ProviderLinks {
	private val pair = Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")
	private val coordinateLike = Regex("""(?i)^(?:[-+.\d][-.+\de]*|[+-]?(?:NaN|Infinity))?\s*[,;]""")
	private val link = Regex("""(?i)(?:\b[a-z][a-z0-9+.-]*(?::|%3a)|//|\bwww\.|\b[a-z0-9-]+(?:\.[a-z0-9-]+)*\.[a-z]{2,}(?:/|\?|$))""")

	fun coordinates(value: String): String? {
		val (lat, lon) = pair.matchEntire(value)?.destructured ?: return null
		val latitude = lat.toDouble()
		val longitude = lon.toDouble()
		if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
		if (latitude == 0.0 && longitude == 0.0) return null
		return value
	}

	// Never forward a pasted link or a failed coordinate parse as an address.
	fun searchText(value: String): String? = value.trim().takeIf {
		it.isNotEmpty() && !link.containsMatchIn(it) && !coordinateLike.containsMatchIn(it) &&
				it.none { c -> c.isISOControl() || c == '\uFFFD' }
	}

	fun parameters(raw: String?): Map<String, String>? {
		if (raw == null) return emptyMap()
		val result = mutableMapOf<String, String>()
		for (field in raw.split('&')) {
			val key = URLDecoder.decode(field.substringBefore('='), "UTF-8")
			if (key.isEmpty() || key in result) return null
			result[key] = URLDecoder.decode(field.substringAfter('=', ""), "UTF-8")
		}
		return result
	}

	// Called only for validated HTTPS authorities. Fragments and map= describe the camera.
	fun destination(uri: URI): String? {
		val params = parameters(uri.rawQuery) ?: return null
		val path = uri.rawPath.removeSuffix("/")
		return when (uri.host.lowercase()) {
			"openstreetmap.org", "www.openstreetmap.org" -> {
				if (path != "" || params.keys.any { it !in setOf("mlat", "mlon", "zoom", "layers") }) return null
				coordinates("${params["mlat"]},${params["mlon"]}")
			}
			"osmand.net", "www.osmand.net" -> {
				if (path != "/map" || params.keys.any { it !in setOf("start", "finish", "pin", "profile") }) return null
				if ("start" in params && "finish" !in params) return null
				for (key in listOf("start", "pin")) params[key]?.let { coordinates(it) ?: return null }
				// A route can also show an unrelated pin. Only finish identifies its destination.
				coordinates(params["finish"] ?: params["pin"] ?: return null)
			}
			"share.here.com", "wego.here.com" -> {
				val wego = uri.host.equals("wego.here.com", true)
				if (params.keys.any { it !in setOf("destination", "map", "m", "z", "t", "lang") }) return null
				params["destination"]?.let {
					if (!wego || path !in listOf("", "/directions", "/directions/drive")) return null
					return coordinates(it)
				}
				val parts = path.removePrefix("/").split('/')
				val stops = when (parts.first()) {
					"l" -> return if (parts.size == 2) waypoint(parts[1]) else null
					"r", "g" -> parts.drop(1)
					"directions" -> if (wego && parts.getOrNull(1) == "drive") parts.drop(2) else return null
					else -> return null
				}
				if (stops.size < 2) return null
				for ((index, stop) in stops.dropLast(1).withIndex()) {
					if (index == 0 && stop == "mylocation") continue
					waypoint(stop) ?: return null
				}
				waypoint(stops.last())
			}
			else -> null
		}
	}

	private fun waypoint(raw: String): String? {
		val fields = URLDecoder.decode(raw, "UTF-8").split(',')
		if (fields.size !in 2..3) return null
		if (fields.size == 3 && (fields[2].none { it.isLetter() } || '/' in fields[2])) return null
		return coordinates("${fields[0]},${fields[1]}")
	}
}
