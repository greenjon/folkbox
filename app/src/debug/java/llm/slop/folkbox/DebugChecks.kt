/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2027 greenjon and the Folkbox contributors
 *
 * This program is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 *
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
package llm.slop.folkbox

import android.content.ContentProvider
import android.content.ContentValues
import android.net.Uri
import android.os.StrictMode

/**
 * Debug builds only: logs (tag StrictMode) file and network use on the main thread, and streams and
 * cursors nobody closed, with where they were opened. A provider, because Android starts those first.
 */
class DebugChecks : ContentProvider() {
    override fun onCreate(): Boolean {
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build())
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().penaltyLog().build())
        return true
    }

    override fun getType(uri: Uri) = null
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
}
