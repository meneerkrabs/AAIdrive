package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.maps.LatLong

/** Main-thread state. Car callbacks capture the revision before posting to the owner. */
internal class RoadSession(initial: RoutePoint?) {
    var destination = initial
        private set
    val exploring get() = destination == null
    @Volatile var revision = 0L
        private set
    var choice = 0
        private set
    private var departure: RoadFix? = null
    val atDeparture get() = departure != null
    private var menuDeadline = 0L

    fun confirm(point: RoutePoint): Boolean {
        if (!exploring || !point.valid()) return false
        destination = point
        revision++
        return true
    }

    fun explore() {
        destination = null
        leaveDeparture()
        revision++
    }

    fun depart(fix: RoadFix) {
        if (!exploring) departure = fix
    }

    fun leaveDeparture() {
        departure = null
        choice = 0
    }

    // Anchor to the request, not the response. A return to the start never revives old choices.
    fun observe(fix: RoadFix, now: Long) {
        val origin = departure ?: return
        val distanceKm = LatLong(origin.point.lat, origin.point.lon).distanceFrom(LatLong(fix.point.lat, fix.point.lon))
        if (!RoadPolicy.fresh(fix, now) || now - origin.elapsedMs !in 0L..60_000L || distanceKm > 0.035 ||
            maxOf(origin.accuracy, fix.accuracy) > 30 || maxOf(origin.speed, fix.speed) > 2.0) {
            leaveDeparture()
        }
    }

    fun select(index: Int, count: Int, fix: RoadFix, now: Long): Boolean {
        observe(fix, now)
        if (!atDeparture || index !in 0 until count || index == choice) return false
        choice = index
        revision++
        return true
    }

    fun tripChanged() { revision++ }
    fun touchMenu(now: Long) { menuDeadline = now + MENU_TIMEOUT }
    fun menuExpired(now: Long) = now >= menuDeadline

    companion object { const val MENU_TIMEOUT = 12_000L }
}