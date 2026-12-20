package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RoadPlacesTest {
    @get:Rule val folder = TemporaryFolder()
    private fun store() = RoadPlaces(folder.root)
    private fun place(n: Int) = RoadPlace("Straat $n, België", RoutePoint(51.0 + n / 100.0, 4.0))

    @Test fun exactAliasesOnlyAndNeverGeocodeAnUnsetShortcut() {
        for (alias in listOf(" home ", "HUIS", "Thuis", "navigeer naar thuis")) {
            assertEquals(RoadShortcut.HOME, RoadShortcut.parse(RoadPolicy.destination(alias)))
        }
        assertEquals(RoadShortcut.WORK, RoadShortcut.parse(" werk "))
        assertEquals(RoadShortcut.WORK, RoadShortcut.parse("WORK"))
        assertNull(RoadShortcut.parse("Huis ter Heide"))
        assertNull(RoadShortcut.parse("Workum"))
        assertNull(store().home())
    }

    @Test fun editingAShortcutDoesNotConfirmARouteOrChangeTheOtherShortcut() {
        val places = store()
        places.save(RoadShortcut.HOME, place(1))
        places.save(RoadShortcut.WORK, place(2))
        places.save(RoadShortcut.HOME, place(3))
        assertEquals(place(3), store().home())
        assertEquals(place(2), store().work())
        assertTrue(store().recent().isEmpty())
    }

    @Test fun recentIsBoundedNewestFirstAndDeduplicatedByPointAcrossReopens() {
        (1..9).forEach { store().remember(place(it)) }
        val renamed = place(7).copy(label = "Café | Centrum")
        store().remember(renamed)
        assertEquals(listOf(renamed, place(9), place(8), place(6), place(5)), store().recent())
    }

    @Test fun clearingHistoryCanKeepShortcutsButClearRemovesEverything() {
        val places = store()
        places.save(RoadShortcut.HOME, place(1))
        places.save(RoadShortcut.WORK, place(2))
        places.remember(place(3))
        places.clearRecent()
        assertTrue(store().recent().isEmpty())
        assertEquals(place(1), store().home())
        places.remember(place(4))
        places.clear()
        assertTrue(store().recent().isEmpty())
        assertNull(store().home())
        assertNull(store().work())
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    @Test fun invalidInputAndTruncatedStorageCannotProduceADestination() {
        val places = store()
        places.remember(place(1).copy(point = RoutePoint(Double.NaN, 0.0)))
        places.save(RoadShortcut.WORK, place(2).copy(label = " "))
        assertTrue(store().recent().isEmpty())
        assertNull(store().work())
        places.remember(place(3))
        folder.root.listFiles()!!.single().writeBytes(byteArrayOf(1, 2))
        assertTrue(store().recent().isEmpty())
        store().remember(place(4))
        assertEquals(listOf(place(4)), store().recent())
    }
}