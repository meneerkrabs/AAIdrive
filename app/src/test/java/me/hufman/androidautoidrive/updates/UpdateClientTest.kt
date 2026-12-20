package me.hufman.androidautoidrive.updates

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

class UpdateClientTest {
	private val url = "https://github.com/file"

	@Test fun cancelDuringHeaders() = checkCancellation(false)
	@Test fun cancelDuringBody() = checkCancellation(true)

	private fun checkCancellation(body: Boolean) = runBlocking {
		val connection = mock<HttpsURLConnection>()
		val blocked = CompletableDeferred<Unit>()
		val released = CountDownLatch(1)
		fun stall(): Int {
			blocked.complete(Unit)
			released.await(5, TimeUnit.SECONDS)
			throw IOException("disconnected")
		}
		whenever(connection.responseCode) doAnswer { if (body) 200 else stall() }
		whenever(connection.inputStream) doReturn object : InputStream() {
			override fun read() = stall()
		}
		doAnswer { released.countDown() }.whenever(connection).disconnect()
		val request = async(Dispatchers.IO) { UpdateClient.get(url, { connection }) { it.read() } }
		try {
			withTimeout(2000) { blocked.await() }
			request.cancel()
			assertTrue("disconnect must unblock I/O", released.await(2, TimeUnit.SECONDS))
			withTimeout(2000) { request.join() }
			assertThrows(CancellationException::class.java) { runBlocking { request.await() } }
			verify(connection).disconnect()
		} finally {
			released.countDown()
		}
	}

	@Test fun successClosesEachRedirectHop() = runBlocking {
		val first = mock<HttpsURLConnection>()
		val next = mock<HttpsURLConnection>()
		val target = "https://release-assets.githubusercontent.com/file"
		whenever(first.responseCode) doReturn 302
		whenever(first.getHeaderField("Location")) doReturn target
		whenever(next.responseCode) doReturn 200
		whenever(next.inputStream) doReturn "abc".byteInputStream()
		val result = UpdateClient.get(url, { if (it.toString() == url) first else next }) { it.readBytes() }
		assertArrayEquals("abc".toByteArray(), result)
		verify(first).disconnect()
		verify(next).disconnect()
	}
}
