package me.hufman.androidautoidrive.road

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.hufman.androidautoidrive.drive.RoutePoint
import java.io.IOException
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.math.*

object RoadRouter {
	private const val MAX_BYTES = 5 * 1024 * 1024
	private const val MAX_METERS = 10_000_000.0
	private const val MAX_SECONDS = 14 * 86400.0
	private const val MAX_SNAP = 500.0
	private val gate = Mutex()
	private var lastRequest: Long? = null

	suspend fun route(start: RoutePoint, end: RoutePoint, baseUrl: String): RoadTrip = withContext(Dispatchers.IO) {
		parse(request(requestUrl(start, end, baseUrl)), start, end)
	}

	suspend fun routes(start: RoutePoint, end: RoutePoint, baseUrl: String): List<RoadTrip> = withContext(Dispatchers.IO) {
		parseRoutes(request(alternativesUrl(start, end, baseUrl)), start, end)
	}

	internal fun alternativesUrl(start: RoutePoint, end: RoutePoint, baseUrl: String): URL =
			URL("${requestUrl(start, end, baseUrl)}&alternatives=true")

	private suspend fun request(url: URL): String = coroutineScope {
		val json = gate.withLock {
			lastRequest?.let {
				val remaining = 1_000_000_000L - (System.nanoTime() - it)
				if (remaining > 0) delay((remaining + 999_999) / 1_000_000)
			}
			ensureActive()
			lastRequest = System.nanoTime()
			try {
				withTimeout(30000) { fetch(url) }
			} catch (e: Exception) {
				ensureActive()
				throw IOException("Routing request failed")
			}
		}
		ensureActive()
		json
	}

	internal fun requestUrl(start: RoutePoint, end: RoutePoint, baseUrl: String): URL {
		require(start.valid() && end.valid())
		val base = try { URI(baseUrl) } catch (_: Exception) { throw IllegalArgumentException("Invalid routing URL") }
		require(base.scheme.equals("https", true) && !base.host.isNullOrEmpty() && base.rawUserInfo == null &&
				base.rawQuery == null && base.rawFragment == null && (base.port == -1 || base.port in 1..65535))
		val points = "${start.lon},${start.lat};${end.lon},${end.lat}"
		return URL("${baseUrl.trimEnd('/')}/route/v1/driving/$points?steps=true&overview=false&geometries=geojson")
	}

	private suspend fun fetch(url: URL): String = coroutineScope {
		val connection = url.openConnection() as HttpsURLConnection
		// Disconnect on another IO worker even when this one is blocked in read().
		val closer = launch(start = CoroutineStart.UNDISPATCHED) {
			try { awaitCancellation() } finally { connection.disconnect() }
		}
		try {
			connection.instanceFollowRedirects = false
			connection.useCaches = false
			connection.connectTimeout = 10000
			connection.readTimeout = 15000
			connection.setRequestProperty("User-Agent", "AAIdrivePlus/1.7 (+https://github.com/meneerkrabs/AAIdrive)")
			ensureActive()
			require(connection.responseCode == 200 && connection.contentLength <= MAX_BYTES)
			connection.inputStream.use { input ->
				val bytes = ByteArray(MAX_BYTES + 1)
				var size = 0
				while (true) {
					ensureActive()
					val count = input.read(bytes, size, bytes.size - size)
					if (count < 0) break
					size += count
					require(size <= MAX_BYTES)
				}
				bytes.decodeToString(0, size, throwOnInvalidSequence = true)
			}
		} finally {
			closer.cancelAndJoin()
		}
	}

	internal fun parse(json: String, start: RoutePoint, end: RoutePoint): RoadTrip =
			parse(json).also { it.checkEndpoints(start, end) }

	internal fun parseRoutes(json: String, start: RoutePoint, end: RoutePoint): List<RoadTrip> =
			decode(json, alternatives = true).onEach { it.checkEndpoints(start, end) }

	private fun RoadTrip.checkEndpoints(start: RoutePoint, end: RoutePoint) {
		require(start.valid() && end.valid() && distance(start, path.first()) <= MAX_SNAP &&
				distance(end, path.last()) <= MAX_SNAP)
	}

	fun parse(json: String): RoadTrip = decode(json, alternatives = false).single()

	private fun decode(json: String, alternatives: Boolean): List<RoadTrip> {
		require(json.length <= MAX_BYTES && json.toByteArray().size <= MAX_BYTES)
		try {
			return JsonReader(json.reader()).use { reader ->
				var ok = false
				val trips = ArrayList<RoadTrip>(3)
				var waypoints: Pair<RoutePoint, RoutePoint>? = null
				reader.fields { key ->
					when (key) {
						"code" -> ok = text() == "Ok"
						"routes" -> {
							beginArray()
							trips.add(readRoute())
							if (alternatives) {
								val paths = hashSetOf(trips.first().geometryKey())
								while (hasNext() && trips.size < 3) {
									val trip = readRoute()
									if (paths.add(trip.geometryKey())) trips.add(trip)
								}
								while (hasNext()) skipValue()
							}
							endArray()
						}
						"waypoints" -> {
							beginArray()
							waypoints = waypoint() to waypoint()
							endArray()
						}
						else -> skipValue()
					}
				}
				require(ok && trips.isNotEmpty() && reader.peek() == JsonToken.END_DOCUMENT)
				waypoints?.let { (a, b) ->
					for (trip in trips) require(distance(a, trip.path.first()) <= 2 && distance(b, trip.path.last()) <= 2)
				}
				trips
			}
		} catch (_: Exception) {
			throw IllegalArgumentException("Invalid routing response")
		}
	}

	private fun JsonReader.waypoint(): RoutePoint {
		var location: RoutePoint? = null
		fields {
			when (it) {
				"location" -> location = point()
				"distance" -> require(number() in 0.0..MAX_SNAP)
				else -> skipValue()
			}
		}
		return requireNotNull(location)
	}

	// The requested route has exactly one OSRM leg, containing many guidance legs.
	private fun JsonReader.readRoute(): RoadTrip {
		var trip: RoadTrip? = null
		fields { key ->
			when (key) {
				"legs" -> {
					beginArray()
					fields { if (it == "steps") trip = steps() else metricOrSkip(it) }
					endArray()
				}
				else -> metricOrSkip(key)
			}
		}
		return requireNotNull(trip)
	}

	private fun JsonReader.metricOrSkip(key: String) {
		when (key) {
			"distance" -> require(number() in 0.0..MAX_METERS)
			"duration" -> require(number() in 0.0..MAX_SECONDS)
			else -> skipValue()
		}
	}

	// Flattened legs can repeat the point shared by two steps.
	private fun RoadTrip.geometryKey() = path.filterIndexed { i, point -> i == 0 || point != path[i - 1] }

	private class Step {
		val path = ArrayList<RoutePoint>()
		var meters = Double.NaN
		var seconds = Double.NaN
		var kind = ""
		var modifier = ""
		var name = ""
		var ref = ""
		var exit: Int? = null
		var location: RoutePoint? = null
		var junction: RoutePoint? = null
		var lanes: List<Boolean> = emptyList()
	}

	// OSRM puts the maneuver first. Never borrow lanes from a later crossing on the same road.
	private fun JsonReader.intersections(step: Step) {
		if (peek() != JsonToken.BEGIN_ARRAY) return skipValue()
		beginArray()
		var count = 0
		while (hasNext()) {
			if (++count > 128 || peek() != JsonToken.BEGIN_OBJECT) {
				step.lanes = emptyList()
				skipValue()
				continue
			}
			var location: RoutePoint? = null
			fields {
				when {
					it == "location" && peek() == JsonToken.BEGIN_ARRAY -> location = optionalJunction()
					it == "lanes" && count == 1 && peek() == JsonToken.BEGIN_ARRAY -> step.lanes = lanes()
					else -> skipValue()
				}
			}
			if (count == 1) step.junction = location
			else if (location == null || location == step.junction) step.lanes = emptyList()
		}
		endArray()
	}

	private fun JsonReader.optionalJunction(): RoutePoint? {
		beginArray()
		val lon = if (peek() == JsonToken.NUMBER) nextString().toDoubleOrNull() else null
		val lat = if (peek() == JsonToken.NUMBER) nextString().toDoubleOrNull() else null
		val complete = !hasNext()
		while (hasNext()) skipValue()
		endArray()
		return if (lon != null && lat != null && complete) RoutePoint(lat, lon).takeIf { it.valid() } else null
	}

	private fun JsonReader.lanes(): List<Boolean> {
		val row = ArrayList<Boolean>()
		var complete = true
		beginArray()
		while (hasNext()) {
			if (!complete || row.size >= 16 || peek() != JsonToken.BEGIN_OBJECT) {
				complete = false
				skipValue()
				continue
			}
			var valid: Boolean? = null
			fields {
				if (it == "valid" && peek() == JsonToken.BOOLEAN) valid = nextBoolean() else skipValue()
			}
			// Dropping just one invalid entry would shift the positions of the other lanes.
			complete = valid != null
			row.add(valid == true)
		}
		endArray()
		return if (complete && true in row) row else emptyList()
	}

	private fun JsonReader.steps(): RoadTrip {
		val legs = ArrayList<RoadLeg>()
		var pending: Step? = null
		var arrived = false
		var meters = 0.0
		var seconds = 0.0
		var geometry = 0.0
		var count = 0
		beginArray()
		while (hasNext()) {
			require(!arrived && ++count <= 20000)
			val step = step()
			require((step.kind == "depart") == (count == 1))
			arrived = step.kind == "arrive"
			val previous = pending
			val at = previous?.path?.last() ?: step.path.firstOrNull()
			if (at != null) {
				step.location?.let { require(distance(at, it) <= 2) }
				step.path.firstOrNull()?.let { require(distance(at, it) <= 2) }
			}
			if (step.path.size < 2) {
				require(step.meters == 0.0 && step.seconds == 0.0)
				if (!arrived) continue
			} else {
				require(!arrived && step.meters > 0)
				meters += step.meters
				seconds += step.seconds
				var length = 0.0
				for (i in 1 until step.path.size) length += distance(step.path[i - 1], step.path[i])
				// Allow rounding and simplified geometry, but not jumps unrelated to the travel metrics.
				require(length > 0 && abs(length - step.meters) <= max(25.0, step.meters * 0.5))
				geometry += length
				require(meters <= MAX_METERS && seconds <= MAX_SECONDS && geometry <= MAX_METERS)
			}
			// A step describes travel AFTER its maneuver. Keep travel until the next real maneuver.
			if (previous != null) {
				val lanes = if (!arrived && step.location != null && step.location == step.junction) step.lanes else emptyList()
				legs.add(RoadLeg(previous.path, previous.meters, previous.seconds, step.kind,
						step.modifier, step.name.ifBlank { step.ref }, step.exit, lanes))
			}
			pending = step
		}
		endArray()
		require(arrived && legs.isNotEmpty())
		return RoadTrip(legs)
	}

	private fun JsonReader.step(): Step {
		val step = Step()
		fields { key ->
			when (key) {
				"distance" -> step.meters = number()
				"duration" -> step.seconds = number()
				"name" -> step.name = text()
				"ref" -> step.ref = text()
				"intersections" -> intersections(step)
				"maneuver" -> fields {
					when (it) {
						"location" -> step.location = point()
						"type" -> step.kind = text()
						"modifier" -> step.modifier = text()
						"exit" -> step.exit = number().also { n -> require(n in 1.0..100.0 && n == floor(n)) }.toInt()
						else -> skipValue()
					}
				}
				"geometry" -> fields {
					when (it) {
						"type" -> require(text() == "LineString")
						"coordinates" -> {
							beginArray()
							while (hasNext()) {
								val p = point()
								if (step.path.lastOrNull() != p) step.path.add(p)
							}
							endArray()
						}
						else -> skipValue()
					}
				}
				else -> skipValue()
			}
		}
		require(step.kind.isNotBlank() && step.meters in 0.0..MAX_METERS && step.seconds in 0.0..MAX_SECONDS)
		return step
	}

	private inline fun JsonReader.fields(read: JsonReader.(String) -> Unit) {
		beginObject()
		val keys = HashSet<String>()
		while (hasNext()) {
			val key = nextName()
			require(keys.add(key))
			read(key)
		}
		endObject()
	}

	private fun JsonReader.text(): String {
		require(peek() == JsonToken.STRING)
		return nextString().trim()
	}

	private fun JsonReader.number(): Double {
		require(peek() == JsonToken.NUMBER)
		return nextDouble().also { require(it.isFinite()) }
	}

	private fun JsonReader.point(): RoutePoint {
		beginArray()
		val lon = number()
		val lat = number()
		endArray()
		return RoutePoint(lat, lon).also { require(it.valid()) }
	}

	private fun distance(a: RoutePoint, b: RoutePoint): Double {
		val dy = sin(Math.toRadians(b.lat - a.lat) / 2)
		val dx = sin(Math.toRadians(b.lon - a.lon) / 2)
		val h = dy * dy + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * dx * dx
		return 12_742_000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
	}
}