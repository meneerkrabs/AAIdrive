package me.hufman.androidautoidrive.phoneui.fragments

import android.app.Dialog
import android.content.ComponentName
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import me.hufman.androidautoidrive.CarInformation
import me.hufman.androidautoidrive.R
import me.hufman.androidautoidrive.notifications.NotificationListenerServiceImpl
import me.hufman.androidautoidrive.road.RoadAudio
import me.hufman.androidautoidrive.road.RoadMusic
import me.hufman.androidautoidrive.road.RoadService

/** One local snapshot on demand. No listener, permission prompt, transport control or device identifiers. */
class DriveAudioDialog : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog = AlertDialog.Builder(requireContext())
        .setTitle(R.string.drive_audio_title)
        .setMessage(snapshot())
        .setPositiveButton(android.R.string.ok, null)
        .setNeutralButton(R.string.drive_audio_refresh, null)
        .setNegativeButton(R.string.drive_audio_bt) { _, _ ->
            try {
                startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            } catch (_: RuntimeException) {
                Toast.makeText(requireContext(), R.string.drive_audio_unavailable, Toast.LENGTH_LONG).show()
            }
        }.create()

    override fun onStart() {
        super.onStart()
        val current = requireDialog() as AlertDialog
        current.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { current.setMessage(snapshot()) }
    }

    private fun snapshot(): String {
        val context = requireContext()
        val audio = context.getSystemService(AudioManager::class.java) ?: return getString(R.string.drive_audio_unknown)
        val nav = RoadAudio.outputs(audio, RoadAudio.NAV)
        val media = RoadAudio.outputs(audio, RoadAudio.MEDIA)
        val usage = RoadAudio.usage(CarInformation.isConnected, Build.VERSION.SDK_INT) {
            if (it == RoadAudio.NAV) nav else media
        }
        val notes = mutableListOf(getString(R.string.drive_audio_head),
            getString(R.string.drive_audio_details, describe(nav), describe(media), getString(spotify())))
        try {
            when {
                !RoadService.voiceEnabled(context) -> notes.add(getString(R.string.drive_audio_off))
                audio.mode != AudioManager.MODE_NORMAL -> notes.add(getString(R.string.drive_audio_call))
                usage == RoadAudio.MEDIA -> notes.add(getString(R.string.drive_audio_adjusted))
            }
            if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) notes.add(getString(R.string.drive_audio_muted))
        } catch (_: RuntimeException) { /* No mode/volume hint if audio service is unavailable. */ }
        notes.add(getString(R.string.drive_audio_hint))
        notes.add(getString(R.string.drive_audio_nav))
        return notes.joinToString("\n\n")
    }

    private fun describe(types: List<Int>): String = getString(when (types.singleOrNull()) {
        null -> if (types.isEmpty()) R.string.drive_audio_unknown else R.string.drive_audio_multi
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> R.string.drive_audio_phone
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> R.string.drive_audio_bt
        AudioDeviceInfo.TYPE_USB_ACCESSORY, AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET -> R.string.drive_audio_usb
        else -> R.string.drive_audio_other
    })

    private fun spotify(): Int {
        val context = requireContext()
        return try {
            val manager = context.getSystemService(MediaSessionManager::class.java) ?: return R.string.drive_audio_noaccess
            val access = ComponentName(context, NotificationListenerServiceImpl::class.java)
            val session = RoadMusic.spotify(manager.getActiveSessions(access)) { it.packageName }
                ?: return R.string.drive_audio_nosession
            if (session.playbackInfo?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE) {
                return R.string.drive_audio_remote
            }
            when (session.playbackState?.state) {
                PlaybackState.STATE_PLAYING -> R.string.drive_audio_playing
                PlaybackState.STATE_PAUSED -> R.string.drive_audio_paused
                PlaybackState.STATE_STOPPED -> R.string.drive_audio_stopped
                PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING -> R.string.drive_audio_buffer
                else -> R.string.drive_audio_unknown
            }
        } catch (_: RuntimeException) {
            R.string.drive_audio_noaccess
        }
    }
}
