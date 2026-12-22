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
import llm.slop.folkbox.OutputSets.Output
import org.junit.Assert.assertEquals
import org.junit.Test

class OutputSetsTest {
    @Test fun deviceTypesGoToTheirSet() {
        assertEquals(Output.BLUETOOTH, OutputSets.outputOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertEquals(Output.BLUETOOTH, OutputSets.outputOf(26)) // BLE headset
        assertEquals(Output.WIRED, OutputSets.outputOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES))
        assertEquals(Output.WIRED, OutputSets.outputOf(AudioDeviceInfo.TYPE_LINE_ANALOG))
        assertEquals(Output.USB, OutputSets.outputOf(AudioDeviceInfo.TYPE_USB_HEADSET))
        assertEquals(Output.USB, OutputSets.outputOf(AudioDeviceInfo.TYPE_USB_DEVICE))
        assertEquals(Output.SPEAKER, OutputSets.outputOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        // Phone calls' Bluetooth isn't where music plays; the speaker's set is the fallback.
        assertEquals(Output.SPEAKER, OutputSets.outputOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO))
    }

    @Test fun filesAreRockboxCfgNames() =
        assertEquals(listOf("speaker", "wired", "bluetooth", "usb"), Output.entries.map { it.file })
}
