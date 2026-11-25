package com.seamusic.playback

import com.seamusic.domain.model.DacSimulator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Effective state is simply `switch × DAC`, but the unplug/replug sequence is
 * the part users notice: unplugging must clear the switch, and plugging back in
 * must never turn it on again by itself.
 */
class DacSimulatorTest {

    @Test
    fun effectNeedsBothSwitchAndDac() {
        assertFalse(DacSimulator.isEffectActive(switchEnabled = false, dacConnected = false))
        assertFalse(DacSimulator.isEffectActive(switchEnabled = false, dacConnected = true))
        assertFalse(DacSimulator.isEffectActive(switchEnabled = true, dacConnected = false))
        assertTrue(DacSimulator.isEffectActive(switchEnabled = true, dacConnected = true))
    }

    @Test
    fun storedSwitchMustBeForcedOffWithoutDac() {
        assertTrue(DacSimulator.shouldForceOff(switchEnabled = true, dacConnected = false))
        assertFalse(DacSimulator.shouldForceOff(switchEnabled = true, dacConnected = true))
        assertFalse(DacSimulator.shouldForceOff(switchEnabled = false, dacConnected = false))
        assertFalse(DacSimulator.shouldForceOff(switchEnabled = false, dacConnected = true))
    }

    @Test
    fun unplugWhileActiveIsDetected() {
        assertTrue(
            DacSimulator.shouldDisableOnUnplug(
                switchEnabled = true,
                wasConnected = true,
                nowConnected = false,
            ),
        )
        assertFalse(
            DacSimulator.shouldDisableOnUnplug(
                switchEnabled = false,
                wasConnected = true,
                nowConnected = false,
            ),
        )
        assertFalse(
            DacSimulator.shouldDisableOnUnplug(
                switchEnabled = true,
                wasConnected = false,
                nowConnected = false,
            ),
        )
        assertFalse(
            DacSimulator.shouldDisableOnUnplug(
                switchEnabled = true,
                wasConnected = true,
                nowConnected = true,
            ),
        )
    }

    @Test
    fun replugDoesNotAutoEnable() {
        // Unplug while active: the stored switch is cleared.
        var switchEnabled = true
        var connected = true
        assertTrue(DacSimulator.isEffectActive(switchEnabled, connected))
        if (DacSimulator.shouldDisableOnUnplug(switchEnabled, connected, nowConnected = false)) {
            switchEnabled = false
        }
        connected = false
        assertFalse(DacSimulator.isEffectActive(switchEnabled, connected))

        // Replug: the switch stays off until the user turns it on again.
        connected = true
        assertFalse(DacSimulator.isEffectActive(switchEnabled, connected))
        assertFalse(DacSimulator.shouldForceOff(switchEnabled, connected))

        // Only an explicit user action turns it back on.
        switchEnabled = true
        assertTrue(DacSimulator.isEffectActive(switchEnabled, connected))
    }
}
