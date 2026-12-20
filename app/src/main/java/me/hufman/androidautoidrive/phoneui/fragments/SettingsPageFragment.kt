package me.hufman.androidautoidrive.phoneui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.phoneui.NavHostActivity
import me.hufman.androidautoidrive.updates.*
import me.hufman.androidautoidrive.databinding.SettingsPageBinding
import me.hufman.androidautoidrive.phoneui.viewmodels.LanguageSettingsModel
import me.hufman.androidautoidrive.phoneui.viewmodels.viewModels

class SettingsPageFragment: Fragment() {
	val viewModel by viewModels<LanguageSettingsModel> { LanguageSettingsModel.Factory(requireContext().applicationContext) }

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
		val binding = SettingsPageBinding.inflate(inflater, container, false)
		binding.lifecycleOwner = viewLifecycleOwner
		binding.viewModel = viewModel
		bindUpdates(binding)
		return binding.root
	}

	override fun onResume() {
		super.onResume()
		// Use the very same cancelable, verified flow as a manual tap, including Android permission.
		if ((requireActivity() as NavHostActivity).takeUpdateRequest()) {
			requireView().findViewById<View>(R.id.updateInstall).performClick()
		}
	}

	private fun bindUpdates(binding: SettingsPageBinding) {
		val host = requireActivity() as NavHostActivity
		val updates = host.updates
		var download: Job? = null
		binding.updateAutomatic.isChecked = updates.automatic
		binding.updateAutomatic.setOnCheckedChangeListener { _, enabled -> updates.automatic = enabled }
		binding.updateCheck.setOnClickListener { updates.check(host.vehicleConnected, manual = true) }
		updates.state.observe(viewLifecycleOwner) { state ->
			val asset = state.asset
			binding.updateCheck.isEnabled = !state.busy
			binding.updateStatus.text = listOfNotNull(
				asset?.let { getString(R.string.update_available, it.version, it.name) },
				state.message.takeIf { it != 0 }?.let { getString(it) }
			).joinToString("\n")
			binding.updateInstall.visibility = if (asset == null) View.GONE else View.VISIBLE
			binding.updateInstall.setText(if (state.busy) android.R.string.cancel else R.string.update_install)
			binding.updateInstall.isEnabled = state.message != R.string.update_confirm
		}
		binding.updateInstall.setOnClickListener {
			val state = updates.state.value ?: return@setOnClickListener
			val asset = state.asset ?: return@setOnClickListener
			if (state.busy) {
				download?.cancel()
				return@setOnClickListener
			}
			fun canPrompt() = isResumed && !host.isFinishing && !host.updateBlocked
			if (!canPrompt()) {
				updates.state.value = UpdateState(asset, R.string.update_vehicle)
				return@setOnClickListener
			}
			download = viewLifecycleOwner.lifecycleScope.launch {
				var result = UpdateState(asset, R.string.update_cancelled)
				try {
					val permission = host.installPermissionIntent()
					if (permission != null) {
						startActivity(permission)
						result = UpdateState(asset, R.string.update_permission)
						return@launch
					}
					updates.state.value = UpdateState(asset, R.string.update_working, true)
					val installed = withTimeout(600000) {
						host.applicationContext.installUpdate(asset, ::canPrompt) { intent ->
							updates.state.value = UpdateState(asset, R.string.update_confirm, true)
							startActivity(intent)
						}
					}
					if (installed) result = UpdateState(message = R.string.update_latest)
				} catch (e: Exception) {
					ensureActive()
					result = UpdateState(asset, R.string.update_failed)
				} finally {
					updates.state.value = result
				}
			}
		}
	}
}
