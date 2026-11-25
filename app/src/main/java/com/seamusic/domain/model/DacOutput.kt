package com.seamusic.domain.model

/**
 * Which physical output the DAC simulator is currently voicing.
 *
 * It exists so the app can tell a real external converter from the phone's own
 * jack: the "expensive DAC" presets are gated on [DacKind.UsbDac] (or a USB
 * headset, which carries its own converter) so they never fire on a plain
 * analogue headset or the built-in speaker.
 */
enum class DacKind {
    None,
    UsbDac,
    UsbHeadset,
    WiredAnalog,
    Bluetooth,
    Speaker,
    Other,
}

/**
 * A snapshot of the active output device. [name] is the model as reported by the
 * platform (e.g. "FiiO KA11"), optionally enriched by the device catalogue;
 * [vendorId]/[productId] are the USB ids when the path is USB.
 */
data class DacOutput(
    val kind: DacKind,
    val name: String? = null,
    val vendorId: Int? = null,
    val productId: Int? = null,
) {
    /** True when the signal is leaving through an external digital converter. */
    val isExternalDac: Boolean
        get() = kind == DacKind.UsbDac || kind == DacKind.UsbHeadset

    companion object {
        val None = DacOutput(DacKind.None)
    }
}
