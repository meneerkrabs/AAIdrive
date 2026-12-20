package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.projection.MapOutput
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadAutoMapTest {
    private val session = RoadAutoMapGate.Session()
    private var gate = RoadAutoMapGate(session)

    private fun event(output: MapOutput, owner: String? = "mini-1", resumed: Boolean = true,
                      enabled: Boolean = true, attached: Boolean = true, permission: Boolean = true,
                      sharing: Boolean = false, active: Boolean = false) =
        gate.accept(output, owner, resumed, enabled, attached, permission, sharing, active)

    @Test fun gpsOffDoesNotConsumeAnEligibleReopening() {
        assertFalse(event(MapOutput.CLOSED))
        assertFalse(gate.accept(MapOutput.READY, "mini-1", true, true, true, true, false, false, gps = false))
        assertFalse(event(MapOutput.READY))
        assertFalse(event(MapOutput.CLOSED))
        assertTrue(event(MapOutput.READY))
    }

    @Test fun onlyFreshOpenForTheSameAttachedSessionCanStart() {
        assertFalse(event(MapOutput.READY))
        assertFalse(event(MapOutput.CLOSED))
        assertFalse(event(MapOutput.READY, "mini-2"))
        assertFalse(event(MapOutput.CLOSED, null))
        assertFalse(event(MapOutput.READY, null))
        assertFalse(event(MapOutput.CLOSED, "mini-2"))
        assertTrue(event(MapOutput.READY, "mini-2"))
    }

    @Test fun pauseAndRecreationDiscardTheOpeningEdge() {
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY, resumed = false))
        assertFalse(event(MapOutput.READY))
        event(MapOutput.CLOSED)
        gate.resetWindow()
        assertFalse(event(MapOutput.READY))
        event(MapOutput.CLOSED)
        assertTrue(event(MapOutput.READY))
    }

    @Test fun stopAndFocusChangesCannotRestartUntilANewSession() {
        event(MapOutput.CLOSED)
        assertTrue(event(MapOutput.READY))
        gate = RoadAutoMapGate(session)
        assertFalse(event(MapOutput.READY))
        event(MapOutput.OFFLINE, null)
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY))
        event(MapOutput.CLOSED, "mini-2")
        assertTrue(event(MapOutput.READY, "mini-2"))
    }

    @Test fun manualNavigationAlsoConsumesTheSessionBeforeStop() {
        event(MapOutput.CLOSED, active = true)
        assertFalse(event(MapOutput.READY, active = true))
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY))
    }

    @Test fun consentMustPrecedeOpeningAndFailuresNeverQueueAStart() {
        event(MapOutput.CLOSED, enabled = false)
        assertFalse(event(MapOutput.READY))
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY, enabled = false))
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY, attached = false))
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY, permission = false))
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.READY, sharing = true))
        assertFalse(event(MapOutput.READY))
        event(MapOutput.CLOSED)
        assertFalse(event(MapOutput.ERROR))
        assertFalse(event(MapOutput.READY))
    }
}