package me.hufman.androidautoidrive.projection

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import me.hufman.androidautoidrive.R

/** Diagnostics only. A running virtual display does not imply usable pixels. */
internal enum class CaptureStatus { OFF, WAITING_VISIBILITY, HIDDEN, WAITING_FRAME, RECEIVING, PAUSED }

@RequiresApi(34)
class MapProjectionService: Service() {
	companion object {
		private const val CHANNEL = "map_projection"
		private const val STOP = "me.hufman.androidautoidrive.projection.STOP"
		private const val CONSENT = "consent"
		private val running = MutableLiveData(false)
		val active: LiveData<Boolean> = running
		private val status = MutableLiveData(CaptureStatus.OFF)
		internal val captureStatus: LiveData<CaptureStatus> = status

		/** Only pass fresh RESULT_OK data from the system picker, while the activity is visible. */
		fun start(context: Context, data: Intent, owner: String) {
			if (Build.VERSION.SDK_INT >= 34 && owner == MapFrames.owner) {
				context.startForegroundService(Intent(context, MapProjectionService::class.java)
						.putExtra(CONSENT, data).putExtra("session", owner))
			}
		}

		fun stopIfDisconnected(context: Context) {
			Handler(Looper.getMainLooper()).post { if (MapFrames.owner == null) stop(context) }
		}

		fun stop(context: Context) {
			context.stopService(Intent(context, MapProjectionService::class.java))
		}
	}

	private val main = Handler(Looper.getMainLooper())
	private var worker: Handler? = null
	private var projection: MediaProjection? = null
	private var display: VirtualDisplay? = null
	private var reader: ImageReader? = null
	private var session = ""
	private var visible = false
	private var received = false
	private var closed = false
	private var registered = false
	private var size = 1 to 1
	private val density get() = resources.displayMetrics.densityDpi

	private val screenOff = object: BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) = finishSharing()
	}

	private fun unlocked(): Boolean {
		val keyguard = getSystemService(KeyguardManager::class.java) ?: return false
		return getSystemService(PowerManager::class.java)?.isInteractive == true &&
				!keyguard.isKeyguardLocked && !keyguard.isDeviceLocked
	}

	// Also check static maps, where no image callbacks may arrive during a lock.
	private val checkLock = object: Runnable {
		override fun run() {
			if (session != MapFrames.owner || !unlocked()) finishSharing() else main.postDelayed(this, 500)
		}
	}

	private val callback = object: MediaProjection.Callback() {
		override fun onStop() = finishSharing()

		override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
			if (closed) return
			if (!isVisible) status.value = if (received) CaptureStatus.PAUSED else CaptureStatus.HIDDEN
			if (visible == isVisible) return
			visible = isVisible
			updateSurface()
		}

		override fun onCapturedContentResize(width: Int, height: Int) {
			if (closed) return
			if (width <= 0 || height <= 0) return finishSharing()
			size = captureSize(width, height)
			updateSurface()
		}
	}

	override fun onBind(intent: Intent?): IBinder? = null

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		if (closed || Build.VERSION.SDK_INT < 34 || intent == null || intent.action == STOP) {
			finishSharing()
		} else if (projection == null) {
			try {
				showNotification()
				session = requireNotNull(intent.getStringExtra("session"))
				check(session == MapFrames.owner && !me.hufman.androidautoidrive.road.RoadService.active)
				check(flags and (START_FLAG_RETRY or START_FLAG_REDELIVERY) == 0)
				val consent = requireNotNull(intent.getParcelableExtra(CONSENT, Intent::class.java))
				registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
				registered = true
				check(unlocked())
				main.post(checkLock)
				val manager = checkNotNull(getSystemService(MediaProjectionManager::class.java))
				val capture = checkNotNull(manager.getMediaProjection(Activity.RESULT_OK, consent))
				projection = capture
				capture.registerCallback(callback, main)
				val bounds = checkNotNull(getSystemService(WindowManager::class.java)).maximumWindowMetrics.bounds
				size = captureSize(bounds.width(), bounds.height())
				worker = Handler(HandlerThread("MapProjection").apply { start() }.looper)
				val initial = newReader()
				display = checkNotNull(capture.createVirtualDisplay("MapProjection", size.first, size.second,
						density, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, initial.surface, null, main))
				status.value = CaptureStatus.WAITING_VISIBILITY
				running.value = true
			} catch (_: RuntimeException) {
				finishSharing()
			}
		}
		return START_NOT_STICKY
	}

	private fun showNotification() {
		val channel = NotificationChannel(CHANNEL, getString(R.string.map_projection_channel), NotificationManager.IMPORTANCE_LOW)
		checkNotNull(getSystemService(NotificationManager::class.java)).createNotificationChannel(channel)
		val stop = PendingIntent.getService(this, 0, Intent(this, MapProjectionService::class.java).setAction(STOP),
				PendingIntent.FLAG_IMMUTABLE)
		val notification = Notification.Builder(this, CHANNEL)
				.setSmallIcon(R.drawable.ic_notify)
				.setContentTitle(getString(R.string.map_projection_title))
				.setVisibility(Notification.VISIBILITY_PRIVATE)
				.setLocalOnly(true).setOngoing(true)
				.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
				.addAction(Notification.Action.Builder(null, getString(R.string.map_projection_stop), stop).build())
				.build()
		startForeground(41034, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
	}

	private fun updateSurface() {
		try {
			val target = checkNotNull(display)
			// A null surface turns the virtual display off and can suppress visibility callbacks.
			// Keep it attached while hidden, but drain without copying until a fresh visible reader.
			invalidateReader()
			target.resize(size.first, size.second, density)
			target.surface = newReader().surface
			if (visible) status.value = CaptureStatus.WAITING_FRAME
		} catch (_: RuntimeException) {
			finishSharing()
		}
	}

	private fun newReader(): ImageReader {
		val handler = checkNotNull(worker)
		val source = ImageReader.newInstance(size.first, size.second, PixelFormat.RGBA_8888, 2)
		reader = source
		val gate = FrameGate()
		val copyFrames = visible
		source.setOnImageAvailableListener({
			gate.request(SystemClock.uptimeMillis())?.let { delay ->
				handler.postDelayed({
					gate.read(SystemClock.uptimeMillis())
					readFrame(source, copyFrames)
				}, source, delay)
			}
		}, handler)
		return source
	}

	private fun readFrame(source: ImageReader, copyFrames: Boolean) {
		try {
			val bitmap = source.acquireLatestImage()?.use { image ->
				if (!copyFrames) return
				val plane = image.planes[0]
				val pixels = argbPixels(plane.buffer, image.width, image.height, plane.rowStride, plane.pixelStride)
				Bitmap.createBitmap(pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
			} ?: return
			main.post {
				// Reader identity is the generation fence for resize, hide and shutdown.
				if (reader === source && visible) {
					if (!unlocked() || !MapFrames.send(session, bitmap)) {
						finishSharing()
					} else if (status.value != CaptureStatus.RECEIVING) {
						received = true
						status.value = CaptureStatus.RECEIVING
					}
				}
			}
		} catch (_: RuntimeException) {
			main.post { if (reader === source) finishSharing() }
		}
	}

	private fun invalidateReader() {
		val old = reader
		reader = null
		MapFrames.send(session, null)
		if (old != null) worker?.post {
			worker?.removeCallbacksAndMessages(old)
			old.setOnImageAvailableListener(null, null)
			old.close()
		}
	}

	private fun finishSharing() {
		close()
		stopSelf()
	}

	private fun close() {
		if (closed) return
		closed = true
		main.removeCallbacks(checkLock)
		invalidateReader()
		status.value = CaptureStatus.OFF
		running.value = false
		if (registered) unregisterReceiver(screenOff)
		runCatching { display?.release() }
		runCatching { projection?.unregisterCallback(callback) }
		runCatching { projection?.stop() }
		display = null
		projection = null
		worker?.looper?.quitSafely()
		stopForeground(STOP_FOREGROUND_REMOVE)
	}

	override fun onDestroy() {
		close()
		super.onDestroy()
	}
}
