package me.hufman.androidautoidrive.road

import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.isVisible
import me.hufman.androidautoidrive.R

/** Service state is authoritative: rendering an update must never trigger a command. */
internal class RoadControls(private val activity: RoadActivity) {
    private val voice = activity.findViewById<SwitchCompat>(R.id.roadVoice)
    private val course = activity.findViewById<SwitchCompat>(R.id.roadCourse)
    private val routes = activity.findViewById<Button>(R.id.roadRoutes)
    private val image = activity.findViewById<ImageView>(R.id.roadImage)
    private val traffic = activity.findViewById<TextView>(R.id.roadTraffic)
    private var chooser: AlertDialog? = null
    private var options = emptyList<String>()

    init {
        voice.isSaveEnabled = false
        course.isSaveEnabled = false
        voice.isChecked = RoadService.voiceEnabled(activity)
        voice.setOnCheckedChangeListener { _, enabled ->
            if (!rendering) RoadService.setVoice(activity, enabled)
        }
        course.setOnCheckedChangeListener { _, _ -> if (!rendering) RoadService.toggleCourse() }
        activity.findViewById<View>(R.id.roadRepeat).setOnClickListener {
            if (voice.isChecked) RoadService.repeatTurn()
            else Toast.makeText(activity, R.string.road_silent, Toast.LENGTH_SHORT).show()
        }
        activity.findViewById<View>(R.id.roadPrevious).setOnClickListener { RoadService.musicPrevious() }
        activity.findViewById<View>(R.id.roadNext).setOnClickListener { RoadService.musicNext() }
        routes.setOnClickListener {
            val state = RoadService.ui.value ?: return@setOnClickListener
            if (!state.running || state.exploring || state.alternatives.size < 2) return@setOnClickListener
            chooser = AlertDialog.Builder(activity).setTitle(R.string.road_routes)
                .setSingleChoiceItems(state.alternatives.toTypedArray(), state.choice) { dialog, index ->
                    if (RoadService.ui.value?.alternatives == state.alternatives) RoadService.selectRoute(index)
                    dialog.dismiss()
                }.setNegativeButton(android.R.string.cancel, null).show()
        }
    }

    fun dismiss() {
        chooser?.dismiss()
        chooser = null
    }

    private var rendering = false

    fun render(state: RoadUi) = with(activity) {
        rendering = true
        if (state.running) voice.isChecked = state.voiceOn
        course.isChecked = state.courseUp
        rendering = false
        val guiding = state.running && !state.exploring
        findViewById<View>(R.id.roadControls).isVisible = state.running
        findViewById<Button>(R.id.roadStop).setText(if (state.exploring) R.string.road_end_map else R.string.road_stop)
        findViewById<View>(R.id.roadRepeat).isVisible = guiding
        findViewById<View>(R.id.roadVoiceWarning).isVisible = state.voiceError
        course.isVisible = state.running
        image.isVisible = state.frame != null
        image.setImageBitmap(state.frame)
        traffic.isVisible = guiding && state.traffic.isNotBlank()
        traffic.text = state.traffic
        if (!guiding || options != state.alternatives) dismiss()
        options = state.alternatives
        routes.isVisible = guiding && options.size > 1
        if (routes.isVisible) routes.text = listOfNotNull(getString(R.string.road_routes), options.getOrNull(state.choice)).joinToString(" · ")
        findViewById<View>(R.id.roadMusic).isVisible = state.running && state.nowPlaying.isNotBlank()
        findViewById<TextView>(R.id.roadTrack).text = getString(R.string.road_spotify, state.nowPlaying)
        findViewById<Button>(R.id.roadPlay).apply {
            setText(if (state.playing) R.string.road_pause else R.string.road_play)
            val requested = !state.playing
            setOnClickListener { RoadService.musicPlay(requested) }
        }
    }
}