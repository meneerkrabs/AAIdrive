package me.hufman.androidautoidrive.phoneui.fragments

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import me.hufman.androidautoidrive.R

internal enum class UsbPage { USB, SETTINGS }

internal fun openUsbPage(start: (UsbPage) -> Boolean) = UsbPage.values().any { page ->
    try {
        start(page)
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

internal fun Context.showUsbHelp() {
    AlertDialog.Builder(this)
        .setTitle(R.string.usb_help)
        .setMessage(R.string.usb_instructions)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.usb_open) { _, _ ->
            // No public USB details intent. Some OEMs hide or replace the AOSP activity.
            openUsbPage { page ->
                val intent = when (page) {
                    UsbPage.USB -> Intent().setClassName("com.android.settings", "com.android.settings.Settings\$UsbDetailsActivity")
                    UsbPage.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
                }
                startActivity(intent)
                true
            }
        }.show()
}
