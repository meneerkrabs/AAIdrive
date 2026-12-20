package me.hufman.androidautoidrive.road

import org.junit.Assert.*
import org.junit.Test

class RoadConfirmationTest {
	@Test fun onlyExplicitAnswersInThePromptLanguage() {
		assertEquals(true, confirmationAnswer(" JA ", .94f, true))
		assertEquals(true, confirmationAnswer("start navigatie", .9f, true))
		assertEquals(true, confirmationAnswer("Yes", .9f, false))
		assertEquals(true, confirmationAnswer("start navigation", 1f, false))
		assertEquals(false, confirmationAnswer("nee", .9f, true))
		assertEquals(false, confirmationAnswer("no", .9f, false))
		assertNull(confirmationAnswer("ja", .95f, false))
		assertNull(confirmationAnswer("yes", .95f, true))
	}

	@Test fun noGuessingFromFragmentsAlternativesOrUnreliableScores() {
		for (nl in listOf(true, false)) {
			assertEquals(true, confirmationAnswer("start", .95f, nl))
			for (phrase in listOf("", "ja nee", "niet starten", "ja misschien", "yes?", "yes but no",
				"don't start", "maybe", "sure", "oui", "sí", "start later")) {
				assertNull(phrase, confirmationAnswer(phrase, .99f, nl))
			}
			for (score in listOf(null, -1f, .5f, Float.NaN, 1.1f)) {
				assertNull(confirmationAnswer("start", score, nl))
			}
		}
	}

	@Test fun replacedPromptCannotLaunchAndResultIsConsumedOnce() {
		val turn = ConfirmationTurn()
		val old = turn.begin()!!
		val current = turn.begin()!!
		assertFalse(turn.listen(old))
		assertTrue(turn.listen(current))
		assertFalse(turn.listen(current))
		assertSame(current, turn.takeResult())
		assertNull(turn.takeResult())
		turn.cancel()
		assertFalse(turn.active(current))
	}

	@Test fun lateAnswerExpiresEvenIfMainThreadTimerHasNotRun() {
		var now = 100L
		val turn = ConfirmationTurn { now }
		val prompt = turn.begin()!!
		assertTrue(turn.listen(prompt))
		now += 60_000L
		assertFalse(turn.active(prompt))
		assertNull(turn.takeResult())
	}

	@Test fun cancelledOrTimedOutLaunchMustDrainBeforeAnotherTurn() {
		val turn = ConfirmationTurn()
		assertTrue(turn.listen(turn.begin()!!))
		turn.cancel()
		assertNull(turn.begin())
		assertNull(turn.takeResult())
		assertNotNull(turn.begin())
		assertNull(ConfirmationTurn().takeResult())
	}
}