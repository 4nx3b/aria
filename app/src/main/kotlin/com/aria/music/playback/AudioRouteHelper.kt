package com.aria.music.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.core.content.getSystemService
import com.aria.music.models.AudioOutputRoute

/**
 * Inspects Android's active audio output devices for the Live Audio Chain Pill
 * (inspired by 4nx3b/ArchiveTune's LiveAudioChainPill and Mochy's AudioOutputs).
 */
fun detectAudioOutputRoute(context: Context): AudioOutputRoute {
    val audioManager = context.getSystemService<AudioManager>()
        ?: return AudioOutputRoute("Speaker", "Internal")
    val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val usb = devices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
    }
    if (usb != null) {
        return AudioOutputRoute(
            label = usb.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB DAC",
            detail = "USB Audio",
            isUsb = true,
        )
    }
    val bt = devices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
            it.type == AudioDeviceInfo.TYPE_BLE_BROADCAST
    }
    if (bt != null) {
        return AudioOutputRoute(
            label = bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth",
            detail = "Wireless",
            isBluetooth = true,
        )
    }
    val wired = devices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
    }
    if (wired != null) {
        return AudioOutputRoute(
            label = "Headphones",
            detail = "Wired",
            isWired = true,
        )
    }
    return AudioOutputRoute("Speaker", "Built-in")
}
