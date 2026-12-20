package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.ProviderLinks

/** Only prefill a driving destination. Never initiate location, speech or network access. */
internal object AssistantDestination {
    private val coordinates = Regex("""(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")

    fun read(action: String?, value: String?): String? {
        if (action != "android.intent.action.NAVIGATE" || value == null || value.length > 3072 ||
            !value.startsWith("geo:") || '#' in value || value.any { it.isISOControl() }) return null
        val origin = value.removePrefix("geo:").substringBefore('?')
        val (lat, lon) = coordinates.matchEntire(origin)?.destructured ?: return null
        if (lat.toDouble() !in -90.0..90.0 || lon.toDouble() !in -180.0..180.0) return null
        val params = try {
            ProviderLinks.parameters(if ('?' in value) value.substringAfter('?') else null) ?: return null
        } catch (_: IllegalArgumentException) { return null }
        if (params.keys.any { it !in setOf("q", "mode", "intent") } ||
            (params["mode"] ?: "d") != "d" || (params["intent"] ?: "navigation") != "navigation") return null
        // The geo pair can be the origin. A supplied q must take precedence, even if invalid.
        val text = params["q"] ?: origin
        if (text.isBlank() || text.length > 240 || text.any { it.isISOControl() }) return null
        return text.trim().takeIf { RoadPolicy.point(it) != null || RoadPolicy.maySearch(it) }
    }
}
