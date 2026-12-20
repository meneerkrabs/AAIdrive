package me.hufman.androidautoidrive.drive

import java.util.concurrent.atomic.AtomicLong
import kotlin.math.*

data class RoutePoint(val lat: Double, val lon: Double) {
	fun valid() = lat in -90.0..90.0 && lon in -180.0..180.0
}
data class RouteStep(val path: List<RoutePoint>, val seconds: Double, val instruction: String,
                     val meters: Double? = null)
data class Guidance(val instruction: String, val turnMeters: Double, val remainingMeters: Double, val remainingSeconds: Double)

/** A response from a superseded request cannot resurrect a stopped route. */
class RouteRequests {
	private val epoch = AtomicLong()
	fun begin() = epoch.incrementAndGet()
	fun cancel() { epoch.incrementAndGet() }
	fun current(request: Long) = epoch.get() == request
}

/** Project onto the nearest segment of the step geometry. Distances are estimates, not lane guidance. */
class RouteProgress(steps: List<RouteStep>) {
	private data class Segment(val from: RoutePoint, val dx: Double, val dy: Double,
	                           val scale: Double, val length: Double, val offset: Double, val step: Int)
	private val segments = ArrayList<Segment>()
	private val ends = DoubleArray(steps.size)
	private val distances = DoubleArray(steps.size)
	private val distanceAfter = DoubleArray(steps.size)
	private var usable = true
	private val durations = DoubleArray(steps.size)
	private val timeAfter = DoubleArray(steps.size)
	private val instructions = steps.map { it.instruction }

	init {
		var distance = 0.0
		for ((i, step) in steps.withIndex()) {
			val start = distance
			step.path.zipWithNext { a, b ->
				val scale = METRES_PER_DEGREE * cos(Math.toRadians(a.lat))
				val dx = longitudeDelta(b.lon - a.lon) * scale
				val dy = (b.lat - a.lat) * METRES_PER_DEGREE
				val length = hypot(dx, dy)
				if (length > 0 && length.isFinite()) {
					segments.add(Segment(a, dx, dy, scale, length, distance, i))
					distance += length
				}
			}
			ends[i] = distance
			durations[i] = step.seconds
			distances[i] = step.meters ?: (distance - start)
			// An arrival marker may have no segment. Missing travel must not look like zero travel.
			if (!step.seconds.isFinite() || step.seconds < 0 || !distances[i].isFinite() || distances[i] < 0 ||
					step.path.any { !it.valid() } || (distance == start && (step.seconds > 0 || distances[i] > 0))) {
				usable = false
				break
			}
		}
		for (i in steps.size - 2 downTo 0) {
			timeAfter[i] = timeAfter[i + 1] + durations[i + 1]
			distanceAfter[i] = distanceAfter[i + 1] + distances[i + 1]
		}
	}

	private fun longitudeDelta(delta: Double) = when {
		delta > 180 -> delta - 360
		delta < -180 -> delta + 360
		else -> delta
	}

	fun at(point: RoutePoint): Guidance? {
		if (!usable || !point.valid()) return null
		var ambiguous = false
		var best = 50.0 * 50.0 // don't show a turn if the car is off route
		var match: Segment? = null
		var along = 0.0
		for (s in segments) {
			val x = longitudeDelta(point.lon - s.from.lon) * s.scale
			val y = (point.lat - s.from.lat) * METRES_PER_DEGREE
			val f = ((x * s.dx + y * s.dy) / (s.length * s.length)).coerceIn(0.0, 1.0)
			val ex = x - f * s.dx
			val ey = y - f * s.dy
			val error = ex * ex + ey * ey
			val offset = s.offset + f * s.length
			// Tied projections far apart along the route need heading/history to disambiguate.
			if (error < best - 0.01) ambiguous = false
			else if (match != null && abs(error - best) <= 0.01 && abs(offset - along) > 1) ambiguous = true
			if (error <= best) {
				best = error
				match = s
				along = offset
			}
		}
		if (ambiguous) return null
		val i = match?.step ?: return null
		val length = ends[i] - (ends.getOrNull(i - 1) ?: 0.0)
		val fraction = ((ends[i] - along) / length).coerceIn(0.0, 1.0)
		val left = distances[i] * fraction
		return Guidance(instructions.getOrNull(i + 1).orEmpty(), left,
			distanceAfter[i] + left, timeAfter[i] + durations[i] * fraction)
	}

	private companion object { const val METRES_PER_DEGREE = 111195.0 }
}
