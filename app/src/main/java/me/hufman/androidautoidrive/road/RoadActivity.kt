package me.hufman.androidautoidrive.road

import android.Manifest.permission.*
import android.content.DialogInterface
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
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.drive.RoutePoint
import me.hufman.androidautoidrive.projection.MapProjectionService
import java.io.IOException
import java.util.Locale

class RoadActivity : AppCompatActivity() {
    private lateinit var input: EditText
    private lateinit var status: TextView
    private var confirmed: RoutePoint? = null
    private var pendingExplore = false
    private var lookup: Job? = null
    private var listening = false
    private var spoken: String? = null
    private var placesLoading = false
    private var editing: RoadShortcut? = null
    private var draft: String? = null
    private var restoringDraft = false
    private var saved: SavedPlaces? = null
    private var placesGeneration = 0L
    private var pendingShortcut: Pair<RoadShortcut, RoadPlace>? = null
    private var dialog: AlertDialog? = null
    private var answer: ((Boolean) -> Unit)? = null
    private lateinit var confirmation: RoadConfirmation
    private val canSearch get() = !RoadService.active || RoadService.ui.value?.exploring == true
    private enum class Search { SUGGEST, SUBMIT, VOICE }

    private val recognizer = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (!listening) return@registerForActivityResult
        listening = false
        if (result.resultCode == RESULT_OK && canSearch) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) {
                // Results may arrive at ON_START before Android restores the editable field.
                spoken = RoadPolicy.destination(text)
                submitSpeech()
            } else feedback(R.string.road_unavailable)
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
        RoadAutoMap(this).bind(findViewById(R.id.roadAutoMap))
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.roadRoot)) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            // Keep the scroll viewport itself outside the bars, not just its content.
            val params = view.layoutParams as android.view.ViewGroup.MarginLayoutParams
            if (params.leftMargin != safe.left || params.topMargin != safe.top ||
                params.rightMargin != safe.right || params.bottomMargin != safe.bottom) {
                params.setMargins(safe.left, safe.top, safe.right, safe.bottom)
                view.layoutParams = params
            }
            insets
        }
        input = findViewById(R.id.roadTarget)
        status = findViewById(R.id.roadStatus)
        listening = savedInstanceState?.getBoolean("listening") == true
        pendingExplore = savedInstanceState?.getBoolean("pendingExplore") == true
        editing = savedInstanceState?.getString("editing")?.let { RoadShortcut.valueOf(it) }
        draft = savedInstanceState?.getString("routeDraft")
        // Neither the assistant handoff nor view-state restoration is a search request.
        if (savedInstanceState == null) input.setText(intent.getStringExtra("destination").orEmpty())
        confirmation = RoadConfirmation(this, { answer?.invoke(it) }, {
            if (answer != null) {
                cancelAnswer()
                Toast.makeText(this, R.string.road_manual, Toast.LENGTH_SHORT).show()
            }
        })
        controls = RoadControls(this)
        val speak = findViewById<Button>(R.id.roadSpeak)
        val submit = findViewById<Button>(R.id.roadStart)
        val credits = findViewById<TextView>(R.id.roadCredits)
        val links = getString(R.string.road_credits).split(" · ").toMutableList()
        val urls = listOf("https://www.openstreetmap.org/copyright", "https://openmaptiles.org/",
            "https://openfreemap.org/", "https://routing.openstreetmap.de/about.html", "https://www.openstreetmap.org/fixthemap")
        credits.text = HtmlCompat.fromHtml(links.mapIndexed { i, label ->
            "<a href=\"${urls[i]}\">$label</a>"
        }.joinToString(" · "), HtmlCompat.FROM_HTML_MODE_LEGACY)
        credits.movementMethod = LinkMovementMethod.getInstance()
        findViewById<View>(R.id.roadBack).setOnClickListener { finish() }
        findViewById<View>(R.id.roadStop).setOnClickListener {
            resetSearch()
            stopService(Intent(this, RoadService::class.java))
        }
        findViewById<View>(R.id.roadExplore).setOnClickListener {
            resetSearch()
            if (!RoadService.active) requestStart(null)
        }
        findViewById<View>(R.id.roadCancelEdit).setOnClickListener { edit(null) }
        findViewById<View>(R.id.roadClearRecent).setOnClickListener { clearPlaces(false) }
        findViewById<View>(R.id.roadClearPlaces).setOnClickListener { clearPlaces(true) }
        renderPlaces()
        // Multi-window can leave another instance resumed. Its refresh queues behind the deletion.
        clearedBy.observe(this) { source ->
            if (resumed && source !== instanceToken) {
                resetSearch()
                updatePlaces()
            }
        }
        speak.setOnClickListener {
            resetSearch()
            listening = true
            try {
                recognizer.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.road_target)))
            } catch (_: RuntimeException) {
                listening = false
                feedback(R.string.road_unavailable)
            }
        }
        input.setOnEditorActionListener { _, action, _ -> action == EditorInfo.IME_ACTION_SEARCH && submit.performClick() }
        submit.setOnClickListener { search(Search.SUBMIT) }
        RoadService.ui.observe(this) { state ->
            val setup = findViewById<View>(R.id.roadSetup)
            val visible = !state.running || state.exploring
            if (setup.isVisible && !visible) resetSearch()
            setup.isVisible = visible
            findViewById<View>(R.id.roadExplore).isVisible = !state.running && editing == null
            status.text = state.message.ifEmpty { getString(if (state.exploring) R.string.road_following else R.string.road_info) }
            controls.render(state)
        }
    }

    private lateinit var controls: RoadControls
    private var resumed = false
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        // Install after Android has restored the editable field.
        input.doAfterTextChanged {
            listening = false
            confirmed = null
            pendingExplore = false
            if (!restoringDraft) search(Search.SUGGEST)
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        resumed = true
        updatePlaces()
    }

    private fun submitSpeech() {
        val text = spoken ?: return
        if (!resumed || placesLoading) return
        spoken = null
        if (!canSearch) return
        input.setText(text)
        input.setSelection(input.length())
        search(Search.VOICE)
    }

    override fun onPause() {
        resumed = false
        confirmation.onPause()
        if (confirmation.awaitingRecognizer && answer != null) {
            // A spoken shortcut must be checked again before showing or accepting its answer.
            if (pendingShortcut != null) dialog?.hide()
        } else resetSearch()
        invalidatePlaces()
        super.onPause()
    }

    override fun onStop() {
        if (!confirmation.awaitingRecognizer || answer == null || dialog == null ||
            !canSearch || isFinishing || isChangingConfigurations) resetSearch()
        controls.dismiss()
        super.onStop()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        answer = null
        confirmation.close()
        super.onDestroy()
    }

    private fun feedback(message: Int? = null) {
        val view = findViewById<TextView>(R.id.roadFeedback)
        view.isVisible = message != null
        if (message != null) view.setText(message)
    }

    private fun resetSearch() {
        spoken = null
        lookup?.cancel()
        lookup = null
        dialog?.dismiss()
        dialog = null
        cancelAnswer()
        feedback()
        findViewById<LinearLayout>(R.id.roadResults).removeAllViews()
    }

    private fun search(mode: Search) {
        resetSearch()
        if (!canSearch || !resumed) return
        val query = input.text.toString().trim()
        val suggest = mode == Search.SUGGEST
        if (suggest && query.length < 3) return
        val key = RoadShortcut.parse(query)
        if (key != null) {
            val place = saved?.get(key)
            if (place != null) results(listOf(place), mode)
            else if (!suggest && saved != null) feedbackForShortcut(key)
            return
        }
        RoadPolicy.point(query)?.let {
            if (!suggest) results(listOf(RoadPlace(query, it)), mode)
            return
        }
        if (!RoadPolicy.maySearch(query)) {
            if (!suggest) input.error = getString(R.string.drive_bad_target)
            return
        }
        lookup = lifecycleScope.launch {
            if (suggest) delay(450)
            feedback(R.string.road_searching)
            val matches = withContext(Dispatchers.IO) { geocode(query) }
            ensureActive()
            if (!resumed || !canSearch || query != input.text.toString().trim()) return@launch
            feedback(if (matches.isEmpty()) R.string.road_no_results else null)
            results(matches, mode)
        }
    }

    @Suppress("DEPRECATION")
    private fun geocode(query: String): List<RoadPlace> = try {
        Geocoder(applicationContext).getFromLocationName(query, 5).orEmpty().mapNotNull { address ->
            if (!address.hasLatitude() || !address.hasLongitude()) return@mapNotNull null
            val point = RoutePoint(address.latitude, address.longitude)
            val label = address.getAddressLine(0)?.takeIf { it.isNotBlank() } ?: "${point.lat}, ${point.lon}"
            RoadPlace(label.take(240), point).takeIf { it.valid() }
        }.distinctBy { it.point }
    } catch (_: IOException) { emptyList() } catch (_: RuntimeException) { emptyList() }

    private fun results(matches: List<RoadPlace>, mode: Search) {
        if (mode != Search.SUGGEST && matches.size == 1) confirm(matches.single(), mode == Search.VOICE)
        else buttons(R.id.roadResults, matches)
    }

    private fun buttons(id: Int, entries: List<RoadPlace>) {
        val list = findViewById<LinearLayout>(id)
        list.removeAllViews()
        for (entry in entries) list.addView(Button(this, null, android.R.attr.buttonBarButtonStyle).apply {
            isAllCaps = false
            text = entry.label
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            minHeight = (48 * resources.displayMetrics.density).toInt()
            setOnClickListener { if (parent === list) confirm(entry) }
        })
    }

    private companion object {
        val placeUpdates = Mutex()
        val storageScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val clearedBy = MutableLiveData<Any>()
    }
    private val instanceToken = Any()

    private fun invalidatePlaces(): Long {
        saved = null
        renderPlaces()
        return ++placesGeneration
    }

    private fun updatePlaces(deleting: Boolean = false, change: (RoadPlaces.() -> Unit)? = null) {
        val generation = invalidatePlaces()
        placesLoading = true
        val app = applicationContext
        val source = instanceToken
        // Accepted mutations survive rotation, even when waiting for an earlier disk operation.
        val scope = if (change == null) lifecycleScope else storageScope
        val work = scope.async {
            try {
                val result = placeUpdates.withLock {
                    withContext(Dispatchers.IO) {
                        val store = RoadPlaces(app)
                        change?.invoke(store)
                        store.snapshot()
                    }
                }
                if (deleting) clearedBy.value = source
                result
            } catch (_: IOException) {
                Toast.makeText(app, R.string.road_storage_error, Toast.LENGTH_LONG).show()
                null
            }
        }
        lifecycleScope.launch {
            val snapshot = work.await()
            if (!resumed || generation != placesGeneration) return@launch
            saved = snapshot
            renderPlaces()
            pendingShortcut?.let { (key, place) ->
                if (snapshot?.get(key) == place && canSearch) dialog?.show() else resetSearch()
            }
            placesLoading = false
            confirmation.onPostResume()
            submitSpeech()
        }
    }

    private fun name(key: RoadShortcut) = getString(if (key == RoadShortcut.HOME) R.string.road_home else R.string.road_work)

    private fun renderPlaces() {
        val snapshot = saved
        val recent = snapshot?.recent.orEmpty()
        fun shortcut(id: Int, key: RoadShortcut) {
            val place = snapshot?.get(key)
            val button = findViewById<Button>(id)
            button.text = if (place == null) getString(R.string.road_set_place, name(key)) else name(key)
            button.isEnabled = snapshot != null
            button.setOnClickListener {
                if (snapshot != null && snapshot === saved && resumed) {
                    if (place == null) edit(key) else confirm(place, shortcut = key)
                }
            }
        }
        shortcut(R.id.roadHome, RoadShortcut.HOME)
        shortcut(R.id.roadWork, RoadShortcut.WORK)
        val cancel = findViewById<Button>(R.id.roadCancelEdit)
        cancel.isVisible = editing != null
        input.hint = editing?.let { getString(R.string.road_save_place, name(it)) } ?: getString(R.string.road_target)
        findViewById<Button>(R.id.roadStart).text = editing?.let { getString(R.string.road_set_place, name(it)) }
            ?: getString(R.string.road_start)
        findViewById<View>(R.id.roadShortcuts).isVisible = editing == null
        findViewById<View>(R.id.roadExplore).isVisible = editing == null && !RoadService.active
        findViewById<View>(R.id.roadHistory).isVisible = recent.isNotEmpty()
        buttons(R.id.roadRecent, recent)
        findViewById<View>(R.id.roadClearPlaces).isVisible = snapshot != null && snapshot != SavedPlaces()
    }

    private fun feedbackForShortcut(key: RoadShortcut) {
        input.error = getString(R.string.road_set_place, name(key))
    }

    private fun edit(key: RoadShortcut?) {
        resetSearch()
        if (editing == null && key != null) draft = input.text.toString()
        val text = if (key == null) draft.orEmpty() else ""
        if (key == null) draft = null
        editing = key
        restoringDraft = true
        try {
            input.setText(text)
            input.setSelection(text.length)
        } finally {
            restoringDraft = false
        }
        input.error = null
        renderPlaces()
        input.requestFocus()
    }

    private fun clearPlaces(all: Boolean) {
        resetSearch()
        dialog = AlertDialog.Builder(this)
            .setTitle(if (all) R.string.road_clear_places else R.string.road_clear_recent)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.road_delete) { prompt, _ ->
                if (!resumed || dialog !== prompt) return@setPositiveButton
                edit(null)
                updatePlaces(deleting = true) { if (all) clear() else clearRecent() }
            }.show()
    }

    private fun cancelAnswer() {
        pendingShortcut = null
        if (answer == null) return
        answer = null
        confirmation.cancel()
    }

    private fun confirm(place: RoadPlace, voice: Boolean = false, shortcut: RoadShortcut? = null) {
        resetSearch()
        if (!resumed || !canSearch) return
        val key = editing
        val title = if (key == null) getString(R.string.road_choose) else getString(R.string.road_save_place, name(key))
        val builder = AlertDialog.Builder(this).setTitle(title).setMessage(place.label)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(if (key == null) getString(R.string.road_go) else title, null)
        if (shortcut != null) builder.setNeutralButton(getString(R.string.road_edit_place, name(shortcut))) { _, _ -> edit(shortcut) }
        val prompt = builder.show()
        dialog = prompt
        prompt.setOnDismissListener {
            if (dialog === prompt) {
                dialog = null
                cancelAnswer()
            }
        }
        fun respond(yes: Boolean) {
            if (dialog !== prompt || !prompt.isShowing || !resumed) return
            if (pendingShortcut != null && saved == null) return
            resetSearch()
            if (!yes || !canSearch) return
            if (key != null) {
                updatePlaces { save(key, place) }
                edit(null)
            } else {
                updatePlaces { remember(place) }
                requestStart(place.point)
            }
        }
        prompt.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener { respond(true) }
        prompt.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener { respond(false) }
        if (voice && key == null) {
            pendingShortcut = RoadShortcut.parse(input.text.toString())?.let { it to place }
            answer = ::respond
            confirmation.ask(place.label)
        }
    }

    private fun requestStart(point: RoutePoint?) {
        if (RoadService.active) {
            if (point != null && RoadService.ui.value?.exploring == true) RoadService.navigate(point)
            return
        }
        if (Build.VERSION.SDK_INT >= 34 && MapProjectionService.active.value == true) {
            status.setText(R.string.road_busy)
            return
        }
        confirmed = point
        pendingExplore = point == null
        val requested = mutableListOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) requested.add(POST_NOTIFICATIONS)
        if (requested.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) startConfirmed()
        else permissions.launch(requested.toTypedArray())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        confirmed?.let { outState.putDoubleArray("pendingPoint", doubleArrayOf(it.lat, it.lon)) }
        outState.putBoolean("listening", listening)
        outState.putBoolean("pendingExplore", pendingExplore)
        outState.putString("editing", editing?.name)
        draft?.let { outState.putString("routeDraft", it) }
        super.onSaveInstanceState(outState)
    }

    private fun startConfirmed() {
        val point = confirmed
        if (point == null && !pendingExplore) return
        confirmed = null
        pendingExplore = false
        if (checkSelfPermission(ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            status.setText(R.string.road_permission)
            return
        }
        if (RoadService.active) {
            if (point != null && RoadService.ui.value?.exploring == true) RoadService.navigate(point)
            return
        }
        val service = Intent(this, RoadService::class.java)
        if (point == null) service.putExtra("explore", true)
        else service.putExtra("lat", point.lat).putExtra("lon", point.lon)
        try {
            ContextCompat.startForegroundService(this, service)
        } catch (_: RuntimeException) { status.setText(R.string.road_permission) }
    }
}