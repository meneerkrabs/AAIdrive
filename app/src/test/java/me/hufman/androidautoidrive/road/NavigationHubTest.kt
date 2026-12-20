package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.maps.LatLong
import me.hufman.androidautoidrive.maps.MapResult
import me.hufman.androidautoidrive.phoneui.fragments.NavigationHub
import me.hufman.androidautoidrive.projection.MapOutput
import org.junit.Assert.*
import org.junit.Test

class NavigationHubTest {
    private val place = MapResult("1", "Station", "Utrecht", LatLong(52.09, 5.12))

    @Test fun onlyAnUneditedSelectionUsesCoordinates() {
        assertEquals("52.09,5.12", NavigationHub.destination(place.toString(), place))
        assertEquals("Utrecht A&B", NavigationHub.destination("Utrecht A&B", place))
        assertEquals("", NavigationHub.destination("", place))
    }

    @Test fun preserveTypedTextAndPlacesWithoutCoordinates() {
        val suggestion = place.copy(location = null)
        assertEquals(suggestion.toString(), NavigationHub.destination(suggestion.toString(), suggestion))
        assertEquals("52.09, 5.12", NavigationHub.destination("52.09, 5.12", null))
    }

    @Test fun waitingIsOnlyAFallbackWithoutLiveMapStatus() {
        assertTrue(NavigationHub.showWaiting(MapOutput.OFFLINE, connected = false, hasPanel = false))
        assertFalse(NavigationHub.showWaiting(MapOutput.OFFLINE, connected = true, hasPanel = false))
        assertFalse(NavigationHub.showWaiting(MapOutput.OFFLINE, connected = false, hasPanel = true))
        for (output in listOf(MapOutput.CLOSED, MapOutput.READY, MapOutput.ERROR)) {
            assertFalse(NavigationHub.showWaiting(output, connected = false, hasPanel = false))
            assertFalse(NavigationHub.showWaiting(output, connected = false, hasPanel = true))
        }
    }
}