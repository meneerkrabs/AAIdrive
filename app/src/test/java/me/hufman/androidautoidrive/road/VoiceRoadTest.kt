package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class VoiceRoadTest {
	private val point = RoutePoint(52.0, 5.0)
	private val turn = RoadLeg(listOf(point), 900.0, 60.0, "turn", "right", "Lindeweg")
	private val circle = turn.copy(kind = "roundabout", exit = 3)
	private val trip = RoadTrip(listOf(turn, circle, turn.copy(kind = "arrive", street = "")))
	private fun view(meters: Double, leg: Int = 0, arrived: Boolean = false, off: Boolean = false) =
		RoadView(trip, RoadFix(point, 5.0, 0), RoadProgress(leg, meters, meters, 10.0, off, false, arrived, point),
			"", "", "", "", false, 1.0)

	@Test fun compactLabelsUseLocalUnits() {
		assertEquals("220 m", RoadPhrases.distance(219.8, true))
		assertEquals("1,2 km", RoadPhrases.distance(1230.0, true))
		assertEquals("1.2 km", RoadPhrases.distance(1230.0, false))
	}

	@Test fun interpretsOsrmTypesWithoutLosingDirectionOrStreet() {
		fun label(kind: String, modifier: String, nl: Boolean) =
			RoadPhrases.instruction(turn.copy(kind = kind, modifier = modifier, street = ""), nl)
		assertEquals("Sla rechtsaf naar Lindeweg", RoadPhrases.instruction(turn, true))
		assertEquals("Turn sharply left", label("turn", "sharp left", false))
		assertEquals("Houd links aan bij de splitsing", label("fork", "slight left", true))
		assertEquals("Merge right", label("merge", "slight right", false))
		assertEquals("Keer om", label("continue", "uturn", true))
		assertEquals("Make a U-turn", label("turn", "uturn", false))
		assertEquals("Take the third exit at the roundabout onto Lindeweg", RoadPhrases.instruction(circle, false))
		assertEquals("Neem op de rotonde de derde afslag naar Lindeweg", RoadPhrases.instruction(circle, true))
	}

	@Test fun thresholdsAreMonotonicEvenWhenFixesRegress() {
		val cues = RoadPrompts(true)
		assertNull(cues.next(view(701.0)))
		assertEquals("Sla over 700 meter rechtsaf naar Lindeweg", cues.next(view(700.0)))
		assertNull(cues.next(view(704.0)))
		assertNull(cues.next(view(690.0)))
		assertEquals("Sla over 220 meter rechtsaf naar Lindeweg", cues.next(view(220.0)))
		assertNull(cues.next(view(230.0)))
		assertEquals("Sla rechtsaf naar Lindeweg", cues.next(view(40.0)))
		assertNull(cues.next(view(15.0)))
		assertTrue(cues.next(view(25.0, 1))!!.contains("derde afslag"))
		assertNull(cues.next(view(10.0)))
		assertNull(cues.next(view(15.0, 1)))
		cues.reset()
		assertNotNull(cues.next(view(10.0)))
	}

	@Test fun suppressUnsafeFixesAndAllowIntentionalRepeat() {
		val cues = RoadPrompts(false)
		assertNull(cues.next(view(150.0, off = true)))
		assertNull(cues.next(view(150.0).copy(alert = "Recalculating"), repeat = true))
		assertNull(cues.next(view(Double.NaN)))
		assertEquals("In 150 meters, turn right onto Lindeweg", cues.next(view(150.0)))
		assertNull(cues.next(view(149.0)))
		assertEquals("In 120 meters, turn right onto Lindeweg", cues.next(view(120.0), repeat = true))
		assertEquals("In 1.2 kilometers, take the third exit at the roundabout onto Lindeweg",
			cues.next(view(1200.0, 1), repeat = true))
	}

	@Test fun roundedDistanceDoesNotRepeatAcrossThreshold() {
		val cues = RoadPrompts(false)
		assertEquals("In 220 meters, turn right onto Lindeweg", cues.next(view(221.0)))
		assertNull(cues.next(view(220.0)))
		assertNull(cues.next(view(219.0)))
		assertNotNull(cues.next(view(39.0)))
	}

	@Test fun onlyConfirmedArrivalEndsGuidance() {
		val cues = RoadPrompts(false)
		assertEquals("In 200 meters, your destination will be on the right", cues.next(view(200.0, 2)))
		assertNull(cues.next(view(0.0, 2, arrived = true, off = true)))
		assertEquals("You have arrived at your destination", cues.next(view(0.0, 2, arrived = true)))
		assertNull(cues.next(view(5.0, 2)))
		assertNull(cues.next(view(0.0, 2, arrived = true)))
	}
}