package me.hufman.androidautoidrive.phoneui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.phoneui.saveDiagnostics
import me.hufman.androidautoidrive.databinding.SupportPageBinding
import me.hufman.androidautoidrive.phoneui.controllers.SupportPageController
import me.hufman.androidautoidrive.phoneui.viewmodels.SupportPageModel
import me.hufman.androidautoidrive.phoneui.viewmodels.viewModels

class SupportPageFragment: Fragment() {
	val viewModel by viewModels<SupportPageModel>()
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
		val binding = SupportPageBinding.inflate(inflater, container, false)
		binding.lifecycleOwner = viewLifecycleOwner
		binding.viewModel = viewModel
		binding.controller = SupportPageController { report ->
			pendingReport = report
			try {
				createDocument.launch("AAIdrive-diagnostics.txt")
			} catch (_: ActivityNotFoundException) {
				pendingReport = null
				Toast.makeText(requireContext(), R.string.diagnostics_save_failed, Toast.LENGTH_LONG).show()
			}
		}
		return binding.root
	}

	private var pendingReport: String? = null
	private val createDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
		val preview = pendingReport
		pendingReport = null
		if (uri != null && preview != null) {
			val context = requireContext().applicationContext
			lifecycleScope.launch {
				val saved = withContext(Dispatchers.IO) {
					saveDiagnostics(preview) { context.contentResolver.openOutputStream(uri, "wt") }
				}
				if (!saved) Toast.makeText(context, R.string.diagnostics_save_failed, Toast.LENGTH_LONG).show()
			}
		}
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		pendingReport = savedInstanceState?.getString("pendingReport")
	}

	override fun onSaveInstanceState(outState: Bundle) {
		super.onSaveInstanceState(outState)
		outState.putString("pendingReport", pendingReport)
	}
}