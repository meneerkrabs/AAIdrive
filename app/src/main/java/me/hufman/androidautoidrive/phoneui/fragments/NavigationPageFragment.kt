package me.hufman.androidautoidrive.phoneui.fragments

import me.hufman.androidautoidrive.drive.PhoneRoute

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
		fun launch(provider: String, uri: String?, allowLauncher: Boolean = false) {
			if (uri == null && !allowLauncher) {
				autocomplete.error = getString(R.string.drive_enter_address)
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
			if (allowLauncher && open(requireContext().packageManager.getLaunchIntentForPackage(provider))) {
				if (uri != null) Toast.makeText(requireContext(), R.string.drive_no_handoff, Toast.LENGTH_LONG).show()
				return
			}
			Toast.makeText(requireContext(), R.string.drive_maps_missing, Toast.LENGTH_LONG).show()
		}
		fun phoneDestination() = selectedResult?.location?.let { "${it.latitude},${it.longitude}" }
				?: autocomplete.text.toString()
		binding.root.findViewById<View>(R.id.startPhoneMaps).setOnClickListener {
			launch("com.google.android.apps.maps", PhoneRoute.maps(phoneDestination()))
		}
		binding.root.findViewById<View>(R.id.startWaze).setOnClickListener {
			launch("com.waze", PhoneRoute.waze(phoneDestination()))
		}
		binding.root.findViewById<View>(R.id.startFlitsmeister).setOnClickListener {
			launch("nl.flitsmeister", PhoneRoute.flitsmeister(phoneDestination()), allowLauncher = true)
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
			if (submit) startCarNavigation()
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