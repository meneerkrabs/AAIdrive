package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint

internal data class TrafficLine(val id: String, val points: List<RoutePoint>, val seconds: Int,
                                val start: Long, val end: Long)
internal data class TrafficDelay(val id: String, val fromMeters: Double, val toMeters: Double,
                                 val seconds: Double, val start: Long, val end: Long, val fragment: Int = 0)
