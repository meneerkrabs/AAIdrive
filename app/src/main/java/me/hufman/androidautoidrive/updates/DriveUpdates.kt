package me.hufman.androidautoidrive.updates

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import me.hufman.androidautoidrive.BuildConfig
import me.hufman.androidautoidrive.R
import java.io.File

internal data class UpdateState(val asset: UpdateAsset? = null, val message: Int = 0, val busy: Boolean = false,
                               val manual: Boolean = false)

internal class DriveUpdates(app: Application) : AndroidViewModel(app) {
	private val prefs = app.getSharedPreferences("drive_updates", 0)
	val state = MutableLiveData(UpdateState())
	var automatic: Boolean
		get() = prefs.getBoolean("automatic", true)
		set(value) { prefs.edit().putBoolean("automatic", value).apply() }

	fun offer(connected: Boolean, foreground: Boolean): UpdateAsset? {
		val current = state.value ?: return null
		return current.asset?.takeIf {
			shouldOfferUpdate(automatic, connected, foreground, current, prefs.getString("prompt_version", null),
				prefs.getLong("prompt_time", 0L), System.currentTimeMillis())
		}
	}

	fun remindTomorrow(asset: UpdateAsset) {
		prefs.edit().putString("prompt_version", asset.version).putLong("prompt_time", System.currentTimeMillis()).apply()
	}

	private fun select(json: String) = UpdateAsset.select(json, BuildConfig.VERSION_NAME, Build.SUPPORTED_ABIS.toList())

	// SharedPreferences is process-wide, but two foreground activities can have different models.
	private fun reserve(connected: Boolean, manual: Boolean) = synchronized(prefs) {
		val now = System.currentTimeMillis()
		if (!manual && !autoDue(automatic, connected, prefs.getLong("last", 0), now)) return@synchronized false
		kotlin.check(prefs.edit().putLong("last", now).commit())
		true
	}

	fun check(connected: Boolean, manual: Boolean = false) {
		val previous = state.value ?: return
		if (previous.busy) return
		state.value = UpdateState(message = if (manual) R.string.update_checking else 0, busy = true)
		viewModelScope.launch {
			state.value = try {
				withContext(Dispatchers.IO) {
					val cache = File(getApplication<Application>().cacheDir, "drive_release.json")
					if (!reserve(connected, manual)) {
						if (previous != UpdateState() || !cache.exists()) return@withContext previous
						return@withContext UpdateState(select(cache.readText()))
					}
					cache.delete()
					val json = withTimeout(30000) { UpdateClient.latest() }
					val asset = select(json)
					if (asset != null) {
						cache.writeText(json)
						UpdateState(asset, manual = manual)
					} else UpdateState(message = R.string.update_latest)
				}
			} catch (e: Exception) {
				ensureActive()
				UpdateState(message = R.string.update_error)
			}
		}
	}
}
