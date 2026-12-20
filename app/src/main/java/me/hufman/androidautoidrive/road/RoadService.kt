package me.hufman.androidautoidrive.road

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.*
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.maps.LatLong
import me.hufman.androidautoidrive.projection.MapFrames
import me.hufman.androidautoidrive.carapp.guidance.canReplayMap
import me.hufman.androidautoidrive.projection.MapProjectionService
import me.hufman.androidautoidrive.utils.TimeUtils
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class RoadUi(val running: Boolean = false, val message: String = "",
                           val frame: Bitmap? = null, val voiceError: Boolean = false,
                           val exploring: Boolean = false, val alternatives: List<String> = emptyList(),
                           val choice: Int = 0, val voiceOn: Boolean = true, val courseUp: Boolean = true,
                           val traffic: String = "", val nowPlaying: String = "", val playing: Boolean = false)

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
            owner?.apply { if (state.value?.voiceOn != enabled) configureVoice(enabled) }
        }
        private fun post(action: RoadService.() -> Unit) {
            val current = owner ?: return
            val revision = current.session.revision
            current.handler.post {
                if (current === owner && current.session.revision == revision) current.action()
            }
        }
        fun zoom(delta: Int) = post { adjustZoom(delta) }
        fun repeatTurn() = post { repeatInstruction() }
        fun navigate(point: RoutePoint) = post { confirmDestination(point) }
        fun selectRoute(index: Int) = post { choose(index) }
        fun toggleCourse() = post { changeCourse() }
        fun musicPlay(play: Boolean) = post { music?.setPlaying(play) }
        fun musicNext() = post { music?.next() }
        fun musicPrevious() = post { music?.previous() }
        fun turn(delta: Int) = post { control(delta) }
        fun click() = post { control(null) }
        fun hideMenu() = post { closeMenu(); redraw() }
        fun replay(session: String?) = post {
            if (session == null || session != MapFrames.owner) return@post
            if (canReplayMap(session, MapFrames.owner, menuFrame || menu.labels.isNotEmpty())) {
                MapFrames.send(session, state.value?.frame)
            } else {
                closeMenu()
                redraw()
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dutch = Locale.getDefault().language == "nl"
    private val locations by lazy { getSystemService(LocationManager::class.java) }
    private lateinit var session: RoadSession
    private val menu = RoadMenu(dutch)
    private val places by lazy { RoadPlaces(this) }
    private var music: RoadMusic? = null
    private var trafficJob: Job? = null
    private var choices = emptyList<TrafficPlan>()
    private var activePlan: TrafficPlan? = null
    private var advisory = ""
    private var selection: Job? = null
    private val emptyTrip = RoadTrip(emptyList())
    private var speech: RoadSpeech? = null
    private var renderer: RoadRenderer? = null
    private var menuFrame = false
    private var menuOwner: String? = null
    private var tracker: RoadTracker? = null
    private var view: RoadView? = null
    private var latest: RoadFix? = null
    private var request: Job? = null
    private var offset = 0
    private var stale = false
    private var retry = false
    private var arrived = false
    private var started = 0L
    private fun now() = SystemClock.elapsedRealtime()
    private fun update(change: RoadUi.() -> RoadUi) { state.value = (state.value ?: RoadUi()).change() }
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == STOP) {
            release()
            stopSelf()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        try {
            val explore = intent.getBooleanExtra("explore", false)
            val destination = if (explore) null else RoutePoint(intent.getDoubleExtra("lat", Double.NaN),
                intent.getDoubleExtra("lon", Double.NaN))
            if (intent.action != null || destination?.valid() == false || flags and (START_FLAG_RETRY or START_FLAG_REDELIVERY) != 0 ||
                    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                return end(R.string.road_permission)
            }
            if (Build.VERSION.SDK_INT >= 34 && MapProjectionService.active.value == true) return end(R.string.road_busy)
            if (locations?.isProviderEnabled(LocationManager.GPS_PROVIDER) != true) return end(R.string.road_gps_off)
            startNotification()
            session = RoadSession(destination)
            owner = this
            val voice = voiceEnabled(this)
            state.value = RoadUi(true, getString(R.string.road_gps), exploring = explore, voiceOn = voice)
            if (!explore) configureVoice(voice)
            music = RoadMusic(this) { title, isPlaying ->
                handler.post {
                    if (owner === this) {
                        update { copy(nowPlaying = title, playing = isPlaying) }
                        redraw()
                    }
                }
            }
            music?.start()
            renderer = RoadRenderer(this) { image ->
                if (owner === this && view != null) {
                    val destination = MapFrames.owner
                    menuFrame = menu.labels.isNotEmpty()
                    if (menuFrame && destination != menuOwner) {
                        closeMenu()
                        redraw()
                    } else {
                        update { copy(frame = image) }
                        destination?.let { MapFrames.send(it, image) }
                    }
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

    private fun adjustZoom(delta: Int) {
        offset = (offset + delta.coerceIn(-7, 7)).coerceIn(-4, 3)
        redraw()
    }

    private fun repeatInstruction() {
        view?.let { if (!it.explore && RoadPolicy.fresh(it.fix, now())) speech?.repeat(it) }
    }

    private fun changeCourse() {
        update { copy(courseUp = !courseUp) }
        redraw()
    }

    private fun savedPlaces(): List<RoadPlace> {
        fun RoadPlace.alias(name: String) = copy(label = "$name · $label")
        val favorites = listOfNotNull(places.home()?.alias(if (dutch) "Thuis" else "Home"),
            places.work()?.alias(if (dutch) "Werk" else "Work"))
        return favorites + places.recent().filterNot { recent -> favorites.any { it.point == recent.point } }
    }

    private val timeout = Runnable { closeMenu(); redraw() }
    private fun closeMenu() {
        handler.removeCallbacks(timeout)
        menu.close()
        menuOwner = null
        if (menuFrame) update { copy(frame = null) }
    }

    private fun control(delta: Int?) {
        if (view == null || arrived) return
        if (menu.labels.isNotEmpty() && session.menuExpired(now())) closeMenu()
        if (delta != null) {
            if (menu.labels.isEmpty()) return adjustZoom(delta)
            menu.rotate(delta)
        } else {
            val ui = state.value ?: return
            val saved = if (session.exploring && menu.labels.isEmpty()) savedPlaces() else emptyList()
            if (menu.labels.isEmpty()) menuOwner = MapFrames.owner
            val command = menu.click(session.exploring, ui.voiceOn, ui.courseUp, ui.nowPlaying.isNotBlank(),
                ui.playing, ui.alternatives, ui.choice, saved)
            if (command != null) {
                closeMenu()
                when (command.action) {
                    RoadAction.REPEAT -> repeatInstruction()
                    RoadAction.VOICE -> setVoice(this, !ui.voiceOn)
                    RoadAction.COURSE -> changeCourse()
                    RoadAction.STOP -> { release(); stopSelf(); return }
                    RoadAction.ALTERNATIVE -> choose(command.index)
                    RoadAction.PLAY -> music?.setPlaying(true)
                    RoadAction.PAUSE -> music?.setPlaying(false)
                    RoadAction.NEXT -> music?.next()
                    RoadAction.PREVIOUS -> music?.previous()
                    RoadAction.DESTINATION -> command.place?.let { confirmDestination(it.point) }
                    RoadAction.EXPLORE -> explore()
                }
            }
        }
        handler.removeCallbacks(timeout)
        if (menu.labels.isNotEmpty()) {
            session.touchMenu(now())
            handler.postDelayed(timeout, RoadSession.MENU_TIMEOUT)
        }
        redraw()
    }

    private fun confirmDestination(point: RoutePoint) {
        if (!session.confirm(point)) return
        closeMenu()
        view = null
        update { copy(exploring = false, frame = null, message = getString(R.string.road_gps)) }
        MapFrames.owner?.let { MapFrames.send(it, null) }
        configureVoice(voiceEnabled(this))
        latest?.takeIf { RoadPolicy.fresh(it, now()) }?.let { calculate(it, false) }
    }

    private fun explore() {
        if (session.exploring || arrived) return
        session.explore()
        request?.cancel()
        request = null
        tracker = null
        view = null
        clearChoices()
        stopTraffic()
        configureVoice(voiceEnabled(this))
        update { copy(exploring = true) }
        latest?.let { follow(it) }
    }

    private fun configureVoice(enabled: Boolean) {
        speech?.close()
        speech = null
        update { copy(voiceError = false, voiceOn = enabled) }
        if (!enabled || session.exploring) return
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
            if (fix != null) checkDeparture(fix)
            if (fix != null && !RoadPolicy.fresh(fix, now()) && !stale) {
                stale = true
                update { copy(message = getString(R.string.road_stale)) }
                if (session.exploring) follow(fix) else view?.let { show(it.trip, it.fix, it.progress) }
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
        if (!fix.speed.isFinite() || fix.bearing?.isFinite() == false) return
        latest = fix
        stale = false
        if (session.exploring) return follow(fix)
        checkDeparture(fix)
        val current = tracker
        if (current == null) {
            if (request == null) calculate(fix, false)
        } else process(current, fix)
    }

    private fun calculate(start: RoadFix, reroute: Boolean) {
        val destination = session.destination ?: return
        retry = false
        if (!reroute) {
            session.depart(start)
            update { copy(message = getString(R.string.road_wait)) }
        }
        request = scope.launch {
            try {
                // Service scope owns the national feed so a late download can serve the ETA refresh.
                val pending = scope.async { RoadTraffic.snapshot(start.point) }
                val routes = RoadRouter.routes(start.point, destination, getString(R.string.road_endpoint))
                val result = RoadTraffic.choose(routes, pending)
                val current = withContext(Dispatchers.Default) { RoadTracker(result.first().trip) }
                ensureActive()
                if (owner !== this@RoadService) return@launch
                request = null
                val fix = latest ?: return@launch
                stale = !RoadPolicy.fresh(fix, now())
                checkDeparture(fix)
                session.tripChanged()
                if (!reroute && session.atDeparture && result.size > 1) {
                    choices = result
                    update { copy(alternatives = result.mapIndexed(::describe)) }
                }
                activate(current, fix, result.first())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ensureActive()
                if (owner !== this@RoadService) return@launch
                request = null
                if (!reroute) end(R.string.road_route_error) else {
                    retry = true
                    view?.let { show(it.trip, it.fix, it.progress) }
                }
            }
        }
    }

    private fun describe(index: Int, plan: TrafficPlan): String {
        val name = if (index == 0) {
            if (dutch) "Voorkeursroute" else "Suggested route"
        } else if (dutch) "Alternatief $index" else "Alternative $index"
        val distance = RoadPhrases.distance(plan.distance, dutch)
        val seconds = plan.totalSeconds(System.currentTimeMillis())
        val minutes = ceil(seconds / 60).toInt()
        val delay = (seconds - plan.baseSeconds).roundToInt()
        val suffix = if (delay > 0) " (+${ceil(delay / 60.0).toInt()} min)" else ""
        return "$name · ${getString(R.string.road_estimate, distance, minutes)}$suffix"
    }

    private fun checkDeparture(fix: RoadFix) {
        session.observe(fix, now())
        if (!session.atDeparture && choices.isNotEmpty()) clearChoices()
    }

    private fun clearChoices() {
        session.leaveDeparture()
        selection?.cancel()
        selection = null
        if (choices.isEmpty()) return
        closeMenu()
        choices = emptyList()
        update { copy(alternatives = emptyList(), choice = 0) }
        redraw()
    }

    private fun choose(index: Int) {
        val plan = choices.getOrNull(index) ?: return
        selection?.cancel()
        if (index == session.choice) return
        selection = scope.launch {
            val next = withContext(Dispatchers.Default) { RoadTracker(plan.trip) }
            val fix = latest ?: return@launch
            if (owner !== this@RoadService || choices.getOrNull(index) !== plan) return@launch
            if (!session.select(index, choices.size, fix, now())) {
                checkDeparture(fix)
                return@launch
            }
            selection = null
            update { copy(choice = index) }
            activate(next, fix, plan)
        }
    }

    private fun activate(current: RoadTracker, fix: RoadFix, plan: TrafficPlan) {
        closeMenu()
        stopTraffic()
        activePlan = plan
        speech?.reset()
        tracker = current
        process(current, fix)
    }

    private fun process(current: RoadTracker, fix: RoadFix) {
        val progress = current.update(fix) ?: return
        if (progress.offRoute || progress.arrived) {
            clearChoices()
            stopTraffic()
        } else if (!stale) refreshTraffic(current, progress)
        if (!progress.offRoute) {
            request?.cancel()
            request = null
            retry = false
        } else if (progress.reroute && request == null && !stale) calculate(fix, true)
        if (progress.arrived && !stale) {
            closeMenu()
            arrived = true
            locations?.removeUpdates(this)
            handler.postDelayed({ end(R.string.road_arrived) }, 12_000)
        }
        show(current.trip, fix, progress)
    }

    private fun follow(fix: RoadFix) {
        val alert = if (RoadPolicy.fresh(fix, now())) "" else getString(R.string.road_stale)
        val text = if (dutch) "Kaart volgen" else "Following GPS"
        val progress = RoadProgress(0, 0.0, 0.0, 0.0, false, false, false, fix.point)
        view = RoadView(emptyTrip, fix, progress, text, "", "", "", night(fix), 15.0, alert = alert, explore = true)
        update { copy(message = alert.ifBlank { text }) }
        redraw()
    }

    private fun night(fix: RoadFix) = !TimeUtils.getDayMode(LatLong(fix.point.lat, fix.point.lon))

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
        val wall = System.currentTimeMillis()
        val seconds = activePlan?.takeIf { it.trip === trip }?.secondsLeft(progress.remainingMeters, progress.seconds, wall)
            ?: progress.seconds
        val delay = (seconds - progress.seconds).roundToInt()
        val traffic = if (delay > 0) getString(R.string.road_delay_included, ceil(delay / 60.0).toInt()) else advisory
        val eta = DateFormat.getTimeFormat(this).format(Date(wall + (seconds * 1000).toLong()))
        val left = getString(R.string.road_estimate, RoadPhrases.distance(progress.remainingMeters, dutch), ceil(seconds / 60).toInt())
        val distance = RoadPhrases.distance(progress.nextMeters, dutch)
        val value = RoadView(trip, fix, progress, text, distance, eta, left, night(fix), 15.0, alert = alert)
        view = value
        update { copy(traffic = traffic, message = alert.ifBlank { if (progress.arrived) text else getString(R.string.road_status, distance, text) }) }
        speech?.update(value)
        redraw()
    }

    private fun redraw() {
        val value = view ?: return
        val ui = state.value ?: return
        val meters = if (value.explore) Double.POSITIVE_INFINITY else value.progress.nextMeters
        renderer?.update(value.copy(zoom = RoadPolicy.zoom(meters, value.fix.speed, offset),
            nowPlaying = ui.nowPlaying, traffic = ui.traffic, courseUp = ui.courseUp,
            menu = menu.labels.toList(), selected = menu.selected))
    }

    private var nextTraffic = 0L

    private fun stopTraffic() {
        trafficJob?.cancel()
        trafficJob = null
        nextTraffic = 0L
        activePlan = null
        advisory = ""
        if (!state.value?.traffic.isNullOrEmpty()) update { copy(traffic = "") }
    }

    private fun refreshTraffic(current: RoadTracker, progress: RoadProgress) {
        val point = progress.snapped
        if (point.lat !in 50.7..53.6 || point.lon !in 3.3..7.3) return stopTraffic()
        if (now() < nextTraffic || trafficJob?.isActive == true) return
        nextTraffic = now() + 120_000L
        trafficJob = scope.launch {
            val snapshot = RoadTraffic.snapshot(point)
            val previous = activePlan
            val (plan, line) = withContext(Dispatchers.Default) {
                val wall = System.currentTimeMillis()
                val match = if (previous != null && previous.published == snapshot?.published) previous
                    else snapshot?.plan(current.trip, wall)
                match to snapshot?.summary(current.trip, progress, dutch, wall).orEmpty()
            }
            ensureActive()
            if (owner !== this@RoadService || tracker !== current) return@launch
            activePlan = plan
            advisory = line
            // Update in place. A refresh never replaces the driver's selected route.
            view?.takeIf { it.trip === current.trip }?.let { show(it.trip, it.fix, it.progress) }
        }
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
        scope.cancel()
        music?.close()
        handler.removeCallbacksAndMessages(null)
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