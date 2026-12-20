package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Streaming subset of NDW DATEX III. Unsupported schedules and record types fail closed. */
internal class NdwHandler : DefaultHandler() {
	val snapshot = RoadTraffic.Snapshot()
	private val path = ArrayList<String>()
	private val text = StringBuilder()
	private var record: Record? = null
	private var publicationSeen = false
	private val date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).apply { isLenient = false }
	private val timestamp = Regex("""(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d{1,9}))?(Z|[+-]\d\d:\d\d)""")
	private val spaces = Regex("""\s+""")

	private fun time(value: String): Long? {
		val match = timestamp.matchEntire(value) ?: return null
		val (base, fraction, zone) = match.destructured
		val offset = if (zone == "Z") "+0000" else zone.replace(":", "")
		return runCatching { date.parse("$base.${fraction.take(3).padEnd(3, '0')}$offset")?.time }.getOrNull()
	}

	override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("External entity")

	override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
		require(path.size < 64)
		path.add(localName)
		text.setLength(0)
		if (localName == "situationRecord") {
			require(record == null)
			val type = attributes.getValue("http://www.w3.org/2001/XMLSchema-instance", "type").orEmpty().substringAfterLast(':')
			record = Record(type, attributes.getValue("id").orEmpty())
		}
		record?.apply {
			when (localName) {
				"pointCoordinates" -> { latitude = null; longitude = null }
				"validPeriod" -> if (++periods > 1) invalid = true
				"exceptionPeriod", "recurringDayWeekMonthPeriod", "recurringTimePeriod", "recurringSpecialDay" -> invalid = true
				"gmlLineString" -> if (attributes.getValue("srsName")?.let { it != "WGS 84" } == true) invalid = true
			}
		}
	}

	override fun characters(ch: CharArray, start: Int, length: Int) {
		require(text.length + length <= 256 * 1024)
		text.append(ch, start, length)
	}

	override fun endElement(uri: String, localName: String, qName: String) {
		path.removeAt(path.lastIndex)
		val value = text.toString().trim()
		text.setLength(0)
		val current = record
		if (current == null) {
			if (localName == "publicationTime") {
				require(!publicationSeen)
				publicationSeen = true
				snapshot.published = time(value)
			}
		} else if (localName == "situationRecord") {
			current.finish()
			record = null
		} else if (!current.invalid) current.field(localName, value)
	}

	private inner class Record(val type: String, val id: String) {
		var invalid = id.isBlank()
		var periods = 0
		var latitude: Double? = null
		var longitude: Double? = null
		private val points = ArrayList<RoutePoint>()
		private val line = ArrayList<RoutePoint>()
		private var directed = true
		private var lineCount = 0
		private val fields = HashMap<String, String>()

		fun field(name: String, value: String) {
			val parent = path.lastOrNull()
			val accepted = when (name) {
				"probabilityOfOccurrence", "abnormalTrafficType" -> parent == "situationRecord"
				"validityStatus" -> parent == "validity"
				"overallStartTime", "overallEndTime" -> parent == "validityTimeSpecification"
				"startOfPeriod", "endOfPeriod" -> parent == "validPeriod"
				"delayTimeValue" -> parent == "delays" && "impact" in path
				else -> false
			}
			if (accepted && fields.put(name, value) != null) invalid = true
			if ("locationReference" !in path) return
			when (name) {
				"latitude" -> if (parent == "pointCoordinates") latitude = value.toDoubleOrNull()
				"longitude" -> if (parent == "pointCoordinates") longitude = value.toDoubleOrNull()
				"pointCoordinates" -> add(latitude, longitude)
				"alertCAffectedDirection" -> if (value != "aligned") directed = false
				"posList" -> {
					if (parent != "gmlLineString" || ++lineCount > 1) directed = false
					val coordinates = value.split(spaces, limit = 16385)
					if (coordinates.size !in 4..16384 || coordinates.size % 2 != 0) { invalid = true; return }
					// Do not connect separate posLists or individual point locations.
					var previous: RoutePoint? = null
					for (i in coordinates.indices step 2) {
						add(coordinates[i].toDoubleOrNull(), coordinates[i + 1].toDoubleOrNull())
						if (invalid) return
						val current = points.last()
						if (directed) line.add(current)
						previous?.let { sample(it, current) }
						previous = current
					}
				}
			}
		}

		private fun sample(a: RoutePoint, b: RoutePoint) {
			val steps = kotlin.math.ceil(kotlin.math.hypot((b.lat - a.lat) * 111200, (b.lon - a.lon) * 71000) / 100).toInt()
			for (i in 1 until steps) {
				if (invalid) return
				add(a.lat + (b.lat - a.lat) * i / steps, a.lon + (b.lon - a.lon) * i / steps)
			}
		}

		private fun add(lat: Double?, lon: Double?) {
			if (lat == null || lon == null || lat !in 50.7..53.6 || lon !in 3.2..7.3 || points.size >= 8192) invalid = true
			else points.add(RoutePoint(lat, lon))
		}

		fun finish() {
			if (invalid || points.isEmpty()) return
			if (fields["validityStatus"] !in setOf("active", "definedByValidityTimeSpec")) return
			var start = time(fields["overallStartTime"] ?: return) ?: return
			var end = fields["overallEndTime"]?.let { time(it) ?: return } ?: Long.MAX_VALUE
			if (periods == 1) {
				start = maxOf(start, time(fields["startOfPeriod"] ?: return) ?: return)
				// Live queues often have a start but no predicted end. Publication freshness still applies.
				fields["endOfPeriod"]?.let { end = minOf(end, time(it) ?: return) }
			}
			if (start >= end) return
			val risk = when (fields["probabilityOfOccurrence"]) {
				"certain" -> id.contains("RISK_OF_CONGESTION", ignoreCase = true)
				"probable", "riskOf" -> true
				else -> return
			}
			val (nl, en) = when (type) {
				"AbnormalTraffic" -> {
					if (fields["abnormalTrafficType"] !in setOf("stationaryTraffic", "queuingTraffic", "slowTraffic", "heavyTraffic")) return
					if (risk) "kans op file" to "congestion risk"
					else when (fields["abnormalTrafficType"]) {
						"heavyTraffic" -> "druk verkeer" to "heavy traffic"
						"slowTraffic" -> "langzaam verkeer" to "slow traffic"
						else -> "file" to "congestion"
					}
				}
				"Accident" -> "ongeval" to "accident"
				"MaintenanceWorks", "ConstructionWorks" -> "wegwerkzaamheden" to "roadworks"
				"RoadOrCarriagewayOrLaneManagement", "GeneralObstruction", "VehicleObstruction", "EnvironmentalObstruction" -> "incident" to "incident"
				else -> return
			}
			if (risk && type != "AbnormalTraffic") return
			val delay = fields["delayTimeValue"]?.toDoubleOrNull()
			// Use only unambiguous original GML polylines, never nearby point alerts or risks.
			if (!risk && directed && lineCount == 1 && delay != null && delay in 1.0..10800.0) {
				snapshot.lines.add(TrafficLine(id, line, delay.roundToInt(), start, end))
			}
			val minutes = delay?.takeIf { it in 60.0..86400.0 }?.let { (it / 60).roundToInt() }
			val report = RoadTraffic.Report(start, end, risk, nl, en, minutes)
			for (point in points) snapshot.add(point, report)
		}
	}
}