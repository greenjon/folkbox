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
package llm.slop.folkbox.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import llm.slop.folkbox.AppScope
import llm.slop.folkbox.Backup
import llm.slop.folkbox.R
import llm.slop.folkbox.tr

/** Settings › Manage Settings' Back Up Everything and Restore From Backup, for Classic and Native. */
class BackupActions(val backup: () -> Unit, val restore: () -> Unit) {
    companion object {
        /** The menu items' functions (FolkboxSettings.addMenu). */
        const val BACKUP = "folkbox_backup"
        const val RESTORE = "folkbox_restore"

        /** What Restore asks before the file picker. */
        fun confirmText() = tr(R.string.backup_restore_confirm)
    }
}

@Composable
fun rememberBackupActions(): BackupActions {
    val ctx = LocalContext.current
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // AppScope: leaving the screen mustn't stop a backup or restore half way.
        AppScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { Backup.write(ctx, it) } }
                    .onFailure { android.util.Log.w("Folkbox", "backup failed", it) }.isSuccess
            }
            Splash.show(ctx, tr(if (ok) R.string.backup_saved else R.string.backup_failed))
        }
    }
    val loader = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        AppScope.launch { restore(ctx.applicationContext, uri) }
    }
    return BackupActions(backup = { saver.launch(Backup.fileName()) }, restore = { loader.launch(arrayOf("application/zip", "*/*")) })
}

private suspend fun restore(ctx: Context, uri: android.net.Uri) {
    val entries = withContext(Dispatchers.IO) {
        runCatching { ctx.contentResolver.openInputStream(uri)!!.use { Backup.read(it) } }.getOrNull()
    }
    if (entries == null) { Splash.show(ctx, tr(R.string.backup_not_a_backup), long = true); return }
    val r = try {
        val playlists = withContext(Dispatchers.IO) { Backup.restoreFiles(ctx, entries) } + Backup.restoreSmart(ctx, entries)
        Backup.finish(ctx, entries, playlists)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        android.util.Log.w("Folkbox", "restore failed", e)
        Splash.show(ctx, tr(R.string.backup_restore_failed), long = true)
        return
    }
    val text = tr(R.string.backup_restored, r.changelog, r.playlists) +
        if (r.noDatabase) " " + tr(R.string.backup_restored_no_database) else ""
    Splash.show(ctx, text, long = true)
}
