package com.seamusic.playback

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.seamusic.domain.model.DacKind
import com.seamusic.domain.model.DacOutput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Watches the audio output paths and reports which converter is in use.
 *
 * Presence comes from the platform's device list through a callback rather than
 * a broadcast, so it survives the Android 13 receiver-export restrictions, and
 * the USB ids come from [UsbManager] so the catalogue can name the box. All of
 * it is permission-free on purpose: the detector only ever *identifies* the
 * path, it never opens or claims the device.
 */
class DacDetector(context: Context) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(AudioManager::class.java)
    private val usbManager: UsbManager? =
        context.applicationContext.getSystemService(UsbManager::class.java)

    private val _output = MutableStateFlow(snapshot())
    val output: StateFlow<DacOutput> = _output.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

    init {
        audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
    }

    private fun refresh() {
        _output.value = snapshot()
    }

    private fun snapshot(): DacOutput {
        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.filter { it.isSink }
            .orEmpty()

        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val usbDevice = findUsbAudioDevice()
        if (usb != null || usbDevice != null) {
            val kind = if (usb?.type == AudioDeviceInfo.TYPE_USB_HEADSET) {
                DacKind.UsbHeadset
            } else {
                DacKind.UsbDac
            }
            val raw = usb?.productName?.toString() ?: usbDevice?.productName
            return DacOutput(
                kind = kind,
                name = DacCatalog.describe(raw, usbDevice?.vendorId, usbDevice?.productId),
                vendorId = usbDevice?.vendorId,
                productId = usbDevice?.productId,
            )
        }

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        }?.let { return DacOutput(DacKind.WiredAnalog, it.productName?.toString()) }

        outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }?.let { return DacOutput(DacKind.Bluetooth, it.productName?.toString()) }

        outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            ?.let { return DacOutput(DacKind.Speaker, it.productName?.toString()) }

        return DacOutput.None
    }

    /** The first attached USB device that exposes a USB-audio interface. */
    private fun findUsbAudioDevice(): UsbDevice? =
        usbManager?.deviceList?.values?.firstOrNull { device ->
            (0 until device.interfaceCount).any { index ->
                device.getInterface(index)?.interfaceClass == UsbConstants.USB_CLASS_AUDIO
            }
        }
}
