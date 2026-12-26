/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.eq

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import com.auramusic.music.eq.data.CarAudioEQDatabase
import com.auramusic.music.eq.data.CarAudioProfileEntry
import com.auramusic.music.eq.data.EQProfileRepository
import com.auramusic.music.eq.data.SavedEQProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ConnectedAudioOutput(
    val deviceName: String = "Phone Speaker",
    val deviceTypeLabel: String = "Built-in Speaker",
    val isExternal: Boolean = false,
    val isCarDevice: Boolean = false,
    val isBitPerfectUsb: Boolean = false,
    val activeProfileName: String? = null,
)

data class AutoEqSuggestion(
    val deviceName: String,
    val carEntry: CarAudioProfileEntry,
)

/**
 * Automatically switches Parametric/AutoEQ profiles when a matching Bluetooth
 * or USB audio device connects, reverts cleanly to speaker/flat EQ on disconnect,
 * remembers per-device volume levels, suggests bundled Car Audio EQ profiles for
 * unrecognized car stereos, and enables Bit-Perfect USB DAC mixer mode on Android 14+.
 */
@Singleton
class AudioDeviceAutoEqManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eqProfileRepository: EQProfileRepository,
    private val equalizerService: EqualizerService,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val volumePrefs = context.getSharedPreferences("aura_device_volumes", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var registered = false
    private var lastExternalDeviceName: String? = null
    private var preExternalProfileId: String? = null
    private var perDeviceVolumeMemoryEnabled: Boolean = true

    private val _activeOutput = MutableStateFlow(ConnectedAudioOutput())
    val activeOutput: StateFlow<ConnectedAudioOutput> = _activeOutput.asStateFlow()

    private val _suggestedAutoEq = MutableStateFlow<AutoEqSuggestion?>(null)
    val suggestedAutoEq: StateFlow<AutoEqSuggestion?> = _suggestedAutoEq.asStateFlow()

    private val externalSinkTypes = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
    )

    private val carKeywords = listOf(
        "car", "auto", "subaru", "toyota", "honda", "ford", "chevy", "chevrolet",
        "bmw", "audi", "mercedes", "mazda", "hyundai", "kia", "nissan", "volkswagen",
        "vw", "tesla", "lexus", "acura", "volvo", "jeep", "ram", "dodge", "gmc",
        "pioneer", "kenwood", "alpine", "sony xav", "jvc", "boss", "atoto", "sync",
        "uconnect", "carplay", "handsfree", "multimedia", "head unit", "starlink",
    )

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            for (device in addedDevices) {
                if (!device.isSink || device.type !in externalSinkTypes) continue
                val name = device.productName?.toString()?.trim().orEmpty()
                val displayName = name.ifEmpty { deviceTypeLabel(device.type) }

                if (lastExternalDeviceName == null) {
                    preExternalProfileId = eqProfileRepository.activeProfile.value?.id
                }
                lastExternalDeviceName = displayName

                val isUsb = device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    device.type == AudioDeviceInfo.TYPE_USB_HEADSET
                val bitPerfect = if (isUsb) tryEnableBitPerfectUsb(device) else false
                val isCar = isLikelyCarDevice(displayName)

                val matchedProfile = if (name.isNotEmpty()) matchAndApplyProfile(name) else null
                if (matchedProfile == null && name.isNotEmpty()) {
                    checkForAutoEqSuggestion(name)
                } else {
                    _suggestedAutoEq.value = null
                }

                if (perDeviceVolumeMemoryEnabled && name.isNotEmpty()) {
                    restoreDeviceVolume(name)
                }

                _activeOutput.value = ConnectedAudioOutput(
                    deviceName = displayName,
                    deviceTypeLabel = deviceTypeLabel(device.type),
                    isExternal = true,
                    isCarDevice = isCar,
                    isBitPerfectUsb = bitPerfect,
                    activeProfileName = matchedProfile?.name,
                )
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val removedExternal = removedDevices.filter { it.isSink && it.type in externalSinkTypes }
            if (removedExternal.isEmpty()) return

            // Persist volume for the disconnected external device before switching
            if (perDeviceVolumeMemoryEnabled) {
                removedExternal.firstOrNull()?.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
                    saveDeviceVolume(name)
                }
            }

            // Check if any other external audio sink is still connected
            val remainingExternal = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.isSink && it.type in externalSinkTypes }

            if (remainingExternal != null) {
                val name = remainingExternal.productName?.toString()?.trim().orEmpty()
                val displayName = name.ifEmpty { deviceTypeLabel(remainingExternal.type) }
                val matched = if (name.isNotEmpty()) matchAndApplyProfile(name) else null
                _activeOutput.value = ConnectedAudioOutput(
                    deviceName = displayName,
                    deviceTypeLabel = deviceTypeLabel(remainingExternal.type),
                    isExternal = true,
                    isCarDevice = isLikelyCarDevice(displayName),
                    isBitPerfectUsb = false,
                    activeProfileName = matched?.name,
                )
            } else {
                // Reverted to phone speaker — restore speaker/previous profile or disable EQ cleanly
                lastExternalDeviceName = null
                _suggestedAutoEq.value = null
                val revertedProfile = revertToSpeakerProfile()
                _activeOutput.value = ConnectedAudioOutput(
                    deviceName = "Phone Speaker",
                    deviceTypeLabel = "Built-in Speaker",
                    isExternal = false,
                    isCarDevice = false,
                    isBitPerfectUsb = false,
                    activeProfileName = revertedProfile?.name,
                )
            }
        }
    }

    fun start() {
        if (registered) return
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        registered = true
        refreshCurrentOutputState()
    }

    fun stop() {
        if (!registered) return
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        registered = false
    }

    fun setPerDeviceVolumeMemoryEnabled(enabled: Boolean) {
        perDeviceVolumeMemoryEnabled = enabled
    }

    fun dismissSuggestion() {
        _suggestedAutoEq.value = null
    }

    fun acceptSuggestion() {
        val suggestion = _suggestedAutoEq.value ?: return
        val entry = suggestion.carEntry
        val savedProfile = SavedEQProfile(
            id = UUID.randomUUID().toString(),
            name = "${entry.modelName} (${entry.variantName})",
            deviceModel = suggestion.deviceName,
            bands = entry.parametricEQ.bands,
            preamp = entry.parametricEQ.preamp,
            isCustom = false,
        )
        scope.launch {
            eqProfileRepository.saveProfile(savedProfile)
            eqProfileRepository.setActiveProfile(savedProfile.id)
        }
        equalizerService.applyProfile(savedProfile)
        _activeOutput.value = _activeOutput.value.copy(activeProfileName = savedProfile.name)
        _suggestedAutoEq.value = null
        Timber.tag("AutoEQ").i("Saved & applied suggested AutoEQ '${savedProfile.name}' for '${suggestion.deviceName}'")
    }

    private fun refreshCurrentOutputState() {
        val external = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.isSink && it.type in externalSinkTypes }
        if (external != null) {
            val name = external.productName?.toString()?.trim().orEmpty()
            val displayName = name.ifEmpty { deviceTypeLabel(external.type) }
            _activeOutput.value = ConnectedAudioOutput(
                deviceName = displayName,
                deviceTypeLabel = deviceTypeLabel(external.type),
                isExternal = true,
                isCarDevice = isLikelyCarDevice(displayName),
                isBitPerfectUsb = false,
                activeProfileName = eqProfileRepository.activeProfile.value?.name,
            )
        }
    }

    private fun matchAndApplyProfile(deviceName: String): SavedEQProfile? {
        val profiles = eqProfileRepository.profiles.value
        val match = profiles.firstOrNull { profile ->
            profile.deviceModel.isNotBlank() &&
                (deviceName.contains(profile.deviceModel, ignoreCase = true) ||
                    profile.deviceModel.contains(deviceName, ignoreCase = true))
        }
        if (match != null) {
            Timber.tag("AutoEQ").i("Auto-switching EQ profile '${match.name}' for device '$deviceName'")
            equalizerService.applyProfile(match)
            scope.launch { eqProfileRepository.setActiveProfile(match.id) }
        }
        return match
    }

    private fun checkForAutoEqSuggestion(deviceName: String) {
        val tokens = deviceName.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }

        for (token in tokens) {
            val matches = CarAudioEQDatabase.searchModels(
                query = token,
                includeFactoryVehicles = true,
                includeAftermarketUnits = true,
            )
            val firstEntry = matches.values.flatten().firstOrNull()
            if (firstEntry != null) {
                _suggestedAutoEq.value = AutoEqSuggestion(
                    deviceName = deviceName,
                    carEntry = firstEntry,
                )
                Timber.tag("AutoEQ").i("Suggested Car AutoEQ '${firstEntry.modelName}' for '$deviceName'")
                return
            }
        }
        _suggestedAutoEq.value = null
    }

    private fun revertToSpeakerProfile(): SavedEQProfile? {
        val profiles = eqProfileRepository.profiles.value
        val speakerProfile = profiles.firstOrNull {
            it.deviceModel.equals("Speaker", ignoreCase = true) ||
                it.name.contains("Speaker", ignoreCase = true)
        } ?: preExternalProfileId?.let { id -> profiles.find { it.id == id && it.deviceModel.isBlank() } }

        return if (speakerProfile != null) {
            Timber.tag("AutoEQ").i("External audio disconnected; reverting to '${speakerProfile.name}'")
            equalizerService.applyProfile(speakerProfile)
            scope.launch { eqProfileRepository.setActiveProfile(speakerProfile.id) }
            speakerProfile
        } else {
            Timber.tag("AutoEQ").i("External audio disconnected; reverting EQ to Flat/Bypass")
            equalizerService.disable()
            scope.launch { eqProfileRepository.setActiveProfile(null) }
            null
        }
    }

    private fun saveDeviceVolume(deviceName: String) {
        try {
            val vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            volumePrefs.edit().putInt("vol_${deviceName.lowercase()}", vol).apply()
        } catch (_: Exception) {
        }
    }

    private fun restoreDeviceVolume(deviceName: String) {
        try {
            val key = "vol_${deviceName.lowercase()}"
            if (!volumePrefs.contains(key)) return
            val saved = volumePrefs.getInt(key, -1)
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (saved in 0..max) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, saved, 0)
                Timber.tag("AutoEQ").d("Restored volume $saved/$max for '$deviceName'")
            }
        } catch (_: Exception) {
        }
    }

    private fun isLikelyCarDevice(deviceName: String): Boolean {
        val lower = deviceName.lowercase()
        return carKeywords.any { lower.contains(it) }
    }

    private fun deviceTypeLabel(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth Audio"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headphones"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB DAC / Audio"
        else -> "Audio Output"
    }

    private fun tryEnableBitPerfectUsb(device: AudioDeviceInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return try {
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
                true
            } else {
                false
            }
        } catch (e: Exception) {
            Timber.tag("AutoEQ").d(e, "Bit-Perfect USB DAC setup skipped")
            false
        }
    }
}
