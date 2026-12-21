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
package llm.slop.folkbox.ui.nativeui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import llm.slop.folkbox.Bookmarks
import llm.slop.folkbox.SettingsStore
import llm.slop.folkbox.SlopPlayer
import llm.slop.folkbox.ui.AskRequest
import llm.slop.folkbox.ui.bookmarkLine1
import llm.slop.folkbox.ui.bookmarkLine2

/**
 * The player's questions (PlaybackService.CMD_ASK) as Material dialogs: Classic's AskOverlay in Native's look. Same
 * answers: -1 is No or "Don't resume", otherwise 1 (create) or the bookmark's index (select).
 */
@Composable
fun NativeAsk(req: AskRequest) {
    val ctx = LocalContext.current
    val cat = SettingsStore.get(ctx).catalog
    if (req.kind == SlopPlayer.ASK_CREATE) {
        AlertDialog(
            onDismissRequest = { req.answer(-1) },
            text = { Text(cat.str("LANG_AUTO_BOOKMARK_QUERY")) },
            confirmButton = { TextButton(onClick = { req.answer(1) }) { Text(cat.str("LANG_SET_BOOL_YES")) } },
            dismissButton = { TextButton(onClick = { req.answer(-1) }) { Text(cat.str("LANG_SET_BOOL_NO")) } },
        )
        return
    }
    val marks = req.lines.mapNotNull { Bookmarks.parse(it) }
    AlertDialog(
        onDismissRequest = { req.answer(-1) },
        title = { Text(cat.str("LANG_BOOKMARK_SELECT_BOOKMARK")) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                itemsIndexed(marks) { i, bm ->
                    Column(Modifier.fillMaxWidth().clickable { req.answer(i) }.padding(vertical = 10.dp)) {
                        Text(bookmarkLine1(bm, false), style = MaterialTheme.typography.bodyLarge)
                        Text(bookmarkLine2(ctx, bm), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { req.answer(-1) }) { Text(cat.str("LANG_BOOKMARK_DONT_RESUME")) }
        },
    )
}
