package me.hufman.androidautoidrive.projection

import android.graphics.Bitmap
import kotlinx.coroutines.flow.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

internal enum class MapOutput { OFFLINE, CLOSED, READY, ERROR }

/** Synchronous replay, including null. Listeners should enqueue rendering, not block delivery. */
object MapFrames {
	@Volatile internal var owner: String? = null
		private set

	// Keep only the active display's status flow, never a service or screen reference.
	private val offline = MutableStateFlow(MapOutput.OFFLINE)
	private val currentOutput = MutableStateFlow<StateFlow<MapOutput>>(offline)
	@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
	internal val output: Flow<MapOutput> = currentOutput.flatMapLatest { it }

	@Synchronized internal fun connect(output: StateFlow<MapOutput> = offline): String {
		currentOutput.value = output
		val id = java.util.UUID.randomUUID().toString()
		owner = id
		publish(null)
		return id
	}

	@Synchronized internal fun disconnect(id: String): Boolean {
		if (id != owner) return false
		owner = null
		currentOutput.value = offline
		publish(null)
		return true
	}

	@Synchronized internal fun send(id: String, frame: Bitmap?): Boolean {
		if (id != owner) return false
		publish(frame)
		return true
	}

	private var latest: Bitmap? = null
	private val listeners = mutableSetOf<(Bitmap?) -> Unit>()

	@Synchronized fun subscribe(listener: (Bitmap?) -> Unit) {
		listeners.add(listener)
		listener(latest)
	}

	@Synchronized fun unsubscribe(listener: (Bitmap?) -> Unit) {
		listeners.remove(listener)
	}

	@Synchronized internal fun publish(frame: Bitmap?) {
		latest = frame
		for (listener in listeners.toList()) {
			if (listener !in listeners) continue
			try {
				listener(frame)
			} catch (_: RuntimeException) {
				// A failed renderer must not prevent other renderers from clearing.
				listeners.remove(listener)
			}
		}
	}
}

internal fun captureSize(width: Int, height: Int): Pair<Int, Int> {
	require(width > 0 && height > 0)
	val scale = minOf(1.0, 1000.0 / maxOf(width, height))
	return maxOf(1, (width * scale).roundToInt()) to maxOf(1, (height * scale).roundToInt())
}

/** Read RGBA as a big-endian word so rotation puts alpha first. No padding after the last row is assumed. */
internal fun argbPixels(buffer: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int): IntArray {
	val pixels = IntArray(width * height)
	val rgba = buffer.duplicate().order(ByteOrder.BIG_ENDIAN)
	for (y in 0 until height) {
		var offset = rgba.position() + y * rowStride
		for (x in 0 until width) {
			pixels[y * width + x] = Integer.rotateRight(rgba.getInt(offset), 8)
			offset += pixelStride
		}
	}
	return pixels
}

/** Leave frames queued for acquireLatestImage at the deadline, even if no more arrive. */
internal class FrameGate {
	private var pending = false
	private var next = 0L

	fun request(now: Long): Long? {
		if (pending) return null
		pending = true
		return maxOf(0L, next - now)
	}

	fun read(now: Long) {
		pending = false
		next = now + 250L
	}
}
