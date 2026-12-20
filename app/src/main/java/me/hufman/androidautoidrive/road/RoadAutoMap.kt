package me.hufman.androidautoidrive.road

import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.hufman.androidautoidrive.CarInformation
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.projection.MapFrames
import me.hufman.androidautoidrive.projection.MapOutput
import me.hufman.androidautoidrive.projection.MapProjectionService

/** A replayed READY is not an opening. Only a CLOSED -> READY in one resumed window counts. */
internal class RoadAutoMapGate(private val session: Session = Session()) {
    class Session { var consumed: String? = null }
    private var closed: String? = null

    fun resetWindow() { closed = null }

    fun accept(output: MapOutput, owner: String?, resumed: Boolean, enabled: Boolean,
               attached: Boolean, permission: Boolean, sharing: Boolean, active: Boolean, gps: Boolean = true): Boolean {
        val previous = closed
        closed = null
        if (owner == null) return false
        if (active) session.consumed = owner
        if (session.consumed == owner || !resumed || !enabled || !attached) return false
        if (output == MapOutput.CLOSED) closed = owner
        if (output != MapOutput.READY || previous != owner || !permission || sharing || !gps) return false
        // Claim before dispatch, including when Android subsequently denies the start.
        session.consumed = owner
        return true
    }
}

internal class RoadAutoMap(private val activity: RoadActivity) {
    private companion object {
        const val ENABLED = "auto_map"
        // Same process lifetime as MapFrames.owner. Never retain an Activity or a location.
        val session = RoadAutoMapGate.Session()
    }

    private val gate = RoadAutoMapGate(session)
    private val prefs = activity.getSharedPreferences("road_guidance", Context.MODE_PRIVATE)
    private val enabled get() = prefs.getBoolean(ENABLED, false)
    private val resumed get() = activity.lifecycle.currentState == Lifecycle.State.RESUMED && !activity.isFinishing
    private var watch: Job? = null

    fun bind(toggle: SwitchCompat) {
        toggle.isSaveEnabled = false
        toggle.isChecked = enabled
        toggle.setOnCheckedChangeListener { _, checked ->
            if (checked == enabled) return@setOnCheckedChangeListener
            if (!checked) {
                setEnabled(false)
            } else {
                toggle.isChecked = false
                AlertDialog.Builder(activity).setMessage(R.string.road_auto_disclosure)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.road_auto_enable) { _, _ ->
                        if (resumed) {
                            setEnabled(true)
                            toggle.isChecked = true
                        }
                    }.show()
            }
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ENABLED) {
                toggle.isChecked = enabled
                observeWindow()
            }
        }
        activity.lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    prefs.registerOnSharedPreferenceChangeListener(listener)
                    toggle.isChecked = enabled
                    observeWindow()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    prefs.unregisterOnSharedPreferenceChangeListener(listener)
                    watch?.cancel()
                    gate.resetWindow()
                }
                else -> Unit
            }
        })
        // Manual guidance may start and stop without a change of car focus.
        RoadService.ui.observe(activity) { state ->
            if (state.running) MapFrames.owner?.let { session.consumed = it }
        }
    }

    private fun setEnabled(value: Boolean) {
        prefs.edit().putBoolean(ENABLED, value).apply()
    }

    private fun observeWindow() {
        watch?.cancel()
        gate.resetWindow()
        if (!enabled || !resumed) return
        watch = activity.lifecycleScope.launch {
            MapFrames.output.collectLatest { output ->
                if (output != MapOutput.READY) gate.resetWindow()
                val owner = MapFrames.owner
                // flatMapLatest can buffer a previous display's status across a reconnect.
                if (owner == null || MapFrames.output.first() != output || owner != MapFrames.owner) {
                    gate.resetWindow()
                    return@collectLatest
                }
                val start = gate.accept(output, owner,
                    resumed = resumed && (output != MapOutput.READY || activity.hasWindowFocus()),
                    enabled = enabled,
                    attached = CarInformation.isConnected && CarInformation.connectionBrand.equals("mini", true),
                    permission = activity.checkSelfPermission(ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
                    sharing = android.os.Build.VERSION.SDK_INT >= 34 && MapProjectionService.active.value != false,
                    active = RoadService.active, gps = output != MapOutput.READY || gpsAvailable())
                if (start) openMap(owner)
            }
        }
    }

    private fun gpsAvailable() = try {
        activity.getSystemService(LocationManager::class.java)?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
    } catch (_: SecurityException) { false }

    private fun openMap(owner: String) {
        try {
            val locations = activity.getSystemService(LocationManager::class.java)
            if (locations?.isProviderEnabled(LocationManager.GPS_PROVIDER) != true || owner != MapFrames.owner) return
            ContextCompat.startForegroundService(activity, Intent(activity, RoadService::class.java)
                .putExtra("explore", true))
        } catch (_: IllegalStateException) {
            // Android denied the launch. Do not retry from the background.
        } catch (_: SecurityException) {
            // Permission may have changed since the check. Never prompt automatically.
        }
    }
}