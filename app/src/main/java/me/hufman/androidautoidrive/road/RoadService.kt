package me.hufman.androidautoidrive.road

import android.Manifest
import android.app.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.*
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.maps.LatLong
import me.hufman.androidautoidrive.notifications.NotificationListenerServiceImpl
import me.hufman.androidautoidrive.projection.MapFrames
import me.hufman.androidautoidrive.projection.MapProjectionService
import me.hufman.androidautoidrive.utils.TimeUtils
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

internal data class RoadUi(val running: Boolean = false, val message: String = "",
                           val frame: Bitmap? = null, val voiceError: Boolean = false)

/** A user-started location session. The phone and the head unit consume one rendered frame. */
class RoadService : Service(), LocationListener {
    companion object {
        private const val CHANNEL = "road_guidance"
        private const val STOP = "road.stop"
        private val state = MutableLiveData(RoadUi())
        internal val ui: LiveData<RoadUi> = state
        @Volatile private var owner: RoadService? = null
        val active get() = owner != null
        fun voiceEnabled(context: Context) = context.getSharedPreferences(CHANNEL, MODE_PRIVATE).getBoolean("voice", true)
        fun setVoice(context: Context, enabled: Boolean) {
            context.getSharedPreferences(CHANNEL, MODE_PRIVATE).edit().putBoolean("voice", enabled).apply()
            owner?.configureVoice(enabled)
        }
        private fun post(action: RoadService.() -> Unit) {
            val current = owner ?: return
            current.handler.post { if (current === owner) current.action() }
        }
        fun zoom(delta: Int) = post {
            offset = (offset + delta).coerceIn(-4, 3)
            view?.let { show(it.trip, it.fix, it.progress) }
        }
        fun repeatTurn() = post { view?.let { if (RoadPolicy.fresh(it.fix, now())) speech?.repeat(it) } }
        fun replay(session: String?) = post {
            if (session != null) MapFrames.send(session, state.value?.frame)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dutch = Locale.getDefault().language == "nl"
    private val locations by lazy { getSystemService(LocationManager::class.java) }
    private lateinit var destination: RoutePoint
    private var speech: RoadSpeech? = null
    private var renderer: RoadRenderer? = null
    private var tracker: RoadTracker? = null
    private var view: RoadView? = null
    private var latest: RoadFix? = null
    private var request: Job? = null
    private var offset = 0
    private var stale = false
    private var retry = false
    private var arrived = false
    private var lastSong = ""
    private var songCheck = 0L
    private var started = 0L
    private fun now() = SystemClock.elapsedRealtime()
    private fun update(change: RoadUi.() -> RoadUi) { state.value = (state.value ?: RoadUi()).change() }
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        destination = RoutePoint(intent.getDoubleExtra("lat", Double.NaN), intent.getDoubleExtra("lon", Double.NaN))
        try {
            if (!destination.valid() || flags and (START_FLAG_RETRY or START_FLAG_REDELIVERY) != 0 ||
                    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return end(R.string.road_permission)
            }
            if (Build.VERSION.SDK_INT >= 34 && MapProjectionService.active.value == true) return end(R.string.road_busy)
            if (locations?.isProviderEnabled(LocationManager.GPS_PROVIDER) != true) return end(R.string.road_gps_off)
            startNotification()
            owner = this
            state.value = RoadUi(true, getString(R.string.road_gps))
            configureVoice(voiceEnabled(this))
            renderer = RoadRenderer(this) { image ->
                if (owner === this) {
                    update { copy(frame = image) }
                    MapFrames.owner?.let { MapFrames.send(it, image) }
                }
            }
            started = now()
            locations?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, mainLooper)
            handler.postDelayed(checkGps, 2000)
        } catch (_: RuntimeException) { return end(R.string.road_permission) }
        return START_NOT_STICKY
    }

    private fun startNotification() {
        val title = getString(R.string.road_title)
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, title, NotificationManager.IMPORTANCE_LOW))
        }
        val stop = PendingIntent.getService(this, 0, Intent(this, RoadService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 0, Intent(this, RoadActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        startForeground(41035, NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title).setContentIntent(open).setOngoing(true).setLocalOnly(true)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_notify, getString(R.string.road_stop), stop).build())
    }

    private fun configureVoice(enabled: Boolean) {
        speech?.close()
        speech = null
        update { copy(voiceError = false) }
        if (!enabled) return
        speech = RoadSpeech(this, dutch) {
            if (owner === this) update { copy(voiceError = true) }
        }
        view?.let { if (RoadPolicy.fresh(it.fix, now())) speech?.update(it) }
    }

    private val checkGps = object : Runnable {
        override fun run() {
            if (owner !== this@RoadService || arrived) return
            val fix = latest
            if (now() - (fix?.elapsedMs ?: started) > 120_000L) {
                end(R.string.road_gps_off)
                return
            }
            if (fix != null && !RoadPolicy.fresh(fix, now()) && !stale) {
                stale = true
                update { copy(message = getString(R.string.road_stale)) }
                view?.let { show(it.trip, it.fix, it.progress) }
            }
            handler.postDelayed(this, 2000)
        }
    }

    override fun onLocationChanged(location: Location) {
        if (owner !== this || arrived || !location.hasAccuracy()) return
        val fix = RoadFix(RoutePoint(location.latitude, location.longitude), location.accuracy.toDouble(),
            location.elapsedRealtimeNanos / 1_000_000L, location.bearing.toDouble().takeIf { location.hasBearing() },
            location.speed.toDouble().coerceAtLeast(0.0))
        if (!RoadPolicy.fresh(fix, now()) || fix.elapsedMs <= (latest?.elapsedMs ?: -1)) return
        latest = fix
        stale = false
        val current = tracker
        if (current == null) {
            if (request == null) calculate(fix, false)
        } else process(current, fix)
    }

    private fun calculate(start: RoadFix, reroute: Boolean) {
        retry = false
        if (!reroute) update { copy(message = getString(R.string.road_wait)) }
        request = scope.launch {
            try {
                val result = RoadRouter.route(start.point, destination, getString(R.string.road_endpoint))
                val current = withContext(Dispatchers.Default) { RoadTracker(result) }
                ensureActive()
                if (owner !== this@RoadService) return@launch
                request = null
                speech?.reset()
                tracker = current
                val fix = latest ?: return@launch
                stale = !RoadPolicy.fresh(fix, now())
                process(current, fix)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (owner !== this@RoadService) return@launch
                request = null
                if (!reroute) end(R.string.road_route_error) else {
                    retry = true
                    view?.let { show(it.trip, it.fix, it.progress) }
                }
            }
        }
    }

    private fun process(current: RoadTracker, fix: RoadFix) {
        val progress = current.update(fix) ?: return
        if (!progress.offRoute) {
            request?.cancel()
            request = null
            retry = false
        } else if (progress.reroute && request == null && !stale) calculate(fix, true)
        show(current.trip, fix, progress)
        if (progress.arrived && !stale) {
            arrived = true
            locations?.removeUpdates(this)
            handler.postDelayed({ end(R.string.road_arrived) }, 12_000)
        }
    }

    private fun show(trip: RoadTrip, fix: RoadFix, progress: RoadProgress) {
        val alert = when {
            stale || !RoadPolicy.fresh(fix, now()) -> getString(R.string.road_stale)
            progress.offRoute && request != null -> getString(R.string.road_reroute)
            progress.offRoute && retry -> getString(R.string.road_retry)
            progress.offRoute -> getString(R.string.road_away)
            else -> ""
        }
        val text = if (progress.arrived) getString(R.string.road_arrived)
            else RoadPhrases.instruction(trip.legs[progress.leg], dutch)
        val eta = DateFormat.getTimeFormat(this).format(Date(System.currentTimeMillis() + (progress.seconds * 1000).toLong()))
        val left = getString(R.string.road_estimate, RoadPhrases.distance(progress.remainingMeters, dutch), ceil(progress.seconds / 60).toInt())
        val distance = RoadPhrases.distance(progress.nextMeters, dutch)
        val night = !TimeUtils.getDayMode(LatLong(fix.point.lat, fix.point.lon))
        val value = RoadView(trip, fix, progress, text, distance, eta, left, night,
            RoadPolicy.zoom(progress.nextMeters, fix.speed, offset), song(), alert)
        view = value
        update { copy(message = alert.ifBlank { if (progress.arrived) text else getString(R.string.road_status, distance, text) }) }
        speech?.update(value)
        renderer?.update(value)
    }

    private fun song(): String {
        if (now() < songCheck) return lastSong
        songCheck = now() + 5000
        lastSong = try {
            val access = ComponentName(this, NotificationListenerServiceImpl::class.java)
            val metadata = getSystemService(MediaSessionManager::class.java)?.getActiveSessions(access)?.firstOrNull {
                it.packageName == "com.spotify.music" && it.playbackState?.state == PlaybackState.STATE_PLAYING
            }?.metadata
            listOfNotNull(metadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
                metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)).joinToString(" · ").take(120)
        } catch (_: RuntimeException) { "" }
        return lastSong
    }

    override fun onProviderDisabled(provider: String) { if (!arrived) end(R.string.road_gps_off) }
    override fun onProviderEnabled(provider: String) = Unit
    @Deprecated("Legacy location callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    private fun end(message: Int): Int {
        release()
        state.value = RoadUi(message = getString(message))
        stopSelf()
        return START_NOT_STICKY
    }

    private fun release() {
        if (owner !== this) return
        owner = null
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        runCatching { locations?.removeUpdates(this) }
        speech?.close()
        renderer?.close()
        MapFrames.owner?.let { MapFrames.send(it, null) }
        state.value = RoadUi()
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }
}
