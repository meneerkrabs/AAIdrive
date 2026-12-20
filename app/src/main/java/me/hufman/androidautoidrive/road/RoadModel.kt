package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint

/** Each leg ends at its named maneuver; the initial depart is not an upcoming turn. */
data class RoadLeg(val path: List<RoutePoint>, val meters: Double, val seconds: Double,
                   val kind: String, val modifier: String, val street: String, val exit: Int? = null,
                   val lanes: List<Boolean> = emptyList())

data class RoadTrip(val legs: List<RoadLeg>) {
	val path: List<RoutePoint> = legs.flatMap { it.path }
}

data class RoadFix(val point: RoutePoint, val accuracy: Double, val elapsedMs: Long,
                   val bearing: Double? = null, val speed: Double = 0.0)

data class RoadProgress(val leg: Int, val nextMeters: Double, val remainingMeters: Double,
                        val seconds: Double, val offRoute: Boolean, val reroute: Boolean,
                        val arrived: Boolean, val snapped: RoutePoint)

data class RoadView(val trip: RoadTrip, val fix: RoadFix, val progress: RoadProgress,
                    val instruction: String, val distance: String, val eta: String,
                    val remaining: String, val night: Boolean, val zoom: Double,
                    val nowPlaying: String = "", val alert: String = "",
                    val explore: Boolean = false, val traffic: String = "", val courseUp: Boolean = true,
                    val menu: List<String> = emptyList(), val selected: Int = 0)
