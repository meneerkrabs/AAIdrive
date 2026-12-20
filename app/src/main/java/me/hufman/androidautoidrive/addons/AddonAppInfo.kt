package me.hufman.androidautoidrive.addons

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import me.hufman.androidautoidrive.R

data class AddonAppInfo(val name: String, val icon: Drawable, val packageName: String) {
	var intentOpen: Intent? = null
	var intentSettings: Intent? = null
	var intentConnectionService: Intent? = null
	var intentDataService: Intent? = null

	var cdsNormalRequested: Boolean = false
	var cdsNormalGranted: Boolean = false
	var cdsPersonalRequested: Boolean = false
	var cdsPersonalGranted: Boolean = false
	var carConnectionRequested: Boolean = false
	var carConnectionGranted: Boolean = false

	fun featuresString(): Context.() -> String {
		val appInfo = this
		return {
			fun permission(label: Int) = if (appInfo.carConnectionRequested) {
				getString(R.string.addon_android_permission, getString(label))
			} else getString(label)

			listOfNotNull(
				if (appInfo.carConnectionRequested) {
					if (appInfo.carConnectionGranted) getString(R.string.addon_direct_access) else getString(R.string.addonConnectionPermissionDeclined)
				} else null,
				if (appInfo.cdsNormalRequested) {
					permission(if (appInfo.cdsNormalGranted) R.string.addonNormalPermissionGranted else R.string.addonNormalPermissionDeclined)
				} else null,
				if (appInfo.cdsPersonalRequested) {
					permission(if (appInfo.cdsPersonalGranted) R.string.addonPersonalPermissionGranted else R.string.addonPersonalPermissionDeclined)
				} else null
			).joinToString("\n")
		}
	}

	override fun equals(other: Any?): Boolean {
		if (this === other) return true
		if (javaClass != other?.javaClass) return false

		other as AddonAppInfo

		if (name != other.name) return false
		if (packageName != other.packageName) return false

		return true
	}

	override fun hashCode(): Int {
		var result = name.hashCode()
		result = 31 * result + packageName.hashCode()
		return result
	}

}
