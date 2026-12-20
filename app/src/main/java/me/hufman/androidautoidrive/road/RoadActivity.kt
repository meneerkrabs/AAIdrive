package me.hufman.androidautoidrive.road

import android.Manifest.permission.*
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.method.LinkMovementMethod
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.projection.MapProjectionService
import java.util.Locale

class RoadActivity : AppCompatActivity() {
    private lateinit var input: EditText
    private lateinit var status: TextView
    private var confirmed: RoutePoint? = null
    private var lookup: Job? = null
    private val recognizer = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) {
                input.setText(RoadPolicy.destination(text))
                input.setSelection(input.length())
            } else status.setText(R.string.road_unavailable)
        }
    }
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startConfirmed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getDoubleArray("pendingPoint")?.let { values ->
            if (values.size == 2) confirmed = RoutePoint(values[0], values[1]).takeIf { it.valid() }
        }
        setContentView(R.layout.activity_road)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.roadRoot)) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        input = findViewById(R.id.roadTarget)
        status = findViewById(R.id.roadStatus)
        if (savedInstanceState == null) input.setText(intent.getStringExtra("destination").orEmpty())
        val speak = findViewById<Button>(R.id.roadSpeak)
        val submit = findViewById<Button>(R.id.roadStart)
        val voice = findViewById<SwitchCompat>(R.id.roadVoice)
        val image = findViewById<ImageView>(R.id.roadImage)
        val credits = findViewById<TextView>(R.id.roadCredits)
        val links = getString(R.string.road_credits).split(" · ").toMutableList()
        val urls = listOf("https://www.openstreetmap.org/copyright", "https://openmaptiles.org/",
            "https://openfreemap.org/", "https://routing.openstreetmap.de/about.html", "https://www.openstreetmap.org/fixthemap")
        credits.text = HtmlCompat.fromHtml(links.mapIndexed { i, label ->
            "<a href=\"${urls[i]}\">$label</a>"
        }.joinToString(" · "), HtmlCompat.FROM_HTML_MODE_LEGACY)
        credits.movementMethod = LinkMovementMethod.getInstance()
        voice.isChecked = RoadService.voiceEnabled(this)
        voice.setOnCheckedChangeListener { _, enabled -> RoadService.setVoice(this, enabled) }
        findViewById<View>(R.id.roadBack).setOnClickListener { finish() }
        findViewById<View>(R.id.roadStop).setOnClickListener { stopService(Intent(this, RoadService::class.java)) }
        findViewById<View>(R.id.roadRepeat).setOnClickListener {
            if (voice.isChecked) RoadService.repeatTurn()
            else Toast.makeText(this, R.string.road_silent, Toast.LENGTH_SHORT).show()
        }
        speak.setOnClickListener {
            try {
                recognizer.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.road_speak)))
            } catch (_: RuntimeException) { status.setText(R.string.road_unavailable) }
        }
        input.setOnEditorActionListener { _, action, _ -> action == EditorInfo.IME_ACTION_SEARCH && submit.performClick() }
        submit.setOnClickListener { search() }
        RoadService.ui.observe(this) { state ->
            findViewById<View>(R.id.roadSetup).isVisible = !state.running
            findViewById<View>(R.id.roadControls).isVisible = state.running
            findViewById<View>(R.id.roadVoiceWarning).isVisible = state.voiceError
            status.text = state.message.ifEmpty { getString(R.string.road_info) }
            image.isVisible = state.frame != null
            image.setImageBitmap(state.frame)
        }
    }

    @Suppress("DEPRECATION")
    private fun search() {
        if (RoadService.active || lookup?.isActive == true) return
        if (Build.VERSION.SDK_INT >= 34 && MapProjectionService.active.value == true) {
            status.setText(R.string.road_busy)
            return
        }
        val query = input.text.toString().trim()
        RoadPolicy.point(query)?.let { confirm(query, it); return }
        if (!RoadPolicy.maySearch(query)) {
            input.error = getString(R.string.drive_bad_target)
            return
        }
        status.setText(R.string.road_searching)
        lookup = lifecycleScope.launch {
            val places = try {
                withContext(Dispatchers.IO) {
                    Geocoder(applicationContext).getFromLocationName(query, 5).orEmpty().mapNotNull { address ->
                        if (!address.hasLatitude() || !address.hasLongitude()) return@mapNotNull null
                        val point = RoutePoint(address.latitude, address.longitude)
                        if (!point.valid()) return@mapNotNull null
                        (address.getAddressLine(0) ?: "${point.lat}, ${point.lon}") to point
                    }
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
            status.setText(R.string.road_info)
            if (!hasWindowFocus() || query != input.text.toString().trim() || RoadService.active) return@launch
            when (places.size) {
                0 -> status.setText(R.string.road_no_results)
                1 -> confirm(places[0].first, places[0].second)
                else -> AlertDialog.Builder(this@RoadActivity).setTitle(R.string.road_choose)
                    .setItems(places.map { it.first }.toTypedArray()) { _, i -> confirm(places[i].first, places[i].second) }
                    .setNegativeButton(android.R.string.cancel, null).show()
            }
        }
    }

    private fun confirm(label: String, point: RoutePoint) {
        AlertDialog.Builder(this).setTitle(R.string.road_choose).setMessage(label)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.road_go) { _, _ ->
                confirmed = point
                val requested = mutableListOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
                if (Build.VERSION.SDK_INT >= 33) requested.add(POST_NOTIFICATIONS)
                val missing = requested.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                if (missing.isEmpty()) startConfirmed() else permissions.launch(requested.toTypedArray())
            }.show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        confirmed?.let { outState.putDoubleArray("pendingPoint", doubleArrayOf(it.lat, it.lon)) }
        super.onSaveInstanceState(outState)
    }

    private fun startConfirmed() {
        val point = confirmed ?: return
        confirmed = null
        if (checkSelfPermission(ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.road_permission)
            return
        }
        try {
            ContextCompat.startForegroundService(this, Intent(this, RoadService::class.java)
                .putExtra("lat", point.lat).putExtra("lon", point.lon))
        } catch (_: RuntimeException) { status.setText(R.string.road_permission) }
    }
}
