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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import java.io.File

/**
 * Pictures for what has no cover of its own, drawn once and kept in the cache: a big letter for the
 * letters [MediaTree] splits long lists by, and a record for songs without a cover. Without them
 * Android Auto shows a warning triangle. Blocking: call off the main thread.
 */
object CoverTile {
    private const val PX = 512
    // The app icon's cream, on a lighter shade of its green: a car's screen is black.
    private const val BACK = 0xFF235C35.toInt()
    private const val FRONT = 0xFFF5EFE3.toInt()
    /** Raise it when the drawings change, so the kept ones aren't used. */
    private const val VERSION = 1

    /** [text] as large as fits: one letter, or the few that a letter like ß has as a capital. */
    fun letter(ctx: Context, text: String): File = file(ctx, "l" + text.map { Integer.toHexString(it.code) }.joinToString("_")) { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FRONT; typeface = Typeface.DEFAULT_BOLD; textSize = PX * 0.72f }
        val b = Rect().also { p.getTextBounds(text, 0, text.length, it) }
        val most = PX * 0.72f
        val scale = minOf(1f, most / maxOf(b.width(), b.height(), 1))
        if (scale < 1f) { p.textSize *= scale; p.getTextBounds(text, 0, text.length, b) }
        c.drawText(text, PX / 2f - b.exactCenterX(), PX / 2f - b.exactCenterY(), p)
    }

    fun record(ctx: Context): File = file(ctx, "record") { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FRONT; alpha = 190; style = Paint.Style.STROKE; strokeWidth = PX * 0.035f }
        c.drawCircle(PX / 2f, PX / 2f, PX * 0.27f, p)
        c.drawCircle(PX / 2f, PX / 2f, PX * 0.06f, p)
    }

    private fun file(ctx: Context, name: String, draw: (Canvas) -> Unit): File {
        val f = File(ctx.cacheDir, "tiles/$VERSION-$name.jpg")
        if (f.exists()) return f
        val bmp = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888)
        Canvas(bmp).let { it.drawColor(BACK); draw(it) }
        f.parentFile?.mkdirs()
        // Two lists can ask for the same tile at once: each writes its own file, and a finished one takes the name.
        val tmp = File.createTempFile("tile", null, f.parentFile)
        try {
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            if (!tmp.renameTo(f) && !f.exists()) throw java.io.IOException("can't write $f")
        } finally {
            tmp.delete()
        }
        return f
    }
}
