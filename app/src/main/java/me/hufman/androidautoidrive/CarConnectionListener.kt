package me.hufman.androidautoidrive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
import io.bimmergestalt.idriveconnectkit.android.IDriveConnectionReceiver

/**
 * Starts the MainService when the car announces a connection
 */
class CarConnectionListener: BroadcastReceiver() {
	private val TAG = "CarConnectionListener"

	override fun onReceive(context: Context?, intent: Intent?) {
		if (context == null || intent == null) return
		// car changed connection status
		Log.i(TAG, "Received car status announcement: ${intent.action}")

		// A detach is not a user stop. The running service observes the live link
		// and owns its recovery deadline. Never wake a stopped service for a detach.
		if (intent.action == IDriveConnectionReceiver.INTENT_ATTACHED ||
				intent.action == "me.hufman.androidautoidrive.CarConnectionListener_START") {
			MainService.requestStart(context)
		}
	}

	fun register(context: Context) {
		ContextCompat.registerReceiver(context, this, IntentFilter(IDriveConnectionReceiver.INTENT_ATTACHED), RECEIVER_NOT_EXPORTED)
		ContextCompat.registerReceiver(context, this, IntentFilter(IDriveConnectionReceiver.INTENT_DETACHED), RECEIVER_NOT_EXPORTED)
	}
	fun unregister(context: Context) {
		context.unregisterReceiver(this)
	}
}