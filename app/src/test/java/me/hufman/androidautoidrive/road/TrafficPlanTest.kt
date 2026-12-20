package me.hufman.androidautoidrive.road

import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficPlanTest {
	private val now = 1735689600000L
	private fun leg(seconds: Double) = RoadLeg(emptyList(), 1000.0, seconds, "turn", "", "")
	private val trip = RoadTrip(listOf(leg(120.0), leg(40.0)))
	private val jam = TrafficDelay("a", 500.0, 1000.0, 80.0, now, now + 600000)
	private fun plan(vararg delays: TrafficDelay) = TrafficPlan(trip, now, delays.toList())

	@Test fun publicationWindowIsInclusiveAndMissingTimeIsNotFresh() {
		fun extra(time: Long?) = TrafficPlan(trip, time, listOf(jam)).extraSeconds(2000.0, now)
		for (time in listOf(null, now - 600001, now + 60001)) assertEquals(0.0, extra(time), 0.001)
		for (time in listOf(now - 600000, now + 60000)) assertEquals(80.0, extra(time), 0.001)
	}

	@Test fun mustBeActiveNowAndStillActiveAtArrivalUsingIndividualLegTimes() {
		assertEquals(160.0, plan(jam.copy(start = now + 1)).totalSeconds(now), 0.001)
		assertEquals(160.0, plan(jam.copy(end = now)).totalSeconds(now), 0.001)
		val short = plan(jam.copy(end = now + 60000))
		assertEquals(160.0, short.totalSeconds(now), 0.001)
		assertEquals(80.0, short.extraSeconds(1750.0, now), 0.001)
	}

	@Test fun onlyTheUntravelledShareRemains() {
		val route = plan(jam)
		assertEquals(240.0, route.totalSeconds(now), 0.001)
		assertEquals(40.0, route.extraSeconds(1250.0, now), 0.001)
		for (left in listOf(1000.0, 500.0, 0.0, Double.NaN))
			assertEquals(0.0, route.extraSeconds(left, now), 0.001)
	}

	@Test fun duplicateIdsDoNotStackEvenAtDifferentOffsets() {
		val repeated = jam.copy(fromMeters = 1200.0, toMeters = 1500.0)
		assertEquals(80.0, plan(jam, repeated, jam).extraSeconds(2000.0, now), 0.001)
	}

	@Test fun overlappingReportsUseMaxButIndependentStretchesAddInAnyOrder() {
		val overlap = jam.copy(id = "b", fromMeters = 800.0, toMeters = 1100.0, seconds = 60.0)
		val later = jam.copy(id = "c", fromMeters = 1100.0, toMeters = 1400.0, seconds = 30.0)
		val route = plan(later, overlap, jam)
		assertEquals(110.0, route.extraSeconds(2000.0, now), 0.001)
		assertEquals(90.0, route.extraSeconds(1250.0, now), 0.001)
	}

	@Test fun shortOverlappingAlertDoesNotMergeTwoIndependentQueues() {
		val bridge = jam.copy(id = "b", fromMeters = 920.0, toMeters = 1280.0, seconds = 30.0)
		val last = jam.copy(id = "c", fromMeters = 1190.0, toMeters = 1650.0)
		assertEquals(160.0, plan(bridge, last, jam).extraSeconds(2000.0, now), 0.001)
		assertEquals(210.0, plan(bridge.copy(seconds = 210.0), last, jam).extraSeconds(2000.0, now), 0.001)
	}

	@Test fun trafficCanReverseProviderOrderAndEqualTotalsStayStable() {
		val delayed = plan(jam)
		val alternative = TrafficPlan(RoadTrip(listOf(leg(200.0))), null, emptyList())
		val same = plan(jam)
		val tied = TrafficPlan(RoadTrip(listOf(leg(240.0))), null, emptyList())
		assertEquals(listOf(alternative, delayed, tied, same),
			TrafficPlan.rank(listOf(delayed, tied, same, alternative), now))
	}

	@Test fun noActiveDelayPreservesSlowerProviderFirst() {
		val faster = TrafficPlan(RoadTrip(listOf(leg(90.0))), null, emptyList())
		for (first in listOf(plan(), plan(jam.copy(end = now)), TrafficPlan(trip, now - 600001, listOf(jam)))) {
			val original = listOf(first, faster)
			assertEquals(original, TrafficPlan.rank(original, now))
		}
	}
}