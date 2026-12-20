package me.hufman.androidautoidrive.updates

import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal fun autoDue(enabled: Boolean, connected: Boolean, last: Long, now: Long) =
	enabled && !connected && (last == 0L || now - last >= TimeUnit.DAYS.toMillis(1))

internal fun allowedRedirect(location: String): Boolean = runCatching {
	val uri = URI(location)
	uri.scheme == "https" && uri.rawAuthority in setOf("github.com", "release-assets.githubusercontent.com") &&
		uri.rawFragment == null
}.getOrDefault(false)

internal data class ApkIdentity(val id: String, val version: String?, val code: Long, val signers: Set<String>) {
	fun accepts(next: ApkIdentity, expected: String) = next.id == id && next.version == expected &&
		next.code > code && signers.isNotEmpty() && signers == next.signers
}

internal class UpdateAsset private constructor(val version: String, val name: String, val size: Long, private val digest: String) {
	val url = "$DOWNLOAD/$version/$name"

	companion object {
		private const val DOWNLOAD = "https://github.com/meneerkrabs/AAIdrive/releases/download"
		private val stable = Regex("[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9}")
		private val sha256 = Regex("sha256:[0-9a-f]{64}")

		fun select(json: String, installed: String, abis: List<String>): UpdateAsset? {
			val release = JsonParser.parseString(json).asJsonObject
			if (release["draft"] != JsonPrimitive(false) || release["prerelease"] != JsonPrimitive(false)) return null
			val tag = release["tag_name"].asString
			if (!stable.matches(tag) || release.get("name")?.takeUnless { it.isJsonNull }?.asString
					?.contains(Regex("nightly|debug", RegexOption.IGNORE_CASE)) == true) return null
			val base = installed.substringBefore('-')
			require(stable.matches(base))
			val parts = tag.split('.').map(String::toInt)
			val current = base.split('.').map(String::toInt)
			val difference = parts.indices.firstOrNull { parts[it] != current[it] } ?: return null
			if (parts[difference] < current[difference]) return null

			val assets = release["assets"].asJsonArray.map { it.asJsonObject }
			for (abi in abis + "universal") {
				val name = "AAIdrive-plus-$abi.apk"
				val file = assets.firstOrNull { it["name"] == JsonPrimitive(name) } ?: continue
				val size = file.get("size")?.toString()?.toLongOrNull() ?: continue
				val digest = file.get("digest")?.takeUnless { it.isJsonNull }?.asString ?: continue
				if (size !in 1..256L * 1024 * 1024 || !sha256.matches(digest)) continue
				val asset = UpdateAsset(tag, name, size, digest)
				if (file["browser_download_url"] == JsonPrimitive(asset.url)) return asset
			}
			throw IllegalArgumentException("No verified APK for this device")
		}
	}

	fun copyVerified(input: InputStream, output: OutputStream, checkpoint: () -> Unit) {
		val hash = MessageDigest.getInstance("SHA-256")
		val buffer = ByteArray(65536)
		var written = 0L
		while (true) {
			checkpoint()
			val count = input.read(buffer)
			if (count < 0) break
			written += count
			require(written <= size)
			hash.update(buffer, 0, count)
			output.write(buffer, 0, count)
		}
		require(written == size && digest == hash.digest().joinToString("", "sha256:") { "%02x".format(it) })
	}
}
