package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class RoadMenuTest {
	private val menu = RoadMenu(dutch = true)
	private val home = RoadPlace("Thuis", RoutePoint(52.1, 5.1))
	private val recent = RoadPlace("Oudezijds Voorburgwal 123, Amsterdam", RoutePoint(52.37, 4.9))

	private fun RoadMenu.press(exploring: Boolean = false, voice: Boolean = true, courseUp: Boolean = true,
	                           song: Boolean = false, playing: Boolean = false, choices: List<String> = emptyList(),
	                           current: Int = 0, places: List<RoadPlace> = emptyList()) =
		click(exploring, voice, courseUp, song, playing, choices, current, places)

	private fun RoadMenu.choose(label: String): RoadCommand? {
		val index = labels.indexOf(label)
		assertTrue("Missing $label in $labels", index >= 0)
		rotate(index - selected)
		return press()
	}

	@Test fun firstClickOnlyOpensAndRepeatIsAlwaysFirstOnRoute() {
		menu.rotate(4)
		assertTrue(menu.labels.isEmpty())
		assertNull(menu.press(voice = false, song = true, choices = listOf("Snelste", "Via A2"), places = listOf(home)))
		assertEquals(0, menu.selected)
		assertEquals("Herhaal", menu.labels.first())
		assertFalse(menu.labels.any { home.label in it })
		assertEquals(RoadCommand(RoadAction.REPEAT), menu.press())
		assertTrue(menu.labels.isEmpty())
	}

	@Test fun rotaryClampsAtBothEndsAndBackClosesWithoutACommand() {
		menu.press()
		menu.rotate(3)
		menu.rotate(-1)
		menu.rotate(0)
		assertEquals(2, menu.selected)
		menu.rotate(Int.MAX_VALUE)
		assertEquals(menu.labels.lastIndex, menu.selected)
		menu.rotate(Int.MIN_VALUE)
		assertEquals(0, menu.selected)
		assertNull(menu.choose("Terug"))
		assertTrue(menu.labels.isEmpty())
		assertEquals(0, menu.selected)
	}

	@Test fun alternativesKeepOriginalIndicesAndDescriptionsAcrossUpdates() {
		val routes = mutableListOf("Snelste", "Via A2", "Via A12")
		menu.press(choices = routes, current = 1)
		routes.clear()
		assertFalse("Via A2" in menu.labels)
		assertTrue("Snelste" in menu.labels)
		assertEquals(RoadCommand(RoadAction.ALTERNATIVE, 2), menu.choose("Via A12"))
		menu.press(choices = listOf("Snelste", "Via A2"), current = 1)
		assertEquals(RoadCommand(RoadAction.ALTERNATIVE, 0), menu.choose("Snelste"))
	}

	@Test fun toggleLabelsDescribeTheResultInBothLanguages() {
		val en = RoadMenu(false)
		en.press()
		assertEquals("Repeat", en.labels.first())
		assertTrue("Back" in en.labels)
		assertTrue("North up" in en.labels)
		assertEquals(RoadCommand(RoadAction.VOICE), en.choose("Mute guidance"))
		en.press(voice = false, courseUp = false)
		assertTrue("Unmute guidance" in en.labels)
		assertEquals(RoadCommand(RoadAction.COURSE), en.choose("Course up"))
		menu.press()
		assertTrue("Noorden boven" in menu.labels)
		assertEquals(RoadCommand(RoadAction.VOICE), menu.choose("Stem uit"))
		menu.press(voice = false, courseUp = false)
		assertTrue("Stem aan" in menu.labels)
		assertEquals(RoadCommand(RoadAction.COURSE), menu.choose("Rijrichting boven"))
	}

	@Test fun playbackRequiresASongAndUsesOpeningPlaybackState() {
		val controls = mapOf("Pauzeren" to RoadAction.PAUSE, "Volgende" to RoadAction.NEXT,
			"Vorige" to RoadAction.PREVIOUS)
		menu.press(playing = true)
		assertFalse(menu.labels.any { it in controls || it == "Afspelen" })
		menu.close()
		for ((label, action) in controls) {
			menu.press(song = true, playing = true)
			assertEquals(RoadCommand(action), menu.choose(label))
		}
		menu.press(exploring = true, song = true)
		assertEquals(RoadCommand(RoadAction.PLAY), menu.choose("Afspelen"))
	}

	@Test fun aPauseRowNeverBecomesPlayWhenSpotifyPausesWhileTheMenuIsOpen() {
		menu.press(song = true, playing = true)
		menu.rotate(menu.labels.indexOf("Pauzeren"))
		assertEquals(RoadCommand(RoadAction.PAUSE), menu.press(song = true, playing = false))
	}

	@Test fun stopDefaultsToCancelAndRequiresDeliberateConfirmationInBothModes() {
		for (exploring in listOf(false, true)) {
			val stop = if (exploring) "Kaart sluiten" else "Stop route"
			menu.press(exploring)
			assertNull(menu.choose(stop))
			assertEquals("Annuleren", menu.labels[menu.selected])
			assertNull(menu.press())
			assertTrue(menu.labels.isEmpty())
			menu.press(exploring)
			assertNull(menu.choose(stop))
			menu.rotate(1)
			assertEquals(RoadCommand(RoadAction.STOP), menu.press())
			assertTrue(menu.labels.isEmpty())
		}
	}

	@Test fun exploreWithoutDestinationHasNoRouteActions() {
		menu.press()
		assertEquals(RoadCommand(RoadAction.EXPLORE), menu.choose("Rijden zonder bestemming"))
		assertNull(menu.press(exploring = true, choices = listOf("Snelste", "Via A2")))
		assertEquals(listOf("Noorden boven", "Kaart sluiten", "Terug"), menu.labels)
	}

	@Test fun destinationsKeepTheFullLabelAndOriginalPointUntilExplicitlyConfirmed() {
		val en = RoadMenu(false)
		for (target in listOf(home, recent)) {
			val saved = mutableListOf(home, recent)
			assertNull(en.press(exploring = true, places = saved))
			saved.reverse()
			assertNull(en.choose(target.label))
			assertEquals("Cancel", en.labels[en.selected])
			assertEquals("Navigate to ${target.label}", en.labels[1])
			en.rotate(1)
			assertEquals(RoadCommand(RoadAction.DESTINATION, place = target), en.press())
			assertTrue(en.labels.isEmpty())
		}
	}

	@Test fun cancellingOrHidingClearsThePendingDestination() {
		menu.press(exploring = true, places = listOf(home))
		assertNull(menu.choose(home.label))
		assertEquals("Navigeer naar Thuis", menu.labels[1])
		assertNull(menu.press())
		assertTrue(menu.labels.isEmpty())
		menu.press(exploring = true, places = listOf(home))
		assertNull(menu.choose(home.label))
		menu.rotate(1)
		menu.close()
		assertEquals(0, menu.selected)
		assertNull(menu.press())
		assertEquals(RoadCommand(RoadAction.REPEAT), menu.press())
	}

	@Test fun invalidOrUnnamedPlacesAreNotSelectable() {
		menu.press(exploring = true, places = listOf(home.copy(label = " "), recent.copy(point = RoutePoint(91.0, 0.0))))
		assertEquals(listOf("Noorden boven", "Kaart sluiten", "Terug"), menu.labels)
	}
}