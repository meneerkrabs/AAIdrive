package me.hufman.androidautoidrive.updates

import kotlinx.coroutines.*
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object UpdateClient {
	private const val API = "https://api.github.com/repos/meneerkrabs/AAIdrive/releases/latest"
	private const val MAX_JSON = 512 * 1024

	suspend fun latest(): String = get(API) { input ->
		val bytes = input.takeLimited(MAX_JSON)
		bytes.toString(Charsets.UTF_8)
	}

	private suspend fun InputStream.takeLimited(limit: Int): ByteArray {
		val buffer = ByteArray(limit + 1)
		var offset = 0
		while (offset <= limit) {
			currentCoroutineContext().ensureActive()
			val count = read(buffer, offset, buffer.size - offset)
			if (count < 0) return buffer.copyOf(offset)
			offset += count
		}
		throw IllegalArgumentException("Release too large")
	}

	suspend fun download(asset: UpdateAsset, file: File) = get(asset.url) { input ->
		val context = currentCoroutineContext()
		file.outputStream().use { output -> asset.copyVerified(input, output) { context.ensureActive() } }
	}

	internal suspend fun <T> get(start: String,
			open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
			read: suspend (InputStream) -> T): T = withContext(Dispatchers.IO) {
		var url = start
		repeat(4) {
			ensureActive()
			val connection = open(URL(url))
			// Arm before blocking. Parent cancellation resumes this child on another IO worker.
			val closer = launch(start = CoroutineStart.UNDISPATCHED) {
				try {
					awaitCancellation()
				} finally {
					connection.disconnect()
				}
			}
			try {
				ensureActive()
				connection.instanceFollowRedirects = false
				connection.connectTimeout = 10000
				connection.readTimeout = 15000
				connection.useCaches = false
				connection.setRequestProperty("User-Agent", "AAIdrive-plus")
				val status = connection.responseCode
				ensureActive()
				when (status) {
					200 -> return@withContext connection.inputStream.use { read(it) }
					301, 302, 303, 307, 308 -> {
						require(start != API)
						url = requireNotNull(connection.getHeaderField("Location"))
						require(allowedRedirect(url))
					}
					else -> error("GitHub request failed")
				}
			} finally {
				closer.cancelAndJoin()
			}
		}
		error("Too many redirects")
	}
}
