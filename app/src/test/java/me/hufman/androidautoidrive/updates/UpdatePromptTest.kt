package me.hufman.androidautoidrive.updates

import org.junit.Assert.*
import org.junit.Test

class UpdatePromptTest {
	private fun ready(): UpdateState {
		val name = "AAIdrive-plus-x86.apk"
		val json = """{"draft":false,"prerelease":false,"tag_name":"1.10.0","assets":[{
			"name":"$name","size":3,"digest":"sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
			"browser_download_url":"https://github.com/meneerkrabs/AAIdrive/releases/download/1.10.0/$name"}]}"""
		return UpdateState(UpdateAsset.select(json, "1.5.1", listOf("x86"))!!)
	}

	@Test fun newVersionBypassesOnlyCooldown() {
		val state = ready()
		assertTrue(shouldOfferUpdate(true, false, true, state, null, 0, 100))
		assertTrue(shouldOfferUpdate(true, false, true, state, "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(false, false, true, state, "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(true, true, true, state, "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(true, false, false, state, "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(true, false, true, UpdateState(), "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(true, false, true, state.copy(manual = true), "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(true, false, true, state.copy(message = 1), "1.9.0", 99, 100))
		assertFalse(shouldOfferUpdate(true, false, true, state.copy(busy = true), "1.9.0", 99, 100))
	}

	@Test fun sameVersionWaitsExactlyOneDay() {
		val state = ready()
		assertFalse(shouldOfferUpdate(true, false, true, state, "1.10.0", 1, 86400000))
		assertTrue(shouldOfferUpdate(true, false, true, state, "1.10.0", 1, 86400001))
	}
}