package com.seamusic.domain.model

/** Live presence of an external USB DAC, with the product name when known. */
data class DacState(
    val connected: Boolean = false,
    val productName: String? = null,
)

/**
 * Pure rules for the DAC simulator. Keeping these out of the service and the
 * UI makes the "switch × DAC" matrix testable without Android.
 */
object DacSimulator {

    /** The effect only runs when the user asked for it *and* a DAC is attached. */
    fun isEffectActive(switchEnabled: Boolean, dacConnected: Boolean): Boolean =
        switchEnabled && dacConnected

    /**
     * True when the DAC was removed while the simulator was running. The caller
     * must then switch the simulator off; replugging must not auto-enable it.
     */
    fun shouldDisableOnUnplug(
        switchEnabled: Boolean,
        wasConnected: Boolean,
        nowConnected: Boolean,
    ): Boolean = switchEnabled && wasConnected && !nowConnected

    /**
     * The stored switch must never stay on without a DAC, otherwise plugging
     * one in later would look like an automatic enable. This also covers a cold
     * start where the previous session left the switch on.
     */
    fun shouldForceOff(switchEnabled: Boolean, dacConnected: Boolean): Boolean =
        switchEnabled && !dacConnected
}
