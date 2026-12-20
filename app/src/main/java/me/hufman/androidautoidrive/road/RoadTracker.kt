package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import kotlin.math.*

/** Feed fixes in elapsed-realtime order, on a single thread. */
class RoadTracker(val trip: RoadTrip) {
	private data class Segment(val from: RoutePoint, val dx: Double, val dy: Double,
	                           val scale: Double, val length: Double, val start: Double, val leg: Int)
	private data class Match(val leg: Int, val along: Double, val point: RoutePoint, val error: Double)
	private val segments = ArrayList<Segment>()
	private val offsets = DoubleArray(trip.legs.size + 1)
	private val meters = DoubleArray(offsets.size)
	private val seconds = DoubleArray(offsets.size)
	private var lastMs = -1L
	private var matchedMs = -1L
	private var position: Match? = null
	private var reversing = false
	private var awaySince: Long? = null
	private var requestedAt: Long? = null

	init {
		var length = 0.0
		var usable = true
		for ((i, leg) in trip.legs.withIndex()) {
			for (j in 1 until leg.path.size) {
				val a = leg.path[j - 1]
				val b = leg.path[j]
				val scale = longitudeScale(a, b)
				val dx = wrap(b.lon - a.lon) * scale
				val dy = (b.lat - a.lat) * DEGREE
				val size = hypot(dx, dy)
				if (size > 0) {
					segments.add(Segment(a, dx, dy, scale, size, length, i))
					length += size
				}
			}
			offsets[i + 1] = length
			if (leg.path.any { !it.valid() } || !leg.meters.isFinite() || leg.meters < 0 ||
					!leg.seconds.isFinite() || leg.seconds < 0 ||
					(length == offsets[i] && (leg.meters > 0 || leg.seconds > 0))) usable = false
		}
		for (i in trip.legs.indices.reversed()) {
			meters[i] = meters[i + 1] + trip.legs[i].meters
			seconds[i] = seconds[i + 1] + trip.legs[i].seconds
		}
		if (!usable || !meters.first().isFinite() || !seconds.first().isFinite()) segments.clear()
	}

	fun update(fix: RoadFix): RoadProgress? {
		if (segments.isEmpty() || !fix.point.valid() || fix.accuracy !in 0.0..50.0 ||
				fix.elapsedMs <= lastMs || !fix.speed.isFinite() || fix.speed < 0 ||
				fix.bearing?.isFinite() == false) return null
		lastMs = fix.elapsedMs
		val corridor = (25 + fix.accuracy).coerceIn(40.0, 65.0)
		val match = project(fix, corridor)
		val previous = position
		reversing = previous != null && match != null && previous.leg == match.leg &&
				previous.along - match.along > max(5.0, fix.accuracy)
		if (match == null) {
			val first = segments.first()
			val frozen = position ?: Match(first.leg, first.start, first.from, 0.0)
			return progress(frozen, true, shouldReroute(fix))
		}
		awaySince = null
		position = match
		matchedMs = lastMs
		return progress(match, false, false)
	}

	private fun shouldReroute(fix: RoadFix): Boolean {
		if (fix.accuracy > 30) return false
		val since = awaySince ?: lastMs.also { awaySince = it }
		if (lastMs - since < 5000 || requestedAt?.let { lastMs - it < 25000 } == true) return false
		requestedAt = lastMs
		return true
	}

	private fun project(fix: RoadFix, corridor: Double): Match? {
		val previous = position
		val origin = previous?.point ?: segments.first().from
		val movement = distance(origin, fix.point)
		val elapsed = (lastMs - matchedMs) / 1000.0
		// Allow bends and GPS noise, but prefer a reachable road at crossings. A soft
		// penalty lets us reacquire a unique road after a detour or a long GPS gap.
		val forward = if (previous == null) movement else min(60 * elapsed, 1.6 * movement + 5 * elapsed)
		val slack = max(10.0, fix.accuracy)
		var best = Double.POSITIVE_INFINITY
		var match: Match? = null
		for (s in segments) {
			val y = (fix.point.lat - s.from.lat) * DEGREE
			if (y < min(0.0, s.dy) - corridor || y > max(0.0, s.dy) + corridor) continue
			val x = wrap(fix.point.lon - s.from.lon) * s.scale
			val f = ((x * s.dx + y * s.dy) / (s.length * s.length)).coerceIn(0.0, 1.0)
			val error = hypot(x - f * s.dx, y - f * s.dy)
			if (error > corridor) continue
			val along = s.start + f * s.length
			val advance = along - (previous?.along ?: 0.0)
			val point = RoutePoint(s.from.lat + f * s.dy / DEGREE, wrap(s.from.lon + f * s.dx / s.scale))
			// Only skip a nearby missed turn after two movements beyond GPS noise.
			val current = match
			val penalty = if (previous != null && current != null && current.leg == previous.leg &&
					current.along < previous.along && advance > 0 && distance(current.point, point) < 1.0) {
				if (!reversing || advance > 100.0 || previous.along - current.along <= max(5.0, fix.accuracy)) continue
				0.0
			} else max(-advance * 0.5, advance - forward - slack).coerceIn(0.0, 30.0)
			val score = error + penalty
			if (score < best || (score == best && along == match?.along)) {
				best = score
				match = Match(s.leg, along, point, error)
			}
		}
		return match
	}

	private fun progress(match: Match, offRoute: Boolean, reroute: Boolean): RoadProgress {
		val i = match.leg
		val left = offsets[i + 1] - match.along
		val fraction = (left / (offsets[i + 1] - offsets[i])).coerceIn(0.0, 1.0)
		val next = trip.legs[i].meters * fraction
		val arrived = !offRoute && i == segments.last().leg && left <= 20 && next <= 20 &&
				match.along > offsets.last() / 2 && left + match.error <= 20
		return RoadProgress(i, next, next + meters[i + 1], trip.legs[i].seconds * fraction + seconds[i + 1],
			offRoute, reroute, arrived, match.point)
	}

	private fun distance(a: RoutePoint, b: RoutePoint) = hypot((b.lat - a.lat) * DEGREE,
		wrap(b.lon - a.lon) * longitudeScale(a, b))

	private fun longitudeScale(a: RoutePoint, b: RoutePoint) = DEGREE * cos(Math.toRadians((a.lat + b.lat) / 2))

	private fun wrap(degrees: Double) = when {
		degrees > 180 -> degrees - 360
		degrees < -180 -> degrees + 360
		else -> degrees
	}

	private companion object { const val DEGREE = 111195.0 }
}