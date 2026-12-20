package me.hufman.androidautoidrive.road

import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.hufman.androidautoidrive.drive.RoutePoint
import org.xml.sax.InputSource
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URL
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import javax.xml.parsers.SAXParserFactory
import kotlin.math.*

internal object RoadTraffic {
	private const val ENDPOINT = "https://opendata.ndw.nu/actueel_beeld.xml.gz"
	private const val COMPRESSED = 6 * 1024 * 1024
	private const val EXPANDED = 48 * 1024 * 1024
	private val gate = Mutex()
	private var attempted: Long? = null
	private var cached: Snapshot? = null

	suspend fun snapshot(point: RoutePoint): Snapshot? {
		if (!inNetherlands(point)) return null
		return withContext(Dispatchers.IO) {
			gate.withLock {
				val now = System.nanoTime()
				val last = attempted
				if (last == null || now - last >= 120_000_000_000L) {
					attempted = now
					try {
						withTimeoutOrNull(25000) { download() }?.let { cached = it }
					} catch (_: Exception) {
						ensureActive() // A previous publication remains usable only while fresh.
					}
				}
				cached
			}
		}
	}

	// The feed runs alongside OSRM. A slow feed may improve the ETA later, never block guidance.
	suspend fun choose(trips: List<RoadTrip>, pending: Deferred<Snapshot?>, waitMs: Long = 2500,
	                   clock: () -> Long = System::currentTimeMillis): List<TrafficPlan> {
		val data = withTimeoutOrNull(waitMs) { pending.await() }
		return withContext(Dispatchers.Default) {
			data?.plans(trips, clock()) ?: trips.map { TrafficPlan(it, null, emptyList()) }
		}
	}

	private suspend fun download(): Snapshot = coroutineScope {
		val connection = URL(ENDPOINT).openConnection() as HttpsURLConnection
		val closer = launch(start = CoroutineStart.UNDISPATCHED) {
			try { awaitCancellation() } finally { connection.disconnect() }
		}
		try {
			connection.instanceFollowRedirects = false
			connection.useCaches = false
			connection.connectTimeout = 8000
			connection.readTimeout = 10000
			connection.requestMethod = "GET"
			connection.setRequestProperty("Accept-Encoding", "identity")
			require(connection.responseCode == 200 && connection.contentLength <= COMPRESSED)
			connection.inputStream.use { parse(it) { ensureActive() } }
		} finally {
			closer.cancelAndJoin()
		}
	}

	private fun eligible(trip: RoadTrip, p: RoadProgress) = !p.offRoute && !p.reroute && !p.arrived &&
			p.leg in trip.legs.indices && inNetherlands(p.snapped)

	// Inset mainland outline, not the rectangular bounds (which include Antwerp and the Ruhr).
	// Prefer missing coverage on islands and near borders to querying from abroad.
	private val outline = listOf(
		51.47 to 3.55, 51.47 to 4.20, 51.55 to 4.35, 51.51 to 4.85, 51.49 to 5.08,
		51.30 to 5.34, 51.32 to 5.65, 51.20 to 5.78, 51.10 to 5.86, 51.01 to 5.82,
		50.88 to 5.71, 50.81 to 5.77, 50.83 to 5.96, 50.91 to 6.00, 51.04 to 5.86,
		51.14 to 5.94, 51.32 to 6.12, 51.57 to 6.04, 51.74 to 5.91, 51.82 to 5.89,
		51.90 to 6.05, 51.90 to 6.41, 52.00 to 6.68, 52.17 to 6.81, 52.34 to 6.91,
		52.43 to 6.68, 52.49 to 6.65, 52.54 to 6.68, 52.68 to 6.86, 52.87 to 7.01,
		53.20 to 7.06, 53.42 to 6.57, 53.33 to 5.96, 53.17 to 5.43, 52.95 to 4.75,
		52.48 to 4.59, 52.10 to 4.29, 51.94 to 4.08, 51.76 to 3.90, 51.60 to 3.61)

	internal fun inNetherlands(p: RoutePoint): Boolean {
		var inside = false
		var a = outline.last()
		for (b in outline) {
			if ((a.first > p.lat) != (b.first > p.lat) &&
					p.lon < a.second + (p.lat - a.first) * (b.second - a.second) / (b.first - a.first)) inside = !inside
			a = b
		}
		return inside
	}

	internal data class Report(val start: Long, val end: Long, val risk: Boolean, val nl: String,
	                           val en: String, val minutes: Int?) {
		fun line(dutch: Boolean): String {
			val label = if (dutch) "In de buurt: $nl" else "Nearby: $en"
			if (risk || minutes == null) return label
			return label + if (dutch) " · $minutes min gemeld" else " · $minutes min reported"
		}
	}

	// Cache only public data. A new route or position always gets a fresh spatial match.
	internal class Snapshot {
		internal val lines = ArrayList<TrafficLine>()

		fun plan(trip: RoadTrip, now: Long): TrafficPlan {
			val stamp = published
			val delays = if (stamp != null && stamp in now - 600000L..now + 60000L)
				TrafficMatch.delays(trip, lines.filter { it.start <= stamp + 600000L && now < it.end }) else emptyList()
			return TrafficPlan(trip, stamp, delays)
		}

		fun plans(trips: List<RoadTrip>, now: Long) = TrafficPlan.rank(trips.map { plan(it, now) }, now)
		internal var published: Long? = null
		private val cells = HashMap<Int, MutableList<Pair<RoutePoint, Report>>>()
		private var count = 0
		private fun cell(degrees: Double) = floor(degrees * 100).toInt()
		private fun key(x: Int, y: Int) = x * 10000 + y

		internal fun add(point: RoutePoint, report: Report) {
			require(++count <= 200000)
			cells.getOrPut(key(cell(point.lon), cell(point.lat))) { ArrayList() }.add(point to report)
		}

		fun summary(trip: RoadTrip, progress: RoadProgress, dutch: Boolean, now: Long): String {
			val time = published ?: return ""
			if (now - time !in -60000L..600000L || !eligible(trip, progress)) return ""
			var best: Report? = null
			var nearest = Double.POSITIVE_INFINITY
			var ahead = 0.0
			for (i in progress.leg until trip.legs.size) {
				val leg = trip.legs[i]
				val path = leg.path
				// RoadTracker scales geometry to the maneuver's reported distance.
				var skip = if (i == progress.leg && leg.meters > 0) {
					val length = (1 until path.size).sumOf { distance(path[it - 1], path[it]) }
					length * (1 - progress.nextMeters / leg.meters).coerceIn(0.0, 1.0)
				} else 0.0
				for (j in 1 until path.size) {
					if (ahead >= 15000) return best?.line(dutch).orEmpty()
					val b = path[j]
					val length = distance(path[j - 1], b)
					if (skip >= length) { skip -= length; continue }
					val a = if (i == progress.leg && ahead == 0.0) progress.snapped else path[j - 1]
					skip = 0.0
					val scale = longitudeScale(a, b)
					val dx = (b.lon - a.lon) * scale
					val dy = (b.lat - a.lat) * 111195
					val size = hypot(dx, dy)
					if (size < 0.01) continue
					val fraction = min(1.0, (15000 - ahead) / size)
					val x = cell(a.lon + fraction * (b.lon - a.lon))
					val y = cell(a.lat + fraction * (b.lat - a.lat))
					for (cx in min(cell(a.lon), x) - 1..max(cell(a.lon), x) + 1) {
						for (cy in min(cell(a.lat), y) - 1..max(cell(a.lat), y) + 1) {
							for ((p, report) in cells[key(cx, cy)] ?: continue) {
								if (now < report.start || now >= report.end || (report.risk && best?.risk == false)) continue
								val px = (p.lon - a.lon) * scale
								val py = (p.lat - a.lat) * 111195
								val along = (px * dx + py * dy) / size
								if (along !in 0.0..size * fraction || abs(px * dy - py * dx) > 120 * size) continue
								if (ahead + along < nearest || report.risk != best?.risk) {
									best = report
									nearest = ahead + along
								}
							}
						}
					}
					ahead += size
				}
			}
			return best?.line(dutch).orEmpty()
		}

		private fun longitudeScale(a: RoutePoint, b: RoutePoint) = 111195 * cos(Math.toRadians((a.lat + b.lat) / 2))
		private fun distance(a: RoutePoint, b: RoutePoint) = hypot((b.lon - a.lon) * longitudeScale(a, b), (b.lat - a.lat) * 111195)
	}

	internal fun parse(input: InputStream, compressedLimit: Int = COMPRESSED, expandedLimit: Int = EXPANDED,
	                   checkActive: () -> Unit = {}): Snapshot {
		val handler = NdwHandler()
		val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
		GZIPInputStream(Limited(input, compressedLimit), 16384).use { gzip ->
			val xml = Limited(gzip, expandedLimit, checkActive)
			parser.parse(InputSource(InputStreamReader(xml, Charsets.UTF_8.newDecoder())), handler)
		}
		return handler.snapshot
	}

	// Force UTF-8 above and reject DTDs before the parser sees them, including across reads.
	// Android's SAX implementation does not consistently support disallow-doctype-decl.
	private class Limited(val source: InputStream, var left: Int, val xmlCheck: (() -> Unit)? = null) : InputStream() {
		private val single = ByteArray(1)
		private var matched = 0
		override fun read() = if (read(single, 0, 1) < 0) -1 else single[0].toInt() and 255
		override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
			xmlCheck?.invoke()
			val n = source.read(buffer, offset, min(length, left + 1))
			require(n <= left)
			if (n < 0) return n
			left -= n
			if (xmlCheck != null) {
				val token = "<!DOCTYPE"
				for (i in offset until offset + n) {
					val c = buffer[i].toInt()
					matched = if (c == token[matched].code) matched + 1 else if (c == '<'.code) 1 else 0
					require(matched < token.length)
				}
			}
			return n
		}
	}
}