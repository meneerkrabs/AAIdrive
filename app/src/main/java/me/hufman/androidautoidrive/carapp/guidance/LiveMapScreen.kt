package me.hufman.androidautoidrive.carapp.guidance

import android.graphics.*
import android.os.Handler
import me.hufman.androidautoidrive.road.RoadService
import me.hufman.androidautoidrive.projection.MapFrames
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

internal data class MapRect(val x: Int, val y: Int, val width: Int, val height: Int)

// Fit rather than crop: the next maneuver and ETA sit at opposite edges of a phone screen.
internal fun mapRect(w: Int, h: Int, width: Int, height: Int): MapRect {
	val scale = minOf(width.toDouble() / w, height.toDouble() / h)
	val x = (w * scale).roundToInt().coerceIn(1, width)
	val y = (h * scale).roundToInt().coerceIn(1, height)
	return MapRect((width - x) / 2, (height - y) / 2, x, y)
}

/** Never block the capture thread waiting for the car. Keep at most one update queued. */
internal class LiveMapScreen(private val handler: Handler, private val hint: String) {
	@Volatile private var current: Bitmap? = null
	@Volatile private var target: GuidanceApp? = null
	private var session: String? = null
	private var enabled = false
	private val refresh = Runnable {
		val app = target ?: return@Runnable
		val native = current != null && RoadService.active
		if (native != enabled) {
			enabled = native
			if (native) app.setMapControls({ RoadService.zoom(it) }, { RoadService.repeatTurn() })
			else app.clearMapControls()
		}
		app.refresh(clear = current == null)
	}
	private val receive: (Bitmap?) -> Unit = { image ->
		if (target != null && (image == null || session == MapFrames.owner)) {
			current = image
			if (image == null) target?.invalidate()
			handler.removeCallbacks(refresh)
			handler.post(refresh)
		}
	}

	fun attach(app: GuidanceApp) {
		session = MapFrames.connect(app.output)
		target = app
		MapFrames.subscribe(receive)
		RoadService.replay(session)
	}

	fun close(): Boolean {
		val app = target
		target = null
		MapFrames.unsubscribe(receive)
		handler.removeCallbacks(refresh)
		current = null
		val released = session?.let { MapFrames.disconnect(it) } == true
		session = null
		app?.invalidate()
		app?.refresh(clear = true)
		app?.disconnect()
		return released
	}

	fun render(width: Int, height: Int): ByteArray {
		val frame = current
		val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
		try {
			val canvas = Canvas(output)
			canvas.drawColor(Color.BLACK)
			val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
			if (frame == null) {
				paint.color = Color.WHITE
				paint.textAlign = Paint.Align.CENTER
				paint.textSize = minOf(height / 13f, width / 23f)
				val lines = hint.lines()
				lines.forEachIndexed { index, text ->
					canvas.drawText(text, width / 2f, height / 2f + (index - (lines.size - 1) / 2f) * paint.textSize * 1.5f, paint)
				}
			} else {
				val box = mapRect(frame.width, frame.height, width, height)
				canvas.drawBitmap(frame, null, Rect(box.x, box.y, box.x + box.width, box.y + box.height), paint)
			}
			return ByteArrayOutputStream().use { out ->
				check(output.compress(Bitmap.CompressFormat.JPEG, 73, out))
				out.toByteArray()
			}
		} finally {
			output.recycle()
		}
	}
}
