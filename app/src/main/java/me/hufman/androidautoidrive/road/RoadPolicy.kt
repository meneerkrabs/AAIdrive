package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.ProviderLinks
import me.hufman.androidautoidrive.drive.RoutePoint

internal object RoadPolicy {
    private val prefix = Regex("""^(?:navigeer naar|route naar|navigate to|directions to)\s+""", RegexOption.IGNORE_CASE)
    fun destination(text: String) = text.trim().replaceFirst(prefix, "").take(240)

    fun point(text: String): RoutePoint? {
        val pair = ProviderLinks.coordinates(text.trim().replace(", ", ","))?.split(',') ?: return null
        return RoutePoint(pair[0].toDouble(), pair[1].toDouble())
    }

    fun maySearch(text: String) = text.length <= 240 && ProviderLinks.searchText(text) != null

    fun zoom(meters: Double, speed: Double, offset: Int): Double {
        val level = when {
            meters < 110 -> 17.0
            meters < 350 -> 16.0
            speed > 22 -> 14.0
            else -> 15.0
        }
        return (level + offset).coerceIn(11.0, 18.0)
    }

    fun fresh(fix: RoadFix, now: Long) = fix.point.valid() && fix.accuracy in 0.0..50.0 &&
            fix.elapsedMs in (now - 15_000)..now
}
