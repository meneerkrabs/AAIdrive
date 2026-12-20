package me.hufman.androidautoidrive.phoneui.controllers

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionObserver
import io.bimmergestalt.idriveconnectkit.android.security.SecurityAccess
import me.hufman.androidautoidrive.AppSettings
import me.hufman.androidautoidrive.BuildConfig
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.phoneui.DonationRequest
import me.hufman.androidautoidrive.phoneui.supportDiagnostics

class SupportPageController(private val saveReport: (String) -> Unit) {
	fun onClickDiagnostics(view: View) {
		val context = view.context
		val security = SecurityAccess.getInstance(context.applicationContext)
		val report = supportDiagnostics(
			versionName = BuildConfig.VERSION_NAME,
			versionCode = BuildConfig.VERSION_CODE,
			androidApi = Build.VERSION.SDK_INT,
			securityInstalled = SecurityAccess.installedSecurityServices.isNotEmpty(),
			securityConnecting = security.isConnecting(),
			securityConnected = security.isConnected(),
			idriveConnected = IDriveConnectionObserver().isConnected,
			notifications = AppSettings[AppSettings.KEYS.ENABLED_NOTIFICATIONS].toBoolean(),
			calendar = AppSettings[AppSettings.KEYS.ENABLED_CALENDAR].toBoolean(),
			maps = AppSettings[AppSettings.KEYS.ENABLED_MAPS].toBoolean()
		)
		AlertDialog.Builder(context)
			.setTitle(R.string.diagnostics_preview)
			.setMessage(report)
			.setNegativeButton(android.R.string.cancel, null)
			.setNeutralButton(R.string.diagnostics_save) { _, _ -> saveReport(report) }
			.setPositiveButton(R.string.diagnostics_share) { _, _ ->
				val send = Intent(Intent.ACTION_SEND).apply {
					type = "text/plain"
					putExtra(Intent.EXTRA_TEXT, report)
				}
				context.startActivity(Intent.createChooser(send, context.getString(R.string.diagnostics_share)))
			}
			.show()
	}

	fun onClickDonations(view: View) {
		val intent = Intent(Intent.ACTION_VIEW).apply {
			data = Uri.parse(DonationRequest.DONATION_URL)
			flags = Intent.FLAG_ACTIVITY_NEW_TASK
		}
		view.context.startActivity(intent)
	}
	fun onClickFeedback(view: View) {
		val intent = Intent(Intent.ACTION_VIEW).apply {
			data = Uri.parse("https://github.com/meneerkrabs/AAIdrive/discussions")
			flags = Intent.FLAG_ACTIVITY_NEW_TASK
		}
		view.context.startActivity(intent)
	}
	fun onClickIssues(view: View) {
		val intent = Intent(Intent.ACTION_VIEW).apply {
			data = Uri.parse("https://github.com/meneerkrabs/AAIdrive/issues")
			flags = Intent.FLAG_ACTIVITY_NEW_TASK
		}
		view.context.startActivity(intent)
	}
	fun onClickShare(view: View) {
		val intent = Intent(Intent.ACTION_VIEW).apply {
			data = Uri.parse("https://github.com/BimmerGestalt/AAIdrive")
			flags = Intent.FLAG_ACTIVITY_NEW_TASK
		}
		view.context.startActivity(intent)
	}
	fun onClickPrivacy(view: View) {
		val intent = Intent(Intent.ACTION_VIEW).apply {
			data = Uri.parse("https://github.com/BimmerGestalt/AAIdrive#privacy")
			flags = Intent.FLAG_ACTIVITY_NEW_TASK
		}
		view.context.startActivity(intent)
	}
}