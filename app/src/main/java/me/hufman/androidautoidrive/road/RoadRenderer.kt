package me.hufman.androidautoidrive.road

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.MainThread
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshot
import org.maplibre.android.snapshotter.MapSnapshotter

/** Owns one native request at a time. Updates and delivery are both on the main looper. */
@MainThread
class RoadRenderer(context: Context, private val deliver: (Bitmap) -> Unit) {
	private val app = context.applicationContext
	private val handler = Handler(Looper.getMainLooper())
	private val dutch = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0]?.language == "nl"
	private val buffer = Bitmap.createBitmap(1000, 520, Bitmap.Config.ARGB_8888).apply { setHasAlpha(false) }
	private val heading = RoadHeading()
	private var latest: RoadView? = null
	private var closed = false
	private var queued = false
	private var nextFrame = 0L
	private var nextRequest = 0L
	private var native: MapSnapshotter? = null
	private var pending: RoadProjection? = null
	private var base: RoadCanvas? = null
	private var schematic: RoadCanvas? = null

	fun update(view: RoadView) {
		if (closed) return
		latest = view
		schedule()
	}

	private fun schedule() {
		if (queued || closed) return
		queued = true
		handler.postAtTime({
			queued = false
			latest?.let { render(it) }
		}, nextFrame)
	}

	private fun render(view: RoadView) {
		nextFrame = SystemClock.uptimeMillis() + 200
		val focus = view.fix.point.takeIf { it.valid() } ?: view.progress.snapped
		val zoom = view.zoom.takeIf { it.isFinite() }?.coerceIn(2.0, 20.0) ?: 15.0
		val orientation = heading.update(view.fix, view.courseUp)
		// Keep the last complete map while changing zoom. Its own projection is used for both
		// the car and the route; refresh() still requests the new scale below.
		val map = base?.takeIf { it.projection.canDraw(focus) }
		if (map == null || safely { map.draw(buffer, view, focus, dutch, orientation) } == null) {
			if (map != null) failed()
			val fallback = schematic?.takeIf { it.projection.covers(focus, zoom) }
				?: RoadCanvas(RoadProjection(focus, zoom)).also { schematic = it }
			fallback.draw(buffer, view, focus, dutch, orientation)
		} else schematic = null
		deliver(buffer.copy(Bitmap.Config.ARGB_8888, false))
		if (closed || latest !== view || pending != null || !focus.valid() ||
				base?.projection?.refresh(focus, zoom) == false) return
		if (SystemClock.uptimeMillis() < nextRequest) {
			handler.removeCallbacks(retry)
			handler.postAtTime(retry, nextRequest)
		} else request(RoadProjection(focus, zoom))
	}

	private val retry = Runnable { schedule() }
	private val timeout = Runnable { failed() }

	private fun request(area: RoadProjection) {
		pending = area
		nextRequest = SystemClock.uptimeMillis() + 2500
		handler.postDelayed(timeout, 12000)
		safely {
			if (!MapLibre.hasInstance()) MapLibre.getInstance(app)
			val camera = CameraPosition.Builder().target(LatLng(area.center.lat, area.center.lon))
				.zoom(area.zoom).bearing(0.0).tilt(0.0).build()
			val renderer = native?.apply { setCameraPosition(camera) } ?: run {
				val options = MapSnapshotter.Options(BASE_WIDTH, BASE_HEIGHT)
					.withStyleBuilder(Style.Builder().fromUri("https://tiles.openfreemap.org/styles/liberty"))
					.withCameraPosition(camera).withLogo(false)
				object : MapSnapshotter(app, options) {
					// The SDK's corner overlay would scroll offscreen. Credit the sources in a fixed strip instead.
					override fun addOverlay(mapSnapshot: MapSnapshot) = Unit
				}.also { native = it }
			}
			renderer.start({ snapshot ->
				if (pending === area && !closed) {
					handler.removeCallbacks(timeout)
					pending = null
					base = RoadCanvas(area, snapshot)
					schedule() // always recheck zoom and coverage against the newest fix
				}
			}, {
				// Let the SDK finish resetting the callback before discarding this instance.
				if (pending === area) handler.post { if (pending === area) failed() }
			})
		} ?: failed()
	}

	private fun failed() {
		if (closed) return
		handler.removeCallbacks(timeout)
		base = null
		discard()
		nextRequest = SystemClock.uptimeMillis() + 30000
		handler.removeCallbacks(retry)
		handler.postAtTime(retry, nextRequest)
	}

	private fun discard() {
		val active = pending != null
		pending = null
		// cancel clears the SDK callbacks. Never restart a cancelled instance: JNI may still post a result.
		if (active) safely { native?.cancel() }
		native = null
	}

	fun close() {
		if (closed) return
		closed = true
		buffer.recycle() // only the private scratch bitmap, never a delivered copy
		handler.removeCallbacksAndMessages(null)
		latest = null
		base = null
		schematic = null
		discard()
	}

	private inline fun <T> safely(block: () -> T): T? = try {
		block()
	} catch (_: Exception) {
		null
	} catch (_: LinkageError) {
		null // unavailable native ABI
	}
}