package me.hufman.androidautoidrive.phoneui

import me.hufman.androidautoidrive.phoneui.fragments.UsbPage
import me.hufman.androidautoidrive.phoneui.fragments.openUsbPage
import org.junit.Assert.*
import org.junit.Test

class UsbHelpTest {
    @Test fun prefersUsbAndStopsAfterSuccess() {
        val seen = mutableListOf<UsbPage>()
        assertTrue(openUsbPage { seen.add(it) })
        assertEquals(listOf(UsbPage.USB), seen)
    }

    @Test fun hiddenOrMissingUsbPageFallsBackToSettings() {
        val seen = mutableListOf<UsbPage>()
        assertTrue(openUsbPage {
            seen.add(it)
            if (it == UsbPage.USB) throw SecurityException()
            true
        })
        assertEquals(listOf(UsbPage.USB, UsbPage.SETTINGS), seen)
        assertFalse(openUsbPage { false })
    }
}
