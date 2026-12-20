package me.hufman.androidautoidrive.addons

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.drawable.ColorDrawable
import me.hufman.androidautoidrive.utils.PackageManagerCompat.getPackageInfoCompat
import me.hufman.androidautoidrive.utils.PackageManagerCompat.queryIntentServicesCompat
import me.hufman.androidautoidrive.utils.PackageManagerCompat.resolveActivityCompat

class AddonDiscovery(val packageManager: PackageManager) {
	companion object {
		const val PERMISSION_NORMAL = "io.bimmergestalt.permission.CDS_normal"
		const val PERMISSION_PERSONAL = "io.bimmergestalt.permission.CDS_personal"
		const val INTENT_CONNECTION_SERVICE = "io.bimmergestalt.carconnection.service"
		const val INTENT_DATA_SERVICE = "io.bimmergestalt.cardata.service"

		private const val ACTION_APPLICATION_PREFERENCES = "android.intent.action.APPLICATION_PREFERENCES"  // API 24
	}

	private fun resolveIntent(intent: Intent): Intent? {
		val resolveInfo = packageManager.resolveActivityCompat(intent, 0)
		if (resolveInfo != null) {
			intent.setClassName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name)
			return intent
		}
		return null
	}

	private fun loadApp(packageName: String): AddonAppInfo {
		val pkg = packageManager.getPackageInfoCompat(packageName, PackageManager.GET_PERMISSIONS)
		val name = pkg?.applicationInfo?.loadLabel(packageManager)?.toString() ?: ""
		val icon = pkg?.applicationInfo?.loadIcon(packageManager) ?: ColorDrawable(0)
		val permissions = pkg?.requestedPermissions.orEmpty()
		return AddonAppInfo(name, icon, packageName).apply {
			intentOpen = resolveIntent(Intent(Intent.ACTION_MAIN).setPackage(packageName))
			intentSettings = resolveIntent(Intent(ACTION_APPLICATION_PREFERENCES).setPackage(packageName))
			cdsNormalRequested = PERMISSION_NORMAL in permissions
			cdsPersonalRequested = PERMISSION_PERSONAL in permissions
			cdsNormalGranted = cdsNormalRequested && packageManager.checkPermission(PERMISSION_NORMAL, packageName) == PERMISSION_GRANTED
			cdsPersonalGranted = cdsPersonalRequested && packageManager.checkPermission(PERMISSION_PERSONAL, packageName) == PERMISSION_GRANTED
		}
	}

	fun discoverApps(): List<AddonAppInfo> {
		val discovered = HashMap<String, AddonAppInfo>()
		val intentDataService = Intent(INTENT_DATA_SERVICE)
		packageManager.queryIntentServicesCompat(intentDataService, 0).forEach { resolveInfo ->
			val packageName = resolveInfo.serviceInfo.packageName
			val app = loadApp(packageName)
			if (app.cdsNormalRequested || app.cdsPersonalRequested) {
				app.intentDataService = Intent(INTENT_DATA_SERVICE).setPackage(packageName)
				discovered[packageName] = app
			}
		}

		val intentCarService = Intent(INTENT_CONNECTION_SERVICE)
		packageManager.queryIntentServicesCompat(intentCarService, 0).forEach { resolveInfo ->
			val packageName = resolveInfo.serviceInfo.packageName
			// Keep the existing data-service precedence for packages exposing both roles.
			discovered.getOrPut(packageName) {
				loadApp(packageName).apply {
					intentConnectionService = Intent(INTENT_CONNECTION_SERVICE).setPackage(packageName)
					// The direct connection is independent of Android's CDS permissions.
					carConnectionRequested = true
					carConnectionGranted = true
				}
			}
		}

		val results = ArrayList(discovered.values)
		results.sortBy { it.name }

		return results
	}
}