package me.hufman.androidautoidrive.drive

import java.util.concurrent.atomic.AtomicLong
import kotlin.math.*

data class RoutePoint(val lat: Double, val lon: Double)
data class RouteStep(val path: List<RoutePoint>, val seconds: Double, val instruction: String)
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
	private val durations = DoubleArray(steps.size)
	private val timeAfter = DoubleArray(steps.size)
	private val instructions = steps.map { it.instruction }

	init {
		var distance = 0.0
		for ((i, step) in steps.withIndex()) {
			step.path.zipWithNext { a, b ->
				val scale = METRES_PER_DEGREE * cos(Math.toRadians(a.lat))
				val dx = (b.lon - a.lon) * scale
				val dy = (b.lat - a.lat) * METRES_PER_DEGREE
				val length = hypot(dx, dy)
				if (length > 0 && length.isFinite()) {
					segments.add(Segment(a, dx, dy, scale, length, distance, i))
					distance += length
				}
			}
			ends[i] = distance
			durations[i] = step.seconds.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
		}
		for (i in steps.size - 2 downTo 0) timeAfter[i] = timeAfter[i + 1] + durations[i + 1]
	}

	fun at(point: RoutePoint): Guidance? {
		var best = 50.0 * 50.0 // don't show a turn if the car is off route
		var match: Segment? = null
		var along = 0.0
		for (s in segments) {
			val x = (point.lon - s.from.lon) * s.scale
			val y = (point.lat - s.from.lat) * METRES_PER_DEGREE
			val f = ((x * s.dx + y * s.dy) / (s.length * s.length)).coerceIn(0.0, 1.0)
			val ex = x - f * s.dx
			val ey = y - f * s.dy
			val error = ex * ex + ey * ey
			if (error <= best) {
				best = error
				match = s
				along = s.offset + f * s.length
			}
		}
		val i = match?.step ?: return null
		val left = (ends[i] - along).coerceAtLeast(0.0)
		val length = ends[i] - (ends.getOrNull(i - 1) ?: 0.0)
		return Guidance(instructions.getOrNull(i + 1).orEmpty(), left,
			(ends.last() - along).coerceAtLeast(0.0), timeAfter[i] + durations[i] * left / length)
	}

	private companion object { const val METRES_PER_DEGREE = 111195.0 }
}
