package me.hufman.androidautoidrive.road

import kotlin.math.roundToInt

object RoadPhrases {
	private val nlExits = listOf("eerste", "tweede", "derde", "vierde", "vijfde", "zesde", "zevende", "achtste", "negende", "tiende")
	private val enExits = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth")

	fun distance(meters: Double, dutch: Boolean): String = formatDistance(meters, dutch, false)

	private fun formatDistance(meters: Double, dutch: Boolean, spoken: Boolean): String {
		if (!meters.isFinite()) return ""
		val m = meters.coerceAtLeast(0.0).roundToInt()
		if (m < 1000) {
			val n = if (spoken && m >= 50) (m / 10.0).roundToInt() * 10 else m
			val unit = if (!spoken) "m" else if (dutch || n == 1) "meter" else "meters"
			return "$n $unit"
		}
		val tenths = (m / 100.0).roundToInt()
		val decimal = if (dutch) ',' else '.'
		val fraction = if (tenths % 10 == 0) "" else "$decimal${tenths % 10}"
		val unit = if (!spoken) "km" else if (dutch || tenths == 10) "kilometer" else "kilometers"
		return "${tenths / 10}$fraction $unit"
	}

	fun instruction(leg: RoadLeg, dutch: Boolean): String = phrase(leg, dutch, "")

	internal fun spoken(leg: RoadLeg, dutch: Boolean, meters: Double): String {
		if (meters <= 40) return instruction(leg, dutch)
		val distance = formatDistance(meters, dutch, true)
		return if (dutch) phrase(leg, true, " over $distance")
		else "In $distance, " + instruction(leg, false).replaceFirstChar { it.lowercase() }
	}

	private fun phrase(leg: RoadLeg, dutch: Boolean, after: String): String {
		fun text(nl: String, en: String) = if (dutch) nl else en
		val side = when {
			leg.modifier.endsWith("left") -> text("links", "left")
			leg.modifier.endsWith("right") -> text("rechts", "right")
			else -> ""
		}
		val direction = if (side.isEmpty()) "" else " $side"
		val road = leg.street.trim().let { if (it.isEmpty()) "" else text(" naar $it", " onto $it") }
		val action = when (leg.kind) {
			"arrive" -> return when {
				side.isNotEmpty() -> text("Uw bestemming ligt$after $side", "Your destination will be on the $side")
				after.isNotEmpty() -> "U bereikt$after uw bestemming"
				else -> text("Uw bestemming is vlakbij", "Your destination is ahead")
			}
			"roundabout", "rotary", "roundabout turn" -> {
				val exit = leg.exit?.takeIf { it > 0 }
				val ordinal = exit?.let { (if (dutch) nlExits else enExits).getOrNull(it - 1) }
				when {
					ordinal != null -> text("Neem$after op de rotonde de $ordinal afslag", "Take the $ordinal exit at the roundabout")
					exit != null -> text("Neem$after op de rotonde afslag $exit", "Take exit $exit at the roundabout")
					side.isNotEmpty() -> text("Ga$after op de rotonde ${side}af", "Turn $side at the roundabout")
					else -> text("Rijd$after de rotonde op", "Enter the roundabout")
				}
			}
			"exit roundabout", "exit rotary" -> text("Verlaat$after de rotonde", "Exit the roundabout")
			"merge" -> text("Voeg$after$direction in", "Merge$direction")
			"fork" -> if (side.isEmpty()) text("Ga$after rechtdoor bij de splitsing", "Continue straight at the fork")
				else text("Houd$after $side aan bij de splitsing", "Keep $side at the fork")
			"off ramp" -> text("Neem$after de afrit$direction", "Take the exit$direction")
			"on ramp" -> text("Neem$after de oprit$direction", "Take the ramp$direction")
			"end of road" -> if (side.isEmpty()) text("Ga$after verder", "Continue")
				else text("Sla$after aan het einde van de weg ${side}af", "Turn $side at the end of the road")
			else -> when {
				leg.modifier == "uturn" || leg.kind == "uturn" -> text("Keer$after om", "Make a U-turn")
				side.isEmpty() -> text("Ga$after rechtdoor", "Continue straight")
				leg.modifier.startsWith("slight") -> text("Houd$after $side aan", "Bear $side")
				leg.modifier.startsWith("sharp") -> text("Sla$after scherp ${side}af", "Turn sharply $side")
				else -> text("Sla$after ${side}af", "Turn $side")
			}
		}
		return action + road
	}
}

/** A forward-only cursor: a skipped threshold or a previous leg cannot fire later. */
internal class RoadPrompts(private val dutch: Boolean) {
	private var leg = -1
	private var stage = 0
	private var lastPrompt: String? = null
	private var finished = false

	fun reset() {
		leg = -1
		stage = 0
		finished = false
	}

	fun next(view: RoadView, repeat: Boolean = false): String? {
		val p = view.progress
		if (p.offRoute || p.reroute || view.alert.isNotBlank()) return null
		if (p.arrived) {
			if (finished && !repeat) return null
			finished = true
			return if (dutch) "U bent aangekomen op uw bestemming" else "You have arrived at your destination"
		}
		if (finished || p.leg < leg || !p.nextMeters.isFinite() || p.nextMeters < 0) return null
		val maneuver = view.trip.legs.getOrNull(p.leg) ?: return null
		if (leg != p.leg) {
			leg = p.leg
			lastPrompt = null
			stage = 0
		}
		val current = when {
			p.nextMeters <= 40 -> 3
			p.nextMeters <= 220 -> 2
			p.nextMeters <= 700 -> 1
			else -> 0
		}
		if (current <= stage && !repeat) return null
		stage = maxOf(stage, current)
		val prompt = RoadPhrases.spoken(maneuver, dutch, p.nextMeters)
		if (!repeat && prompt == lastPrompt) return null
		lastPrompt = prompt
		return prompt
	}
}