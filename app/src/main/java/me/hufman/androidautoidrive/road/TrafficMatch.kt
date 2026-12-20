package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import kotlin.math.*

/** Regional, approximate overlap, not lane identification. Sample each report once in travel order. */
internal object TrafficMatch {
	private const val DEGREE = 111195.0
	private const val CELL = 100.0
	private const val LIMIT = 50000

	private class Edge(a: RoutePoint, b: RoutePoint, scale: Double) {
		val x = a.lon * scale
		val y = a.lat * DEGREE
		private val dx = (b.lon - a.lon) * scale
		private val dy = (b.lat - a.lat) * DEGREE
		val length = hypot(dx, dy)
		val ux = dx / length
		val uy = dy / length
	}

	private class Road(val edge: Edge, val offset: Double, val nominal: Double, val ratio: Double)
	private fun cell(x: Double) = floor(x / CELL).toInt()
	private fun key(x: Int, y: Int) = (x.toLong() shl 32) + y

	fun delays(trip: RoadTrip, lines: List<TrafficLine>): List<TrafficDelay> {
		if (lines.isEmpty() || trip.path.isEmpty() || trip.path.size > LIMIT || trip.legs.size > LIMIT) return emptyList()
		val scale = DEGREE * cos(Math.toRadians(trip.path.first().lat))
		fun edges(path: List<RoutePoint>) = path.zipWithNext { a, b -> Edge(a, b, scale) }.filter { it.length > 0 }
		val grid = HashMap<Long, MutableList<Road>>()
		var slots = LIMIT * 3
		var offset = 0.0
		var nominal = 0.0
		for (leg in trip.legs) {
			if (!leg.meters.isFinite() || leg.meters < 0 || leg.path.any { !it.valid() }) return emptyList()
			val path = edges(leg.path)
			val length = path.sumOf { it.length }
			if (length == 0.0 && leg.meters > 0) return emptyList()
			val ratio = leg.meters / length
			var along = 0.0
			for (e in path) {
				val road = Road(e, offset + along, nominal + along * ratio, ratio)
				// With anchors <=100 m apart, a hit within 25 m is in a neighbouring cell.
				val count = ceil(e.length / CELL).toInt()
				if (count + 1 > slots) return emptyList()
				slots -= count + 1
				var previous = Long.MIN_VALUE
				for (i in 0..count) {
					val d = e.length * i / count
					val k = key(cell(e.x + d * e.ux), cell(e.y + d * e.uy))
					if (k != previous) grid.getOrPut(k) { ArrayList() }.add(road)
					previous = k
				}
				along += e.length
			}
			offset += length
			nominal += leg.meters
		}

		val result = ArrayList<TrafficDelay>()
		val seen = HashSet<String>()
		var vertices = 200000
		var samples = 300000
		var checks = 2000000 // Also bound dense cells and repeated loops. Drop unfinished reports.
		for (line in lines) {
			if (--vertices < 0) break
			if (line.points.size !in 2..LIMIT || !seen.add(line.id)) continue
			vertices -= line.points.size
			if (vertices < 0) break
			if (line.points.any { !it.valid() }) continue
			val path = edges(line.points)
			val length = path.sumOf { it.length }
			if (length < 100.0) continue
			val hits = ArrayList<TrafficDelay>()
			var from = 0.0
			var to = 0.0
			var last = 0.0
			var covered = 0.0
			fun flush() {
				if (covered >= 100.0 && to > from) {
					hits.add(TrafficDelay(line.id, from, to, line.seconds * (covered / length).coerceAtMost(1.0), line.start, line.end, hits.size))
				}
				covered = 0.0
			}
			for (e in path) {
				val count = ceil(e.length / 5.0).toInt()
				val step = e.length / count
				for (i in 0 until count) {
					if (--samples < 0) return result
					val x = e.x + (i + 0.5) * step * e.ux
					val y = e.y + (i + 0.5) * step * e.uy
					var best: Road? = null
					var distance = 25.0
					var along = 0.0
					val cx = cell(x)
					val cy = cell(y)
					for (a in cx - 1..cx + 1) for (b in cy - 1..cy + 1) {
						for (road in grid[key(a, b)] ?: continue) {
							if (--checks < 0) return result
							val r = road.edge
							if (r.ux * e.ux + r.uy * e.uy < 0.85) continue
							val dx = x - r.x
							val dy = y - r.y
							val d = dx * r.ux + dy * r.uy
							if (d < 0 || d > r.length) continue
							val lateral = abs(dx * r.uy - dy * r.ux)
							if (lateral < distance) {
								distance = lateral
								best = road
								along = d
							}
						}
					}
					if (best == null) {
						flush()
						continue
					}
					// Split on discontinuities in physical route distance, before scaling to leg meters.
					val position = best.offset + along
					if (position <= last || position - last > 12.0) flush()
					if (covered == 0.0) from = best.nominal + max(0.0, along - step / 2) * best.ratio
					to = best.nominal + min(best.edge.length, along + step / 2) * best.ratio
					last = position
					covered += step
				}
			}
			flush()
			result.addAll(hits)
		}
		return result
	}
}