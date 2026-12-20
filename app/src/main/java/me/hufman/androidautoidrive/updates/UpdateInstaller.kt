@file:Suppress("DEPRECATION")

package me.hufman.androidautoidrive.updates

import android.app.PendingIntent
import android.content.*
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.io.File
import java.util.UUID

internal fun Context.installPermissionIntent(): Intent? = when {
	Build.VERSION.SDK_INT >= 26 -> if (packageManager.canRequestPackageInstalls()) null else
		Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
	Settings.Secure.getInt(contentResolver, Settings.Secure.INSTALL_NON_MARKET_APPS, 0) == 0 ->
		Intent(Settings.ACTION_SECURITY_SETTINGS)
	else -> null
}

private fun PackageInfo.identity(): ApkIdentity {
	val certificates = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures
	val code = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
	return ApkIdentity(packageName, versionName, code, certificates.orEmpty().map { it.toCharsString() }.toSet())
}

private suspend fun Context.stage(asset: UpdateAsset, session: PackageInstaller.Session) {
	val apk = File.createTempFile("update-", ".apk", cacheDir)
	try {
		UpdateClient.download(asset, apk)
		currentCoroutineContext().ensureActive()
		val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
		val current = packageManager.getPackageInfo(packageName, flags)
		val candidate = requireNotNull(packageManager.getPackageArchiveInfo(apk.path, flags))
		require(requireNotNull(candidate.applicationInfo).flags and ApplicationInfo.FLAG_DEBUGGABLE == 0)
		require(current.identity().accepts(candidate.identity(), asset.version))
		session.openWrite("base.apk", 0, asset.size).use { output ->
			val context = currentCoroutineContext()
			apk.inputStream().use { asset.copyVerified(it, output) { context.ensureActive() } }
			session.fsync(output)
		}
	} finally {
		apk.delete()
	}
}

// Called from the visible Settings view. Never launch confirmation from a background receiver.
internal suspend fun Context.installUpdate(asset: UpdateAsset, canPrompt: () -> Boolean, confirm: (Intent) -> Unit): Boolean {
	val installer = packageManager.packageInstaller
	val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
		setAppPackageName(packageName)
		if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
	}
	var sessionId: Int? = null
	var success = false
	try {
		val id = withContext(Dispatchers.IO) {
			val created = installer.createSession(params)
			sessionId = created
			installer.openSession(created).use { stage(asset, it) }
			created
		}
		if (!canPrompt()) return false
		val action = "$packageName.UPDATE.${UUID.randomUUID()}"
		val events = Channel<Intent>(Channel.UNLIMITED)
		val receiver = object : BroadcastReceiver() {
			override fun onReceive(context: Context, intent: Intent) { events.trySend(intent) }
		}
		val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
		val callback = PendingIntent.getBroadcast(this, id, Intent(action).setPackage(packageName), flags)
		ContextCompat.registerReceiver(this, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
		try {
			withContext(Dispatchers.IO) { installer.openSession(id).use { it.commit(callback.intentSender) } }
			while (true) {
				val event = events.receive()
				when (event.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
					PackageInstaller.STATUS_PENDING_USER_ACTION -> {
						if (!canPrompt()) return false
						confirm(requireNotNull(event.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)))
					}
					PackageInstaller.STATUS_SUCCESS -> { success = true; return true }
					PackageInstaller.STATUS_FAILURE_ABORTED -> return false
					else -> error("Installation failed")
				}
			}
		} finally {
			unregisterReceiver(receiver)
			callback.cancel()
		}
	} finally {
		if (!success) withContext(NonCancellable + Dispatchers.IO) {
			sessionId?.let { runCatching { installer.abandonSession(it) } }
		}
	}
}
