package me.hufman.androidautoidrive.carapp.maps

import android.graphics.Bitmap
import android.media.ImageReader
import android.os.Handler
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIModel
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*

class MapFrameUpdaterTest {
	private val display = mock<VirtualDisplayScreenCapture>()
	private val handler = mock<Handler>()
	private val destination = mock<RHMIModel.RaImageModel>()
	private val updater = FrameUpdater(display, null)
	private val bitmap = mock<Bitmap>()
	private val listener: ImageReader.OnImageAvailableListener
	private val queue = mutableMapOf<Runnable, Long>()

	init {
		whenever(handler.postDelayed(any(), any())).thenAnswer {
			assertNull(queue.put(it.getArgument(0), it.getArgument(1)))
			true
		}
		doAnswer { queue.remove(it.getArgument<Runnable>(0)) }.whenever(handler).removeCallbacks(any())
		whenever(display.getFrame()).thenReturn(bitmap)
		whenever(display.compressBitmap(bitmap)).thenReturn(ByteArray(1024))
		updater.start(handler)
		val callbacks = argumentCaptor<ImageReader.OnImageAvailableListener>()
		verify(display).registerImageListener(callbacks.capture())
		listener = callbacks.firstValue
	}

	private fun runNext() {
		val task = queue.keys.single()
		queue.remove(task)
		task.run()
	}

	@Test fun hiddenWindowsIgnoreCallbacksAndQueuedWork() {
		listener.onImageAvailable(null)
		assertTrue(queue.isEmpty())
		updater.showWindow(1280, 480, destination)
		val stale = queue.keys.single()
		updater.hideWindow(destination)
		listener.onImageAvailable(null)
		stale.run()
		assertTrue(queue.isEmpty())
		verify(display, never()).getFrame()
	}

	@Test fun wideFramesCoalesceBurstsAndBackOffForLargePayloads() {
		updater.showWindow(1280, 480, destination)
		runNext()
		val delay = queue.values.single()
		assertTrue(delay >= 100)
		clearInvocations(handler)
		repeat(50) { listener.onImageAvailable(null) }
		verifyNoInteractions(handler)
		verify(display).getFrame()
		whenever(display.compressBitmap(bitmap)).thenReturn(ByteArray(128 * 1024))
		runNext()
		assertTrue(queue.values.single() > delay)
		updater.showWindow(350, 90, destination)
		whenever(display.compressBitmap(bitmap)).thenReturn(ByteArray(1024))
		runNext()
		assertTrue(queue.values.single() < delay)
	}

	@Test fun emptyReaderWaitsForNotificationAndSendsPreview() {
		val preview = mock<RHMIModel.RaListModel>()
		updater.showWindow(350, 90, preview)
		whenever(display.getFrame()).thenReturn(null, bitmap)
		runNext()
		assertTrue(queue.isEmpty())
		listener.onImageAvailable(null)
		assertEquals(0L, queue.values.single())
		runNext()
		verify(preview).value = any()
	}

	@Test fun replacementDuringCompressionOnlySendsNewWindow() {
		val replacement = mock<RHMIModel.RaImageModel>()
		val bytes = ByteArray(1024)
		updater.showWindow(1280, 480, destination)
		whenever(display.compressBitmap(bitmap)).thenAnswer {
			updater.showWindow(743, 480, replacement)
			updater.hideWindow(destination)
			ByteArray(512)
		}.thenReturn(bytes)
		runNext()
		verifyNoInteractions(destination, replacement)
		runNext()
		verify(replacement).value = bytes
	}

	@Test fun shutdownDuringCompressionDiscardsFrameAndDoesNotRearm() {
		updater.showWindow(1280, 480, destination)
		whenever(display.compressBitmap(bitmap)).thenAnswer {
			updater.shutDown()
			ByteArray(1024)
		}
		runNext()
		listener.onImageAvailable(null)
		verifyNoInteractions(destination)
		assertTrue(queue.isEmpty())
	}
}
