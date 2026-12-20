package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class RoadStorageGuardTest {
    @get:Rule val folder = TemporaryFolder()
    private val place = RoadPlace("Test", RoutePoint(52.0, 5.0))

    @Test fun failedReadAbortsBeforeOpeningTheReplacementFile() {
        val places = RoadPlaces(folder.root)
        // A directory fails on open or read even when the tests run as root.
        folder.newFolder("road-places-v1")
        val temp = folder.newFile("road-places-v1.tmp").apply { writeText("untouched") }
        try {
            places.remember(place)
            fail("Expected a read failure")
        } catch (_: IOException) {
            assertTrue(temp.exists())
            assertEquals("untouched", temp.readText())
        }
        assertNull(places.home())
        assertNull(places.work())
        assertTrue(places.recent().isEmpty())
    }

    @Test fun invalidContentsCanStillBeReplaced() {
        val places = RoadPlaces(folder.root)
        val file = File(folder.root, "road-places-v1")
        for (invalid in listOf(byteArrayOf(1), byteArrayOf(0, 0, 6), byteArrayOf(1, 0, 1, -1))) {
            file.writeBytes(invalid)
            assertEquals(SavedPlaces(), places.snapshot())
            places.save(RoadShortcut.HOME, place)
            assertEquals(place, places.home())
        }
    }
}