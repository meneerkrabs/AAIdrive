package me.hufman.androidautoidrive.road

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import org.junit.Assert.*
import org.junit.Test

class RoadAudioTest {
    private val phone = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    private val bt = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
    private val usb = AudioDeviceInfo.TYPE_USB_DEVICE
    private val nav = AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
    private val media = AudioAttributes.USAGE_MEDIA

    @Test fun onlyUseTheSelectedMediaPathForAnUnambiguousMismatch() {
        val choices = listOf(emptyList(), listOf(bt), listOf(usb), listOf(phone), listOf(bt, phone),
            listOf(bt, bt), listOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO), listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET))
        for (voice in choices) for (music in choices) for (car in listOf(true, false)) {
            val fix = car && voice == listOf(phone) && (music == listOf(bt) || music == listOf(usb))
            assertEquals("$voice $music car=$car", if (fix) media else nav, RoadAudio.usage(car, 34) {
                if (it == media) music else voice
            })
        }
    }

    @Test fun engineDoesNotKeepThePreviousMediaOverride() {
        val calls = mutableListOf<Int>()
        assertTrue(RoadAudio.applyUsage(media) { calls.add(it); it == nav })
        assertEquals(listOf(media, nav), calls)
        calls.clear()
        assertTrue(RoadAudio.applyUsage(nav) { calls.add(it) })
        assertEquals(listOf(nav), calls)
        assertFalse(RoadAudio.applyUsage(media) { throw IllegalStateException() })
    }

    @Test fun recheckAfterDisconnectAndRestoreNavigationWhenUnknown() {
        var target = listOf(bt)
        val probe: (Int) -> List<Int> = { if (it == nav) listOf(phone) else target }
        assertEquals(media, RoadAudio.usage(true, 33, probe))
        target = emptyList()
        assertEquals(nav, RoadAudio.usage(true, 33, probe))
        assertEquals(nav, RoadAudio.usage(true, 34) { throw SecurityException() })
        assertEquals(nav, RoadAudio.usage(false, 34) { throw AssertionError("no car") })
        assertEquals(nav, RoadAudio.usage(true, 32) { throw AssertionError("legacy Android") })
    }
}
