package me.hufman.androidautoidrive.projection

import android.graphics.Bitmap
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import java.nio.ByteBuffer

class MapFramesTest {
	@get:Rule val executor = InstantTaskExecutorRule()

	@Test fun serviceApiDoesNotStartOnUnsupportedSdk() {
		val context = mock<android.content.Context>()
		val start: (android.content.Context, android.content.Intent, String) -> Unit = MapProjectionService.Companion::start
		val stop: (android.content.Context) -> Unit = MapProjectionService.Companion::stop
		assertTrue(android.os.Build.VERSION.SDK_INT < 34)
		start(context, mock(), "not-connected")
		verifyNoInteractions(context)
		stop(context)
		org.mockito.kotlin.verify(context).stopService(org.mockito.kotlin.any())
	}

	@Test fun reconnectRejectsOldFramesAndLateDisconnect() {
		val old = MapFrames.connect()
		val secret = mock<Bitmap>()
		MapFrames.send(old, secret)
		val next = MapFrames.connect()
		val observed = mutableListOf<Bitmap?>()
		val record: (Bitmap?) -> Unit = { observed.add(it) }
		try {
			MapFrames.subscribe(record)
			assertEquals(listOf<Bitmap?>(null), observed)
			assertFalse(MapFrames.disconnect(old))
			assertFalse(MapFrames.send(old, secret))
			assertTrue(MapFrames.send(next, secret))
			assertTrue(MapFrames.disconnect(next))
			assertFalse(MapFrames.send(next, secret))
			assertEquals(listOf(null, secret, null), observed)
		} finally {
			MapFrames.unsubscribe(record)
			MapFrames.disconnect(next)
		}
	}

	@Test fun replayClearAndRemove() {
		assertEquals(false, MapProjectionService.active.value)
		val frame = mock<Bitmap>()
		val events = mutableListOf<Bitmap?>()
		val listener: (Bitmap?) -> Unit = { events.add(it) }
		try {
			MapFrames.publish(frame)
			MapFrames.subscribe(listener)
			MapFrames.publish(null)
			MapFrames.unsubscribe(listener)
			MapFrames.publish(frame)
			assertEquals(listOf(frame, null), events)
			MapFrames.publish(null)
			MapFrames.subscribe(listener)
			assertEquals(listOf(frame, null, null), events)
			verifyNoInteractions(frame)
		} finally {
			MapFrames.unsubscribe(listener)
			MapFrames.publish(null)
		}
	}

	@Test fun boundedAspect() {
		assertEquals(500 to 1000, captureSize(1080, 2160))
		assertEquals(1000 to 563, captureSize(1920, 1080))
		assertEquals(320 to 640, captureSize(320, 640))
	}

	@Test fun skipsRowPaddingIncludingShortLastRow() {
		val bytes = ByteBuffer.wrap(byteArrayOf(1,2,3,4, 5,6,7,8, 0,0,0,0, 9,10,11,12, 13,14,15,16))
		assertArrayEquals(intArrayOf(0x04010203, 0x08050607, 0x0c090a0b, 0x100d0e0f),
				argbPixels(bytes, 2, 2, 12, 4))
	}

	@Test fun burstSchedulesOneTrailingReadEvenIfStreamStops() {
		val gate = FrameGate()
		assertEquals(0L, gate.request(1000))
		gate.read(1000)
		assertEquals(249L, gate.request(1001))
		assertNull(gate.request(1170))
		gate.read(1250)
		assertEquals(0L, gate.request(1600))
	}
}
