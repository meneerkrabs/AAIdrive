package me.hufman.androidautoidrive.carapp.guidance

import android.graphics.Color
import android.os.Build
import io.bimmergestalt.idriveconnectkit.RHMIDimensions
import io.bimmergestalt.idriveconnectkit.android.CarAppAssetResources
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.carapp.CarAppService
import me.hufman.androidautoidrive.projection.MapProjectionService
import me.hufman.androidautoidrive.utils.GraphicsHelpersAndroid

/** Register only a read-only menu entry. Only the phone UI can initiate projection. */
class LiveMapService : CarAppService() {
	@Volatile private var screen: LiveMapScreen? = null
	override fun shouldStartApp() = Build.VERSION.SDK_INT >= 34

	override fun onCarStart() {
		val next = LiveMapScreen(requireNotNull(handler), getString(R.string.live_map_idle))
		val icon = requireNotNull(getDrawable(R.drawable.ic_navigation_feather)).mutate().apply { setTint(Color.WHITE) }
		val app = GuidanceApp(iDriveConnectionStatus, { securityAccess.signChallenge(challenge = it) },
				CarAppAssetResources(applicationContext, "smartthings"), RHMIDimensions.create(carInformation.capabilities),
				getString(R.string.live_map_label), GraphicsHelpersAndroid().compress(icon, 48, 48), next::render)
		synchronized(this) {
			if (!running) app.disconnect() else {
				screen?.close()
				screen = next
				next.attach(app)
			}
		}
	}

	override fun onCarStop() {
		val previous = synchronized(this) { screen.also { screen = null } }
		if (previous?.close() == true && Build.VERSION.SDK_INT >= 34) {
			MapProjectionService.stopIfDisconnected(applicationContext)
		}
	}
}
