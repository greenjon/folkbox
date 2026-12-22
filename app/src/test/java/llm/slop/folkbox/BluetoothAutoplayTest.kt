/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox

import android.media.AudioDeviceInfo
import llm.slop.folkbox.BluetoothAutoplay.ANY
import llm.slop.folkbox.BluetoothAutoplay.DEVICE
import llm.slop.folkbox.BluetoothAutoplay.OFF
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothAutoplayTest {
    private val car = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP to "Car Kit"
    private val buds = 26 to "Buds" // BLE headset
    private val wired = AudioDeviceInfo.TYPE_WIRED_HEADPHONES to "Headphones"

    @Test fun offNeverPlays() = assertFalse(BluetoothAutoplay.matches(OFF, "Car Kit", listOf(car)))

    @Test fun anyBluetoothDevice() {
        assertTrue(BluetoothAutoplay.matches(ANY, null, listOf(car)))
        assertTrue(BluetoothAutoplay.matches(ANY, null, listOf(buds)))
        assertFalse(BluetoothAutoplay.matches(ANY, null, listOf(wired)))
    }

    @Test fun onlyTheChosenDevice() {
        assertTrue(BluetoothAutoplay.matches(DEVICE, "Car Kit", listOf(wired, car)))
        assertFalse(BluetoothAutoplay.matches(DEVICE, "Car Kit", listOf(buds)))
        assertFalse(BluetoothAutoplay.matches(DEVICE, null, listOf(car)))
        // A wired output that happens to share the name isn't Bluetooth.
        assertFalse(BluetoothAutoplay.matches(DEVICE, "Headphones", listOf(wired)))
    }
}
