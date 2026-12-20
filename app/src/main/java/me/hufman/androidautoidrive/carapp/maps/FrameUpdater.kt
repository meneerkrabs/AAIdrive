package me.hufman.androidautoidrive.carapp.maps

import android.os.Handler
import android.util.Log
import de.bmw.idrive.BMWRemoting
import io.bimmergestalt.idriveconnectkit.rhmi.RHMIModel

interface FrameModeListener {
	fun onResume()
	fun onPause()
}

class FrameUpdater(val display: VirtualDisplayScreenCapture, val modeListener: FrameModeListener?) {
	@Volatile private var window: Window? = null
	private var handler: Handler? = null
	private var stopped = false

	@Synchronized fun start(handler: Handler) {
		if (stopped || this.handler != null) return
		this.handler = handler
		display.registerImageListener { window?.onImageAvailable() }
		window?.schedule(0)
	}

	@Synchronized fun shutDown() {
		stopped = true
		window?.cancel()
		window = null
		handler = null
		display.registerImageListener(null)
	}

	@Synchronized fun showWindow(width: Int, height: Int, destination: RHMIModel) {
		if (stopped) return
		window?.cancel()
		Log.i(TAG, "Changing map mode to $width x $height")
		display.changeImageSize(width, height)
		val next = Window(destination, width, height)
		window = next
		// Allow a fresh render first, but also pick up an already buffered image.
		next.schedule(16, fallback = true)
		modeListener?.onResume()
	}

	@Synchronized fun hideWindow(destination: RHMIModel) {
		if (window?.destination == destination) {
			window?.cancel()
			window = null
			modeListener?.onPause()
		}
	}

	// The UI callback only touches the queue lock, never waits for a car write.
	private inner class Window(val destination: RHMIModel, width: Int, height: Int): Runnable {
		private val intervalMs = when {
			width.toLong() * height >= 400_000 -> 150L
			width.toLong() * height >= 100_000 -> 80L
			else -> 40L
		}
		private var pending = false
		private var cancelled = false

		@Synchronized fun onImageAvailable() {
			if (!pending) schedule(0)
		}

		@Synchronized fun schedule(delayMs: Long, fallback: Boolean = false) {
			if (cancelled) return
			val target = handler ?: return
			target.removeCallbacks(this)
			pending = target.postDelayed(this, delayMs) && !fallback
		}

		@Synchronized fun cancel() {
			cancelled = true
			handler?.removeCallbacks(this)
		}

		override fun run() {
			synchronized(this) {
				if (cancelled) return
				pending = false
			}
			val bitmap = display.getFrame() ?: return // wait for the next notification
			if (window !== this) return
			val data = display.compressBitmap(bitmap)
			synchronized(this@FrameUpdater) {
				if (window !== this) return
				sendImage(destination, data)
			}
			// Pace from completion, not enqueue time. Budget 256 bytes/ms of image data.
			val transferMs = (data.size + 255L) / 256
			schedule(maxOf(intervalMs, transferMs))
		}
	}

	private fun sendImage(destination: RHMIModel, imageData: ByteArray) {
		try {
			if (destination is RHMIModel.RaImageModel) {
				destination.value = imageData
			} else if (destination is RHMIModel.RaListModel) {
				val list = RHMIModel.RaListModel.RHMIListConcrete(1)
				list.addRow(arrayOf(BMWRemoting.RHMIResourceData(BMWRemoting.RHMIResourceType.IMAGEDATA, imageData)))
				destination.value = list
			}
		} catch (e: RuntimeException) {
		} catch (e: org.apache.etch.util.TimeoutException) {
			// don't crash if the phone is unplugged during a frame update
		}
	}
}