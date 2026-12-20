package me.hufman.androidautoidrive.road

import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import me.hufman.androidautoidrive.drive.RoutePoint
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.snapshotter.MapSnapshot
import kotlin.math.*

private const val PANEL = 400
private const val MAP_WIDTH = 600
private const val MAP_HEIGHT = 486
// Circumscribe the viewport at every rotation, plus sampling and rounding slack.
private val MAP_RADIUS = ceil(hypot(MAP_WIDTH / 2.0, MAP_HEIGHT / 2.0)).toInt() + 2
private const val MARGIN = 250
internal val BASE_WIDTH = 2 * (MAP_RADIUS + MARGIN)
internal val BASE_HEIGHT = BASE_WIDTH

/** MapLibre uses 512 logical pixels per tile. Keep all deltas in double precision until drawing. */
internal class RoadProjection(val center: RoutePoint, val zoom: Double) {
	private val world = 512 * 2.0.pow(zoom)
	private fun mercator(lat: Double) = asinh(tan(Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))))
	private val north = mercator(center.lat)
	fun x(p: RoutePoint) = ((p.lon - center.lon + 540) % 360 - 180) * world / 360
	fun y(p: RoutePoint) = (north - mercator(p.lat)) * world / (2 * PI)
	private fun offset(p: RoutePoint) = max(abs(x(p)), abs(y(p)))
	fun refresh(p: RoutePoint, z: Double) = z != zoom || offset(p) >= MARGIN * 0.55
	fun canDraw(p: RoutePoint) = offset(p) < MARGIN - 1
	fun covers(p: RoutePoint, z: Double) = z == zoom && canDraw(p)
}

internal fun turnAngle(modifier: String) = when (modifier) {
	"uturn", "u-turn" -> -180
	"sharp right" -> 135
	"sharp left" -> -135
	"right" -> 90
	"left" -> -90
	"slight right" -> 45
	"slight left" -> -45
	else -> 0
}

internal fun RoadView.upcoming() = trip.legs.getOrNull(progress.leg)?.takeUnless {
	explore || alert.isNotBlank() || progress.offRoute || progress.reroute || progress.arrived
}

internal fun menuWindow(count: Int, selected: Int): IntRange {
	val rows = minOf(count, 5)
	val first = (selected - rows / 2).coerceIn(0, count - rows)
	return first until first + rows
}

internal fun roadLines(text: String, rows: Int, fits: (String) -> Int): List<String> = buildList {
	var rest = text.trim()
	while (rest.isNotEmpty() && size < rows) {
		val n = fits(rest)
		val stop = if (n == rest.length || size == rows - 1) rest.length else
			rest.lastIndexOf(' ', n).takeIf { it > 0 } ?: n
		add(rest.take(stop))
		rest = rest.drop(stop).trimStart()
	}
}

/** A fixed north-up base. Pan the bitmap and its cached route together, not the car marker. */
internal class RoadCanvas(val projection: RoadProjection, private val snapshot: MapSnapshot? = null) {
	private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		strokeJoin = Paint.Join.ROUND
		strokeCap = Paint.Cap.ROUND
	}
	private val font = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
	private val route = Path()
	private var trip: RoadTrip? = null
	private val nightFilter = ColorMatrixColorFilter(floatArrayOf(
		-0.76f, 0f, 0f, 0f, 212f,
		0f, -0.75f, 0f, 0f, 220f,
		0f, 0f, -0.72f, 0f, 226f,
		0f, 0f, 0f, 1f, 0f))

	private fun pixel(p: RoutePoint): PointF {
		if (snapshot == null) return PointF((BASE_WIDTH / 2 + projection.x(p)).toFloat(),
			(BASE_HEIGHT / 2 + projection.y(p)).toFloat())
		return snapshot.pixelForLatLng(LatLng(p.lat, p.lon)).also { check(it.x.isFinite() && it.y.isFinite()) }
	}

	private fun prepare(trip: RoadTrip) {
		if (this.trip === trip) return
		route.rewind()
		// Cheap outcodes skip distant points before crossing JNI; retain segments crossing the viewport.
		var previous: RoutePoint? = null
		var lastCode = 0
		var connected = false
		for (p in trip.path) {
			val x = projection.x(p)
			val code = when {
				x < -BASE_WIDTH / 2 - 12 -> 1
				x > BASE_WIDTH / 2 + 12 -> 2
				else -> {
					val y = projection.y(p)
					when {
						y < -BASE_HEIGHT / 2 - 12 -> 4
						y > BASE_HEIGHT / 2 + 12 -> 8
						else -> 0
					}
				}
			}
			if (previous != null && (lastCode and code) == 0 && abs(x - projection.x(previous)) <= 256 * 2.0.pow(projection.zoom)) {
				if (!connected) pixel(previous).let { route.moveTo(it.x, it.y) }
				pixel(p).let { route.lineTo(it.x, it.y) }
				connected = true
			} else connected = false
			previous = p
			lastCode = code
		}
		this.trip = trip
	}

	private fun paint(color: Int, width: Float = 0f): Paint = ink.apply {
		this.color = color
		style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL
		strokeWidth = width
	}

	fun draw(output: Bitmap, view: RoadView, focus: RoutePoint, dutch: Boolean, orientation: RoadOrientation) {
		val showRoute = !view.explore && view.trip.path.isNotEmpty()
		if (showRoute) prepare(view.trip)
		val car = pixel(focus)
		val c = Canvas(output)
		val night = view.night
		val panel = if (night) 0xff101b2c.toInt() else 0xff12345a.toInt()
		val blue = if (night) 0xff43adff.toInt() else 0xff1263ed.toInt()
		c.drawColor(panel)
		c.save()
		c.clipRect(PANEL, 0, 1000, MAP_HEIGHT)
		c.drawColor(if (night) 0xff202f40.toInt() else 0xffe6eef4.toInt())
		c.translate(PANEL + MAP_WIDTH / 2f, MAP_HEIGHT / 2f)
		c.save()
		c.rotate(-orientation.up.toFloat())
		c.translate(-car.x, -car.y)
		if (snapshot != null) {
			check(car.x >= MAP_RADIUS && car.x <= BASE_WIDTH - MAP_RADIUS &&
				car.y >= MAP_RADIUS && car.y <= BASE_HEIGHT - MAP_RADIUS)
			ink.colorFilter = if (night) nightFilter else null
			ink.isFilterBitmap = true
			c.drawBitmap(snapshot.bitmap, null, Rect(0, 0, BASE_WIDTH, BASE_HEIGHT), paint(Color.WHITE))
			ink.colorFilter = null
		}
		if (showRoute) {
			c.drawPath(route, paint(if (night) Color.BLACK else Color.WHITE, 17f))
			c.drawPath(route, paint(blue, 10f))
		}
		c.restore()
		c.drawCircle(0f, 0f, 27f, paint(0xff092c58.toInt()))
		c.drawCircle(0f, 0f, 27f, paint(Color.WHITE, 4f))
		if (orientation.marker != null) {
			c.rotate(orientation.marker.toFloat())
			c.drawPath(Path().apply {
				moveTo(0f, -21f); lineTo(15f, 15f); lineTo(0f, 8f); lineTo(-15f, 15f); close()
			}, paint(Color.WHITE))
		} else c.drawCircle(0f, 0f, 13f, paint(Color.WHITE))
		c.restore()
		if (view.menu.isNotEmpty()) c.menu(view, panel)
		else if (snapshot == null) {
			val status = if (showRoute) {
				if (dutch) "Alleen route" else "Route only"
			} else if (dutch) "Geen kaart" else "Map unavailable"
			c.drawRoundRect(416f, 16f, 680f, 62f, 12f, 12f, paint(panel))
			c.label(status, 431f, 48f, 234f, 26f)
		}
		c.label("© OpenStreetMap contributors · OpenFreeMap · OpenMapTiles", 412f, 510f, 576f, 18f)
		c.guidance(view, dutch)
	}

	private fun Canvas.menu(v: RoadView, panel: Int) {
		val selected = v.selected.coerceIn(0, v.menu.lastIndex)
		val visible = menuWindow(v.menu.size, selected)
		val highlight = if (v.night) 0xff81c7ee.toInt() else 0xffa4ecff.toInt()
		save()
		clipRect(PANEL, 0, 1000, MAP_HEIGHT)
		drawRoundRect(416f, 16f, 984f, 100f + visible.count() * 72f, 20f, 20f, paint(panel))
		label("iDrive", 446f, 63f, 280f, 30f, highlight)
		label("${selected + 1} / ${v.menu.size}", 816f, 63f, 138f, 26f, highlight)
		for (i in visible) {
			val top = 82f + (i - visible.first) * 72f
			if (i == selected) drawRoundRect(430f, top, 970f, top + 66f, 12f, 12f, paint(highlight))
			label(v.menu[i], 448f, top + 44f, 504f, 32f, if (i == selected) panel else Color.WHITE)
		}
		restore()
	}

	private fun Canvas.label(value: String, x: Float, y: Float, width: Float, size: Float, color: Int = Color.WHITE) {
		font.textSize = size
		font.color = color
		val text = value.replace('\n', ' ').trim()
		val measured = font.measureText(text)
		if (measured > width) font.textSize = max(size * 0.8f, size * width / measured)
		drawText(TextUtils.ellipsize(text, font, width, TextUtils.TruncateAt.END).toString(), x, y, font)
	}

	private fun Canvas.lines(value: String, y: Float, size: Float, count: Int) {
		font.textSize = size
		roadLines(value, count) { font.breakText(it, true, 352f, null) }.forEachIndexed { i, line ->
			label(line, 24f, y + i * (size + 8f), 352f, size)
		}
	}

	private fun Canvas.guidance(v: RoadView, nl: Boolean) {
		val accent = if (v.night) 0xff86bfda.toInt() else 0xff99e4ff.toInt()
		val green = if (v.night) 0xff06424a.toInt() else 0xff006658.toInt()
		val leg = v.upcoming()
		val alert = when {
			v.alert.isNotBlank() -> v.alert
			v.progress.reroute -> if (nl) "Route wordt herberekend" else "Recalculating route"
			v.progress.offRoute -> if (nl) "Buiten de route" else "Off route"
			else -> ""
		}
		if (alert.isNotBlank()) {
			drawRect(0f, 0f, 400f, 452f, paint(if (v.night) 0xff831d25.toInt() else 0xffb5212b.toInt()))
			label("!", 24f, 102f, 352f, 90f)
			lines(alert, 160f, 38f, 6)
		} else if (v.explore || (leg == null && !v.progress.arrived)) {
			label(if (nl) "Navigatie" else "Navigation", 24f, 84f, 352f, 48f)
			lines(if (nl) "Open het menu met de iDrive-knop" else "Use the iDrive controller to open the menu", 156f, 34f, 4)
			if (v.menu.isEmpty()) {
				drawRoundRect(24f, 314f, 376f, 386f, 16f, 16f, paint(green))
				label(if (nl) "Druk voor menu" else "Press for menu", 46f, 361f, 308f, 33f)
			}
			label(v.traffic, 24f, 430f, 352f, 26f, accent)
		} else {
			drawRect(0f, 0f, 400f, 124f, paint(green))
			maneuver(leg, v.progress.arrived)
			if (!v.progress.arrived) label(v.distance, 134f, 82f, 246f, 58f)
			val lanes = leg?.lanes.orEmpty()
			val street = leg?.street.orEmpty()
			val extraStreet = street.isNotBlank() && !v.instruction.contains(street, ignoreCase = true)
			val recommended = lanes.any { it }
			lines(v.instruction, 162f, 33f, if (recommended || extraStreet) 3 else 4)
			if (recommended) laneRow(lanes, accent)
			else if (extraStreet) label(street, 24f, 286f, 352f, 29f, accent)
			drawLine(24f, 304f, 376f, 304f, paint(0xff50708b.toInt(), 2f))
			label(if (nl) "Aankomst" else "Arrival", 24f, 347f, 144f, 28f, accent)
			label(v.eta, 178f, 347f, 198f, 40f)
			label(v.remaining, 24f, 390f, 352f, 31f)
			label(v.traffic, 24f, 430f, 352f, 26f, accent)
		}
		if (v.nowPlaying.isNotBlank()) {
			drawRect(0f, 452f, 400f, 520f, paint(0x48000000))
			label("♫  ${v.nowPlaying}", 24f, 495f, 352f, 26f, accent)
		}
	}

	// Lane positions only: a recommendation does not tell us the lane's permitted turns.
	private fun Canvas.laneRow(lanes: List<Boolean>, accent: Int) {
		val pitch = minOf(56f, 352f / lanes.size)
		val unit = minOf(1f, pitch / 38f)
		lanes.forEachIndexed { index, use ->
			val x = 200f + (index + 0.5f - lanes.size / 2f) * pitch
			val half = pitch * 0.43f
			drawRoundRect(x - half, 259f, x + half, 294f, 6f, 6f,
				paint(if (use) accent else 0xff425773.toInt()))
			if (use) {
				val tick = paint(0xff10263c.toInt(), 5f * unit)
				drawLine(x - 9f * unit, 276f, x - 3f * unit, 282f, tick)
				drawLine(x - 3f * unit, 282f, x + 10f * unit, 270f, tick)
			}
		}
	}

	private fun Canvas.maneuver(leg: RoadLeg?, arrived: Boolean) {
		save()
		translate(66f, 62f)
		scale(0.9f, 0.9f)
		val stroke = paint(Color.WHITE, 10f)
		val kind = leg?.kind.orEmpty()
		val angle = turnAngle(if (kind == "uturn") kind else leg?.modifier.orEmpty())
		when {
			arrived || kind == "arrive" -> {
				drawLine(-25f, 43f, -25f, -40f, stroke)
				drawRect(-25f, -40f, 34f, 5f, paint(Color.WHITE))
				restore(); return
			}
			kind.contains("roundabout") || kind.contains("rotary") -> {
				drawLine(0f, 48f, 0f, 25f, stroke)
				drawCircle(0f, 0f, 25f, stroke)
				leg?.exit?.let { label(it.toString(), -10f, 10f, 27f, 26f) }
				rotate(angle.toFloat())
				drawLine(0f, -25f, 0f, -52f, stroke)
				translate(0f, -52f)
			}
			abs(angle) == 180 -> {
				drawLine(25f, 42f, 25f, -12f, stroke)
				drawArc(-25f, -37f, 25f, 13f, 180f, 180f, false, stroke)
				drawLine(-25f, -12f, -25f, 28f, stroke)
				translate(-25f, 28f); rotate(180f)
			}
			else -> {
				if (angle < 0) scale(-1f, 1f)
				if (angle != 0) translate(-19f, -14f)
				drawLine(0f, if (angle == 0) 44f else 58f, 0f, 0f, stroke)
				rotate(abs(angle).toFloat())
				val length = if (angle == 0) 46f else 60f
				drawLine(0f, 0f, 0f, -length, stroke)
				translate(0f, -length)
			}
		}
		drawLine(-17f, 17f, 0f, 0f, stroke)
		drawLine(17f, 17f, 0f, 0f, stroke)
		restore()
	}
}