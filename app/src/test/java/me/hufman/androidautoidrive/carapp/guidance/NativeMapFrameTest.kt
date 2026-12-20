package me.hufman.androidautoidrive.carapp.guidance

import android.graphics.Bitmap
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.mock

class NativeMapFrameTest {
	@Test fun onlyNativeMapUsesTheFullMiniDisplay() {
		assertEquals(MapRect(0, 0, 800, 480), mapRect(1000, 520, 800, 480, native = true))
		assertEquals(MapRect(0, 32, 800, 416), mapRect(1000, 520, 800, 480, native = false))
		assertEquals(MapRect(0, 0, 1000, 520), mapRect(800, 480, 1000, 520, native = true))
	}

	@Test fun largeAspectDifferencesStillFitWithoutCropping() {
		assertEquals(MapRect(0, 40, 800, 400), mapRect(1000, 500, 800, 480, native = true))
		assertEquals(MapRect(200, 0, 800, 480), mapRect(800, 480, 1200, 480, native = true))
	}

	@Test fun aReconnectedDisplayCannotReplayAFormerMenu() {
		assertFalse(canReplayMap("car", "new", false))
		assertFalse(canReplayMap("car", "car", true))
		assertTrue(canReplayMap("new", "new", false))
	}

	@Test fun focusLossCanDismissBetweenFramesButNotAcrossOwners() {
		assertTrue(ownsMapSession("car", "car"))
		assertFalse(ownsMapSession(null, null))
		assertFalse(ownsMapSession("old", "new"))
	}

	@Test fun onlyTheCurrentSessionsOwnRoadBitmapMayEnableControls() {
		val road = mock<Bitmap>()
		val shared = mock<Bitmap>()
		assertTrue(isNativeFrame("car", "car", road, road))
		assertFalse(isNativeFrame("car", "car", shared, road))
		assertFalse(isNativeFrame("old", "car", road, road))
		assertFalse(isNativeFrame(null, null, road, road))
		assertFalse(isNativeFrame("car", "car", null, null))
	}
}