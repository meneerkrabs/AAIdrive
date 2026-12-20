package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Test

class RoadSessionTest {
    private val start = RoadFix(RoutePoint(52.0, 5.0), 5.0, 1000L)
    private val end = RoutePoint(52.1, 5.1)

    @Test fun onlyExplicitConfirmationLeavesExploreAndCannotReplaceAnActiveDestination() {
        val session = RoadSession(null)
        val token = session.revision
        session.observe(start, 1000)
        assertTrue(session.exploring)
        assertNull(session.destination)
        assertFalse(session.confirm(RoutePoint(Double.NaN, 0.0)))
        assertEquals(token, session.revision)
        assertTrue(session.confirm(end))
        assertFalse(session.exploring)
        assertNotEquals(token, session.revision)
        assertFalse(session.confirm(start.point))
        assertEquals(end, session.destination)
        session.explore()
        assertNull(session.destination)
        assertTrue(session.exploring)
    }

    private fun departure() = RoadSession(end).apply { depart(start) }

    @Test fun onlyValidChangesInvalidateQueuedControlsAndDoNotRestartTheClock() {
        val session = departure()
        val token = session.revision
        assertFalse(session.select(-1, 2, start, 1100))
        assertFalse(session.select(2, 2, start, 1100))
        assertFalse(session.select(0, 2, start, 1100))
        assertEquals(token, session.revision)
        assertTrue(session.select(1, 2, start, 1100))
        assertEquals(1, session.choice)
        assertNotEquals(token, session.revision)
        assertFalse(session.select(0, 2, start.copy(elapsedMs = 62_000), 62_000))
    }

    @Test fun movementWhileLoadingPermanentlyClosesDepartureEvenIfDriverReturns() {
        val session = departure()
        session.observe(start.copy(point = RoutePoint(52.001, 5.0), elapsedMs = 6000), 6000)
        assertFalse(session.select(1, 2, start.copy(elapsedMs = 9000), 9000))
    }

    @Test fun selectionRechecksFreshnessAndProximityAtClickAndNeverSurvivesExplore() {
        assertFalse(departure().select(1, 2, start, 16_001))
        assertFalse(departure().select(1, 2, start.copy(speed = 12.0), 1100))
        assertFalse(departure().select(1, 2, start.copy(accuracy = 45.0), 1100))
        assertFalse(departure().select(1, 2, start.copy(point = end), 1100))
        val session = departure()
        session.explore()
        assertFalse(session.select(1, 2, start, 1100))
        assertFalse(session.atDeparture)
    }

    @Test fun menuExpiresTwelveSecondsAfterLastInteractionNotFirstOpen() {
        val session = RoadSession(null)
        session.touchMenu(1000)
        session.touchMenu(9000)
        assertFalse(session.menuExpired(20_999))
        assertTrue(session.menuExpired(21_000))
    }
}