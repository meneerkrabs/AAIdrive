package me.hufman.androidautoidrive.road

import org.junit.Assert.*
import org.junit.Test

class ConfirmationLifecycleTest {
	private var now = 0L
	private val turn = ConfirmationTurn { now }
	private val replies = mutableListOf<Boolean?>()

	private fun deliver(postResumed: Boolean) {
		turn.deliverIfReady(postResumed) { replies.add(it) }
	}

	@Test fun onlyLiveRecognizerSurvivesStopAndReplyWaitsForPostResumeOnce() {
		val ticket = requireNotNull(turn.begin())
		assertFalse(turn.awaitingRecognizer)
		assertTrue(turn.listen(ticket))
		assertTrue(turn.awaitingRecognizer)
		turn.queueResult(true)
		assertFalse(turn.awaitingRecognizer)
		deliver(false)
		assertTrue(replies.isEmpty())
		deliver(true)
		deliver(true)
		assertEquals(listOf(true), replies)
	}

	@Test fun cancellationWhileListeningQuarantinesLateReply() {
		assertTrue(turn.listen(requireNotNull(turn.begin())))
		turn.cancel()
		assertFalse(turn.awaitingRecognizer)
		assertNull(turn.begin())
		turn.queueResult(true)
		assertNotNull(turn.begin())
		deliver(true)
		assertTrue(replies.isEmpty())
	}

	@Test fun editOrDismissBeforePostResumeDropsQueuedYes() {
		assertTrue(turn.listen(requireNotNull(turn.begin())))
		turn.queueResult(true)
		turn.cancel()
		assertTrue(turn.listen(requireNotNull(turn.begin())))
		deliver(true)
		assertTrue(replies.isEmpty())
		turn.queueResult(false)
		deliver(true)
		assertEquals(listOf(false), replies)
	}

	@Test fun expiryBeforePostResumeRequiresManualConfirmation() {
		val ticket = requireNotNull(turn.begin())
		assertTrue(turn.listen(ticket))
		turn.queueResult(true)
		now = ticket.deadline
		deliver(true)
		assertEquals(listOf<Boolean?>(null), replies)
	}

	@Test fun expiredRecognizerDoesNotKeepDialogAndRecreationInheritsNothing() {
		val ticket = requireNotNull(turn.begin())
		assertTrue(turn.listen(ticket))
		now = ticket.deadline
		assertFalse(turn.awaitingRecognizer)
		val recreated = ConfirmationTurn { now }
		recreated.queueResult(true)
		recreated.deliverIfReady(true) { fail("Unexpected inherited reply") }
	}

	@Test fun uncertainSpeechFallsBackToManualRatherThanYesOrNo() {
		assertTrue(turn.listen(requireNotNull(turn.begin())))
		turn.queueResult(confirmationAnswer("ja", null, true))
		deliver(true)
		assertEquals(listOf<Boolean?>(null), replies)
	}
}