/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.eq

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import com.metrolist.music.eq.data.EQProfileRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Automatically switches Parametric/AutoEQ profiles when a matching Bluetooth
 * or USB audio device connects, and enables Bit-Perfect USB DAC mixer mode
 * on Android 14+ (API 34+) when supported by the hardware.
 */
@Singleton
class AudioDeviceAutoEqManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eqProfileRepository: EQProfileRepository,
    private val equalizerService: EqualizerService,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var registered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            for (device in addedDevices) {
                if (!device.isSink) continue
                when (device.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                    AudioDeviceInfo.TYPE_BLE_SPEAKER,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_USB_HEADSET -> {
                        val name = device.productName?.toString()?.trim().orEmpty()
                        if (name.isNotEmpty()) {
                            matchAndApplyProfile(name)
                        }
                        if (device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                            device.type == AudioDeviceInfo.TYPE_USB_HEADSET
                        ) {
                            tryEnableBitPerfectUsb(device)
                        }
                    }
                }
            }
        }
    }

    fun start() {
        if (registered) return
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        registered = true
    }

    fun stop() {
        if (!registered) return
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        registered = false
    }

    private fun matchAndApplyProfile(deviceName: String) {
        val profiles = eqProfileRepository.profiles.value
        val match = profiles.firstOrNull { profile ->
            profile.deviceModel.isNotBlank() &&
                (deviceName.contains(profile.deviceModel, ignoreCase = true) ||
                    profile.deviceModel.contains(deviceName, ignoreCase = true))
        }
        if (match != null) {
            Timber.tag("AutoEQ").i("Auto-switching EQ profile '${match.name}' for device '$deviceName'")
            equalizerService.applyProfile(match)
        }
    }

    private fun tryEnableBitPerfectUsb(device: AudioDeviceInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        try {
            val mediaAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val supported = audioManager.getSupportedMixerAttributes(device)
            val bitPerfect = supported.firstOrNull {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
            }
            if (bitPerfect != null) {
                audioManager.setPreferredMixerAttributes(mediaAttrs, device, bitPerfect)
                Timber.tag("AutoEQ").i("Enabled Bit-Perfect USB DAC output for '${device.productName}'")
            }
        } catch (e: Exception) {
            Timber.tag("AutoEQ").d(e, "Bit-Perfect USB DAC setup skipped")
        }
    }
}
