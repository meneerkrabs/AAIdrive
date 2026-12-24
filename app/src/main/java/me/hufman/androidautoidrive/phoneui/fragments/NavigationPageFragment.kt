package me.hufman.androidautoidrive.phoneui.fragments

import android.app.Activity
import me.hufman.androidautoidrive.road.RoadActivity
import me.hufman.androidautoidrive.road.RoadService
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.widget.Button
import android.widget.TextView
import androidx.lifecycle.asLiveData
import me.hufman.androidautoidrive.projection.CaptureStatus
import me.hufman.androidautoidrive.projection.MapFrames
import me.hufman.androidautoidrive.projection.MapOutput
import androidx.activity.result.contract.ActivityResultContracts
import me.hufman.androidautoidrive.drive.PhoneRoute
import me.hufman.androidautoidrive.projection.MapProjectionService

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.AutoCompleteTextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.carapp.navigation.*
import me.hufman.androidautoidrive.databinding.NavigationStatusBindingImpl
import me.hufman.androidautoidrive.maps.MapPlaceSearch
import me.hufman.androidautoidrive.maps.MapResult
import me.hufman.androidautoidrive.maps.PlaceSearchProvider
import me.hufman.androidautoidrive.phoneui.adapters.DataBoundArrayAdapter
import me.hufman.androidautoidrive.phoneui.controllers.NavSearchFilter
import me.hufman.androidautoidrive.phoneui.controllers.NavigationSearchController
import me.hufman.androidautoidrive.phoneui.viewmodels.NavigationStatusModel
import me.hufman.androidautoidrive.phoneui.viewmodels.MapResultViewModel
import me.hufman.androidautoidrive.phoneui.viewmodels.viewModels

class NavigationPageFragment: Fragment() {
	private var shareSession: String? = null
	private val shareMap = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
		val owner = shareSession
		shareSession = null
		val consent = result.data
		if (Build.VERSION.SDK_INT >= 34 && result.resultCode == Activity.RESULT_OK && consent != null) {
			try {
				if (owner == null || owner != MapFrames.owner) {
					Toast.makeText(requireContext(), R.string.live_map_connect, Toast.LENGTH_LONG).show()
				} else MapProjectionService.start(requireContext(), consent, owner)
			} catch (_: RuntimeException) {
				Toast.makeText(requireContext(), R.string.live_map_failed, Toast.LENGTH_LONG).show()
			}
		}
	}

	private fun bindLiveMap(root: View) {
		val manager = if (Build.VERSION.SDK_INT >= 34) requireContext().getSystemService(MediaProjectionManager::class.java) else null
		val waiting = root.findViewById<View>(R.id.navigationWaiting)
		val display = MapFrames.output.asLiveData()
		fun updateWaiting() {
			val output = display.value ?: return
			val show = NavigationHub.showWaiting(output, viewModel.isConnected.value == true, manager != null)
			waiting.visibility = if (show) View.VISIBLE else View.GONE
		}
		viewModel.isConnected.observe(viewLifecycleOwner) { updateWaiting() }
		val car = root.findViewById<TextView>(R.id.liveMapOutput)
		display.observe(viewLifecycleOwner) { output ->
			updateWaiting()
			car.setText(when (output) {
				MapOutput.OFFLINE -> R.string.live_map_connect
				MapOutput.CLOSED -> R.string.live_map_open_car
				MapOutput.READY -> R.string.live_map_ready
				MapOutput.ERROR -> R.string.live_map_write_error
			})
		}
		if (Build.VERSION.SDK_INT < 34 || manager == null) return
		root.findViewById<View>(R.id.liveMapPanel).visibility = View.VISIBLE
		val button = root.findViewById<Button>(R.id.liveMap)
		val optional = root.findViewById<TextView>(R.id.liveMapOptional)
		val capture = root.findViewById<TextView>(R.id.liveMapCapture)
		MapProjectionService.captureStatus.observe(viewLifecycleOwner) { status ->
			capture.visibility = if (status == CaptureStatus.OFF) View.GONE else View.VISIBLE
			when (status) {
				CaptureStatus.WAITING_VISIBILITY -> capture.setText(R.string.live_map_visibility)
				CaptureStatus.HIDDEN -> capture.setText(R.string.live_map_hidden)
				CaptureStatus.WAITING_FRAME -> capture.setText(R.string.live_map_wait_image)
				CaptureStatus.RECEIVING -> capture.setText(R.string.live_map_receiving)
				CaptureStatus.PAUSED -> capture.setText(R.string.live_map_paused)
				CaptureStatus.OFF -> capture.text = null
			}
		}
		MapProjectionService.active.observe(viewLifecycleOwner) { sharing ->
			optional.visibility = if (sharing) View.GONE else View.VISIBLE
			button.setText(if (sharing) R.string.live_map_stop else R.string.live_map_action)
		}
		button.setOnClickListener {
			if (RoadService.active) Toast.makeText(requireContext(), R.string.road_busy, Toast.LENGTH_LONG).show()
			else if (MapProjectionService.active.value == true) MapProjectionService.stop(requireContext())
			else try {
				val owner = MapFrames.owner
				if (owner == null) {
					Toast.makeText(requireContext(), R.string.live_map_connect, Toast.LENGTH_LONG).show()
					return@setOnClickListener
				}
				androidx.appcompat.app.AlertDialog.Builder(requireContext())
					.setTitle(R.string.live_map_action)
					.setMessage(R.string.live_map_warning)
					.setNegativeButton(android.R.string.cancel, null)
					.setPositiveButton(android.R.string.ok) { _, _ ->
						if (isResumed && owner == MapFrames.owner) {
							shareSession = owner
							try {
								shareMap.launch(manager.createScreenCaptureIntent())
							} catch (_: RuntimeException) {
								shareSession = null
								Toast.makeText(requireContext(), R.string.live_map_failed, Toast.LENGTH_LONG).show()
							}
						}
					}.show()
			} catch (_: RuntimeException) {
				Toast.makeText(requireContext(), R.string.live_map_failed, Toast.LENGTH_LONG).show()
			}
		}
	}

	val viewModel by viewModels<NavigationStatusModel> { NavigationStatusModel.Factory(requireContext().applicationContext) }
	val placeSearch by lazy { PlaceSearchProvider(requireContext()).getInstance() }
	val filter by lazy { NavSearchFilter(placeSearch, viewModel.autocompleteResults) }
	val adapter by lazy { DataBoundArrayAdapter(requireContext(), R.layout.navigation_listitem, viewModel.autocompleteResults, null, filter) }
	val navParser by lazy { NavigationParser(AndroidGeocoderSearcher(requireContext().applicationContext), URLRedirector()) }
	val navTrigger by lazy { NavigationTriggerDeterminator(requireContext().applicationContext) }
	val controller by lazy { NavigationSearchController(lifecycleScope, navParser, placeSearch, navTrigger, viewModel) }

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
		val binding = NavigationStatusBindingImpl.inflate(inflater, container, false)
		binding.lifecycleOwner = viewLifecycleOwner
		binding.viewModel = viewModel

		var selectedResult: MapResult? = null
		viewModel.query.observe(viewLifecycleOwner) { query ->
			if (query != selectedResult?.toString()) selectedResult = null
			viewModel.searchFailed.value = false
		}

		// autocomplete behaviors
		val autocomplete = binding.root.findViewById<AutoCompleteTextView>(R.id.txtNavigationAddress)
		autocomplete.setAdapter(adapter)
		bindLiveMap(binding.root)
		binding.root.findViewById<View>(R.id.driveAudio).setOnClickListener {
			if (!childFragmentManager.isStateSaved && childFragmentManager.findFragmentByTag("driveAudio") == null) {
				DriveAudioDialog().showNow(childFragmentManager, "driveAudio")
			}
		}
		fun launch(provider: String?, uri: String?, allowLauncher: Boolean = false, secondary: String? = null) {
			if (uri == null && (!allowLauncher || autocomplete.text.isNotBlank())) {
				autocomplete.error = getString(if (autocomplete.text.isBlank()) R.string.drive_enter_address else R.string.drive_bad_target)
				return
			}
			fun open(intent: Intent?): Boolean {
				if (intent == null) return false
				return try {
					startActivity(intent)
					true
				} catch (_: ActivityNotFoundException) {
					false
				} catch (_: SecurityException) {
					false
				}
			}
			if (uri != null && open(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(provider))) return
			if (uri != null && secondary != null && open(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(secondary))) return
			if (allowLauncher && provider != null && open(requireContext().packageManager.getLaunchIntentForPackage(provider))) {
				if (uri != null) Toast.makeText(requireContext(), R.string.drive_no_handoff, Toast.LENGTH_LONG).show()
				return
			}
			Toast.makeText(requireContext(), R.string.drive_maps_missing, Toast.LENGTH_LONG).show()
		}
		fun phoneDestination() = NavigationHub.destination(autocomplete.text.toString(), selectedResult)
		val openRoad = binding.root.findViewById<View>(R.id.openRoad)
		openRoad.setOnClickListener {
			autocomplete.dismissDropDown()
			startActivity(Intent(requireContext(), RoadActivity::class.java).putExtra("destination", phoneDestination()))
		}
		binding.root.findViewById<View>(R.id.startPhoneMaps).setOnClickListener {
			launch("com.google.android.apps.maps", PhoneRoute.maps(phoneDestination()))
		}
		binding.root.findViewById<View>(R.id.startWaze).setOnClickListener {
			launch("com.waze", PhoneRoute.waze(phoneDestination()))
		}
		binding.root.findViewById<View>(R.id.startFlitsmeister).setOnClickListener {
			launch("nl.flitsmeister", PhoneRoute.flitsmeister(phoneDestination()), allowLauncher = true)
		}
		binding.root.findViewById<View>(R.id.startHere).setOnClickListener {
			launch(PhoneRoute.HERE_PACKAGE, PhoneRoute.here(phoneDestination()))
		}
		binding.root.findViewById<View>(R.id.startOsmAnd).setOnClickListener {
			launch(PhoneRoute.OSMAND_PACKAGE, PhoneRoute.osmand(phoneDestination()), secondary = PhoneRoute.OSMAND_PLUS_PACKAGE)
		}
		binding.root.findViewById<View>(R.id.startOpenStreetMap).setOnClickListener {
			launch(null, PhoneRoute.openStreetMap(phoneDestination()))
		}
		autocomplete.onItemClickListener = AdapterView.OnItemClickListener { adapterView, _, index, _ ->
			val result = (adapterView.getItemAtPosition(index) as? MapResultViewModel)?.result
					?: return@OnItemClickListener
			autocomplete.setText(result.toString(), false)
			autocomplete.setSelection(autocomplete.length())
			selectedResult = result
		}
		fun startCarNavigation() {
			if (viewModel.isConnected.value != true || autocomplete.text.isBlank()) return
			val result = selectedResult
			if (result != null) controller.startNavigation(result)
			else controller.startNavigation(autocomplete.text.toString())
		}
		binding.root.findViewById<View>(R.id.startCarNavigation).setOnClickListener { startCarNavigation() }
		autocomplete.setOnEditorActionListener { _, actionId, event ->
			// Leave Enter on a highlighted suggestion to AutoCompleteTextView.
			if (autocomplete.isPopupShowing && autocomplete.listSelection >= 0) return@setOnEditorActionListener false
			val submit = if (event == null) actionId == EditorInfo.IME_ACTION_SEARCH
			else event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN &&
					event.repeatCount == 0 && event.hasNoModifiers()
			if (submit) openRoad.performClick()
			submit
		}
		// when NavController updates the query with the full result address
		// it triggers the autocomplete popup, so close it
		viewModel.searchStatus.observe(viewLifecycleOwner) {
			autocomplete.dismissDropDown()
		}
		return binding.root
	}

	inner class NavPageSearchFilter(api: MapPlaceSearch, output: MutableList<MapResultViewModel>): NavSearchFilter(api, output) {
		override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
			super.publishResults(constraint, results)
			adapter.notifyDataSetChanged()
		}
	}

}