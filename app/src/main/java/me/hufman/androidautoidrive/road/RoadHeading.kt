package me.hufman.androidautoidrive.road

/** Compass bearing at the top of the map, and clockwise marker angle on screen. */
internal data class RoadOrientation(val up: Double, val marker: Double?)

internal class RoadHeading {
	private var course: Double? = null
	private var bearing: Double? = null
	private var lastFix: Long? = null

	private fun delta(to: Double, from: Double) = (to - from + 540.0) % 360.0 - 180.0

	fun update(fix: RoadFix, courseUp: Boolean): RoadOrientation {
		val sample = fix.bearing
		// Menu changes and snapshot completions may render the same fix several times.
		if (sample != null && sample.isFinite() && fix.speed.isFinite() && fix.speed >= 2.0 &&
				fix.elapsedMs != lastFix) {
			lastFix = fix.elapsedMs
			val target = (sample % 360.0 + 360.0) % 360.0
			bearing = target
			course = course?.let { (it + delta(target, it) * 0.5 + 360.0) % 360.0 } ?: target
		}
		val up = if (courseUp) course ?: 0.0 else 0.0
		return RoadOrientation(up, bearing?.let { delta(it, up) })
	}
}