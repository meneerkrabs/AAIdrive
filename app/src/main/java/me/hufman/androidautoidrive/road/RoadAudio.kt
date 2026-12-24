package me.hufman.androidautoidrive.road

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/** Predicted outputs for this app, not a claim about what Spotify or Maps is actually playing. */
internal object RoadAudio {
    const val NAV = AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
    const val MEDIA = AudioAttributes.USAGE_MEDIA

    fun attributes(usage: Int): AudioAttributes = AudioAttributes.Builder()
        .setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    fun outputs(audio: AudioManager, usage: Int): List<Int> {
        if (Build.VERSION.SDK_INT < 33) return emptyList()
        return try {
            audio.getAudioDevicesForAttributes(attributes(usage)).map { it.type }
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    // Never select a device. Use the existing media path only for an unambiguous split.
    fun usage(car: Boolean, sdk: Int, outputs: (Int) -> List<Int>): Int {
        if (!car || sdk < 33) return NAV
        return try {
            if (outputs(NAV).singleOrNull() != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return NAV
            when (outputs(MEDIA).singleOrNull()) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY -> MEDIA
                else -> NAV
            }
        } catch (_: RuntimeException) {
            NAV
        }
    }

    // Speech engines retain the attributes. Reapply even when returning to normal navigation.
    fun applyUsage(usage: Int, set: (Int) -> Boolean): Boolean {
        fun attempt(value: Int) = try { set(value) } catch (_: RuntimeException) { false }
        return attempt(usage) || (usage != NAV && attempt(NAV))
    }
}
