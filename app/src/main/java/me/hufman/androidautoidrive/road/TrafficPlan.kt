package me.hufman.androidautoidrive.road

internal class TrafficPlan(val trip: RoadTrip, val published: Long?, val delays: List<TrafficDelay>) {
	private val meters = DoubleArray(trip.legs.size + 1)
	private val seconds = DoubleArray(meters.size)

	init {
		for ((i, leg) in trip.legs.withIndex()) {
			meters[i + 1] = meters[i] + leg.meters
			seconds[i + 1] = seconds[i] + leg.seconds
		}
	}

	val distance = meters.last()
	val baseSeconds = seconds.last()

	// Interpolate provider times, not geographic distances or a trip-wide average speed.
	private fun elapsed(at: Double): Double {
		val index = meters.binarySearch(at)
		if (index >= 0) return seconds[index]
		val i = -index - 2
		val leg = trip.legs[i]
		return seconds[i] + leg.seconds * ((at - meters[i]) / leg.meters)
	}

	private val ordered = delays.filter {
		it.fromMeters >= 0 && it.fromMeters < it.toMeters && it.toMeters <= distance &&
			it.seconds.isFinite() && it.seconds > 0
	}.distinctBy { it.id to it.fragment }.sortedBy { it.toMeters }
	private val arrivals = DoubleArray(ordered.size) { elapsed(ordered[it].fromMeters) }
	// Number of earlier intervals ending no later than this one starts.
	private val before = IntArray(ordered.size) { i ->
		var low = 0
		var high = i
		while (low < high) {
			val mid = (low + high) / 2
			if (ordered[mid].toMeters <= ordered[i].fromMeters) low = mid + 1 else high = mid
		}
		low
	}

	fun extraSeconds(remainingMeters: Double, now: Long): Double {
		if (published == null || published !in now - 600000L..now + 60000L || ordered.isEmpty() ||
			!remainingMeters.isFinite() || remainingMeters <= 0) return 0.0
		val position = (distance - remainingMeters).coerceAtLeast(0.0)
		val travelled = elapsed(position)
		// Maximum non-overlapping delay. A short overlapping alert cannot merge two separate queues.
		val best = DoubleArray(ordered.size + 1)
		for (i in ordered.indices) {
			best[i + 1] = best[i]
			val delay = ordered[i]
			if (delay.toMeters <= position || now < delay.start || now >= delay.end) continue
			val prior = best[before[i]]
			val onward = (arrivals[i] - travelled).coerceAtLeast(0.0) + prior
			if (onward * 1000 >= delay.end - now) continue
			val left = delay.toMeters - maxOf(position, delay.fromMeters)
			val share = left / (delay.toMeters - delay.fromMeters)
			best[i + 1] = maxOf(best[i], prior + delay.seconds * share)
		}
		return best.last()
	}

	fun secondsLeft(remainingMeters: Double, baseline: Double, now: Long) = baseline + extraSeconds(remainingMeters, now)
	fun totalSeconds(now: Long) = secondsLeft(distance, baseSeconds, now)

	companion object {
		fun rank(plans: List<TrafficPlan>, now: Long): List<TrafficPlan> {
			val scored = plans.map { it to it.totalSeconds(now) }
			if (scored.none { (plan, time) -> time > plan.baseSeconds }) return plans
			return scored.sortedBy { it.second }.map { it.first }
		}
	}
}