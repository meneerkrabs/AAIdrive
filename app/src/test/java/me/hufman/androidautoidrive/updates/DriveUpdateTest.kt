package me.hufman.androidautoidrive.updates

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class DriveUpdateTest {
	private val digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
	private fun asset(abi: String): String {
		val name = "AAIdrive-plus-$abi.apk"
		return """{"name":"$name","size":3,"digest":"sha256:$digest","browser_download_url":"https://github.com/meneerkrabs/AAIdrive/releases/download/1.10.0/$name"}"""
	}
	private val json = """{"draft":false,"prerelease":false,"tag_name":"1.10.0","assets":[${asset("universal")},${asset("x86")},${asset("x86_64")}] }"""
	private fun parse(body: String = json, installed: String = "1.5.1") =
		UpdateAsset.select(body, installed, listOf("x86_64", "x86"))

	@Test fun numericStableOnly() {
		assertEquals("1.10.0", parse()!!.version)
		assertNull(parse(installed = "1.10.0"))
		assertNull(parse(installed = "2.0.0"))
		for (tag in listOf("1.10.0-debug", "nightly", "1.11.0-rc", "1.2.x", "v2.0.0"))
			assertNull(parse(json.replace("1.10.0", tag)))
		for (key in listOf("draft", "prerelease")) assertNull(parse(json.replace("\"$key\":false", "\"$key\":true")))
	}

	@Test fun ignoreNightlyAndDebugTitlesEvenWithNumericTags() {
		for (title in listOf("Nightly", "AAIdrive+ DEBUG"))
			assertNull(parse(json.replaceFirst("{", "{\"name\":\"$title\",")))
		assertNull(parse(installed = "1.10.0-dirty"))
	}

	@Test fun fallbackOnlyToAnotherValidAsset() {
		val invalid = json.replace(asset("x86_64"), asset("x86_64").replace(digest, "bad"))
		assertEquals("AAIdrive-plus-x86.apk", parse(invalid)!!.name)
		assertThrows(IllegalArgumentException::class.java) { parse(json.replace(".apk\"}", ".apk?other\"}")) }
	}

	@Test fun abiOrderAndUniversal() {
		assertEquals("AAIdrive-plus-x86_64.apk", parse()!!.name)
		assertEquals("AAIdrive-plus-x86.apk", parse(json.replace("x86_64", "x86_64-debug"))!!.name)
		assertEquals("AAIdrive-plus-universal.apk", UpdateAsset.select(json, "1.5.1", listOf("arm64-v8a"))!!.name)
	}

	@Test fun rejectUntrustedMetadata() {
		for ((from, to) in listOf("https:" to "http:", "github.com" to "github.com.evil", "meneerkrabs" to "other",
			"download/1.10.0" to "download/2.0.0", "sha256:" to "", digest to "0", "\"size\":3" to "\"size\":0",
			"\"size\":3" to "\"size\":9999999999", "AAIdrive-plus-" to "AAIdrive-debug-")) {
			assertThrows(IllegalArgumentException::class.java) { parse(json.replace(from, to)) }
		}
	}

	@Test fun onlyGithubHttpsRedirects() {
		assertTrue(allowedRedirect("https://release-assets.githubusercontent.com/file?sig=foo"))
		assertTrue(allowedRedirect("https://github.com/file"))
		for (url in listOf("http://github.com/a", "https://github.com@evil.org/a", "https://evil@github.com/a",
			"https://github.com.evil/a", "https://github.com:8080/a", "//github.com/a", "https://api.github.com/a"))
			assertFalse(allowedRedirect(url))
	}

	@Test fun exactBytesAndDigest() {
		val update = parse()!!
		val output = ByteArrayOutputStream()
		update.copyVerified("abc".byteInputStream(), output) {}
		assertEquals("abc", output.toString())
		for (text in listOf("ab", "abcd", "xyz")) assertThrows(IllegalArgumentException::class.java) {
			update.copyVerified(text.byteInputStream(), ByteArrayOutputStream()) {}
		}
		assertThrows(InterruptedException::class.java) {
			update.copyVerified("abc".byteInputStream(), output) { throw InterruptedException() }
		}
	}

	@Test fun packageChecks() {
		val current = ApkIdentity("pkg", "1.5.1", 10, setOf("a"))
		val next = current.copy(version = "1.10.0", code = 11)
		assertTrue(current.accepts(next, "1.10.0"))
		for (bad in listOf(next.copy(id = "other"), next.copy(version = "1.11.0"), next.copy(code = 10), next.copy(code = 9),
			next.copy(signers = emptySet()), next.copy(signers = setOf("a", "b")), next.copy(signers = setOf("b"))))
			assertFalse(current.accepts(bad, "1.10.0"))
	}

	@Test fun dailyOptOutAndVehicle() {
		assertTrue(autoDue(true, false, 0, 100))
		assertFalse(autoDue(false, false, 0, 100))
		assertFalse(autoDue(true, true, 0, 100))
		assertFalse(autoDue(true, false, 1, 86400000))
		assertTrue(autoDue(true, false, 1, 86400001))
	}
}
