package com.seamusic.playback

/**
 * Turns the raw output-device name into something recognisable.
 *
 * The platform already reports the model for most USB converters, so [describe]
 * trusts that first and only falls back to the USB vendor table when the name is
 * generic ("USB Audio Device", blank, ...). The table lists public USB-IF vendor
 * ids of well-known converter makers, audio brands and audio-chip vendors, taken
 * from the linux-usb.org usb.ids registry. It is used only to *label* the device —
 * nothing here opens or claims it — and is deliberately limited to ids that are
 * actually registered rather than an invented multi-thousand catalogue.
 */
internal object DacCatalog {

    /** Public USB-IF vendor ids: converter/chip makers, audio brands, headset brands. */
    private val VENDORS = mapOf(
        // Converter and audio-chip vendors (the silicon inside cheap and premium dongles)
        0x08BB to "Texas Instruments (Burr-Brown)",
        0x0D8C to "C-Media",
        0x0BDA to "Realtek",
        0x262A to "Savitech",
        0x20B1 to "XMOS",
        0x0C76 to "JMTek",
        // Dedicated DAC / DAP brands
        0x2972 to "FiiO",
        0x21B4 to "AudioQuest",
        // Pro-audio and instrument brands
        0x041E to "Creative",
        0x046D to "Logitech",
        0x0499 to "Yamaha",
        0x0582 to "Roland",
        0x0763 to "M-Audio",
        0x17CC to "Native Instruments",
        // Consumer and headset brands
        0x045E to "Microsoft",
        0x054C to "Sony",
        0x04E8 to "Samsung",
        0x05AC to "Apple",
        0x0B05 to "ASUS",
        0x0B0E to "GN Audio (Jabra)",
        0x1532 to "Razer",
        0x1B1C to "Corsair",
    )

    /** Tokens that mean the platform gave us nothing model-specific. */
    private val GENERIC = listOf("usb audio", "android usb", "usb device", "audio device", "unknown")

    fun describe(raw: String?, vendorId: Int?, productId: Int?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null && GENERIC.none { trimmed.contains(it, ignoreCase = true) }) {
            return trimmed
        }
        val vendor = vendorId?.let { VENDORS[it] }
        if (vendor != null) {
            return if (productId != null) {
                String.format("%s (0x%04X:0x%04X)", vendor, vendorId, productId)
            } else {
                vendor
            }
        }
        return trimmed
    }
}
