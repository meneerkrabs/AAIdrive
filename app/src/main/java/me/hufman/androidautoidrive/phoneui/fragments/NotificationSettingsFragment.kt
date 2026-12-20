package me.hufman.androidautoidrive.phoneui.fragments

import android.app.AlertDialog
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.hufman.androidautoidrive.AppSettings
import me.hufman.androidautoidrive.MutableAppSettingsReceiver
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.StoredSet
import me.hufman.androidautoidrive.databinding.NotificationSettingsBinding
import me.hufman.androidautoidrive.notifications.NotificationsState
import me.hufman.androidautoidrive.phoneui.viewmodels.CarCapabilitiesViewModel
import me.hufman.androidautoidrive.phoneui.viewmodels.NotificationSettingsModel
import me.hufman.androidautoidrive.phoneui.viewmodels.viewModels

class NotificationSettingsFragment: Fragment() {
	val capabilities by viewModels<CarCapabilitiesViewModel> { CarCapabilitiesViewModel.Factory(requireContext().applicationContext) }
	val settingsModel by viewModels<NotificationSettingsModel> { NotificationSettingsModel.Factory(requireContext().applicationContext) }
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
		val binding = NotificationSettingsBinding.inflate(inflater, container, false)
		binding.lifecycleOwner = viewLifecycleOwner
		binding.capabilities = capabilities
		binding.settings = settingsModel
		binding.notificationAlertApps.setOnClickListener { button ->
			button.isEnabled = false
			viewLifecycleOwner.lifecycleScope.launch {
				try {
					chooseAlertApps()
				} finally {
					button.isEnabled = true
				}
			}
		}
		return binding.root
	}

	private var appDialog: AlertDialog? = null

	private suspend fun chooseAlertApps() {
		val context = requireContext()
		val stored = StoredSet(MutableAppSettingsReceiver(context), AppSettings.KEYS.NOTIFICATIONS_MUTED_APPS)
		val muted = stored.getAll()
		val apps = withContext(Dispatchers.IO) {
			// Keep non-launchable notification sources and saved overrides editable too.
			val names = muted.associateWith { it }.toMutableMap()
			NotificationsState.cloneNotifications().forEach { names[it.packageName] = it.appName.ifBlank { it.packageName } }
			try {
				context.getSystemService(LauncherApps::class.java)?.getActivityList(null, Process.myUserHandle())?.forEach {
					names[it.applicationInfo.packageName] = it.label.toString()
				}
			} catch (_: SecurityException) {
				// A restricted profile may only expose active sources.
			}
			names.entries.sortedBy { it.value.lowercase() }
		}
		val labels = apps.map { if (it.key == it.value) it.key else "${it.value}\n${it.key}" }.toTypedArray()
		val checked = BooleanArray(apps.size) { apps[it].key !in muted }
		appDialog = AlertDialog.Builder(context)
				.setTitle(R.string.notification_alert_apps)
				.setMultiChoiceItems(labels, checked) { _, index, allowed ->
					if (allowed) muted.remove(apps[index].key) else muted.add(apps[index].key)
				}
				.setNegativeButton(android.R.string.cancel, null)
				.setPositiveButton(android.R.string.ok) { _, _ -> stored.setAll(muted) }
				.show()
	}

	override fun onDestroyView() {
		appDialog?.dismiss()
		appDialog = null
		super.onDestroyView()
	}
}