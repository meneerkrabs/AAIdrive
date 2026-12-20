package me.hufman.androidautoidrive.carapp.guidance

import android.graphics.*
import android.os.Handler
import me.hufman.androidautoidrive.road.RoadService
import me.hufman.androidautoidrive.projection.MapFrames
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

internal data class MapRect(val x: Int, val y: Int, val width: Int, val height: Int)

internal fun ownsMapSession(session: String?, owner: String?) = session != null && session == owner

internal fun canReplayMap(session: String?, owner: String?, menu: Boolean) = ownsMapSession(session, owner) && !menu

// Sharing and navigation use the same bus. Only RoadService publishes its exact UI bitmap.
internal fun isNativeFrame(session: String?, owner: String?, frame: Bitmap?, roadFrame: Bitmap?) =
		ownsMapSession(session, owner) && frame != null && frame === roadFrame

// Fit rather than crop. Only native artwork tolerates a small difference in axis scales.
internal fun mapRect(w: Int, h: Int, width: Int, height: Int, native: Boolean = false): MapRect {
	val sx = width.toDouble() / w
	val sy = height.toDouble() / h
	val scale = minOf(sx, sy)
	if (native && maxOf(sx, sy) <= scale * 1.16) return MapRect(0, 0, width, height)
	val x = (w * scale).roundToInt().coerceIn(1, width)
	val y = (h * scale).roundToInt().coerceIn(1, height)
	return MapRect((width - x) / 2, (height - y) / 2, x, y)
}

/** Never block the capture thread waiting for the car. Keep at most one update queued. */
internal class LiveMapScreen(private val handler: Handler, private val hint: String) {
	@Volatile private var current: Bitmap? = null
	@Volatile private var target: GuidanceApp? = null
	@Volatile private var session: String? = null
	private var enabled = false

	private fun native(frame: Bitmap?) = RoadService.active &&
			isNativeFrame(session, MapFrames.owner, frame, RoadService.ui.value?.frame)

	private val refresh = Runnable {
		val app = target ?: return@Runnable
		val enable = native(current)
		if (enable != enabled) {
			enabled = enable
			if (enable) {
				// A clear or session switch can precede the queued control detach.
				fun acceptsInput() = target === app && native(current)
				app.setMapControls(
						{ if (acceptsInput()) RoadService.turn(it) },
						{ if (acceptsInput()) RoadService.click() },
						{
							// Focus can change between the phone update and delivery of its bitmap.
							if (target === app && ownsMapSession(session, MapFrames.owner)) RoadService.hideMenu()
						})
			} else app.clearMapControls()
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
		// Only the screen that released the display may dismiss its road menu.
		if (released && MapFrames.owner == null && RoadService.active) RoadService.hideMenu()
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
				val box = mapRect(frame.width, frame.height, width, height, native(frame))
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