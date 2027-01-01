/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/fileop.c - Copyright (C) 2002 Björn Stenberg; 2024 William Wilgus
 *   apps/onplay.c - Copyright (C) 2002 Björn Stenberg
 *   apps/plugins/properties.c - Copyright (C) 2006 Peter D'Hoye
 * and the other Rockbox contributors (third_party/rockbox/docs/CREDITS).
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
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import llm.slop.folkbox.ui.Doc
import llm.slop.folkbox.ui.MusicTree
import java.io.File
import java.io.IOException

/**
 * Rockbox's file operations (apps/fileop.c) on the music folder, through the
 * Storage Access Framework: rename, delete, cut/copy/paste, create directory,
 * and the numbers the Properties plugin shows (apps/plugins/properties.c).
 */
object FileOps {
    /** Rockbox's clipboard (onplay.c): one file or folder, cut or copied. */
    object Clipboard {
        @Volatile var doc: Doc? = null
        @Volatile var parentId: String? = null
        @Volatile var cut = false
        fun clip(d: Doc, parent: String, isCut: Boolean) { doc = d; parentId = parent; cut = isCut }
        fun clear() { doc = null; parentId = null }
    }

    /** A file or folder in [parentId]: id, name, folder?, size, modified. */
    class Child(val id: String, val name: String, val isDir: Boolean, val size: Long, val modified: Long)

    /** The folder's entries, or null when it can't be listed (a failed listing is not an empty folder). */
    private fun listChildren(ctx: Context, tree: Uri, parentId: String): List<Child>? {
        val out = mutableListOf<Child>()
        return runCatching {
            ctx.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId), arrayOf(
                Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
                Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
                while (c.moveToNext()) out += Child(c.getString(0), c.getString(1) ?: "",
                    c.getString(2) == Document.MIME_TYPE_DIR, c.getLong(3), c.getLong(4))
                out
            }
        }.getOrNull()
    }

    fun children(ctx: Context, tree: Uri, parentId: String): List<Child> = listChildren(ctx, tree, parentId).orEmpty()

    /** The text of the file [name] at the top of the music folder, or null if it isn't there or can't be read. */
    fun readTopText(ctx: Context, tree: Uri, name: String): String? {
        val id = children(ctx, tree, MusicTree.rootId(tree)).firstOrNull { !it.isDir && it.name == name }?.id ?: return null
        return runCatching {
            ctx.contentResolver.openInputStream(MusicTree.docUri(tree, id))!!.bufferedReader().use { it.readText() }
        }.getOrNull()
    }

    fun info(ctx: Context, tree: Uri, id: String): Child? = runCatching {
        ctx.contentResolver.query(MusicTree.docUri(tree, id), arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
            if (c.moveToFirst()) Child(c.getString(0), c.getString(1) ?: "",
                c.getString(2) == Document.MIME_TYPE_DIR, c.getLong(3), c.getLong(4)) else null
        }
    }.getOrNull()

    fun exists(ctx: Context, tree: Uri, parentId: String, name: String) =
        children(ctx, tree, parentId).any { it.name == name }

    /** Rockbox rename_file(): null if it failed (or the name is taken). */
    fun rename(ctx: Context, tree: Uri, parentId: String, doc: Doc, newName: String): String? {
        val siblings = listChildren(ctx, tree, parentId) ?: return null
        return renameIn(siblings, doc.id, doc.name, newName) { id, name -> renameDoc(ctx, tree, id, name) }
    }

    /**
     * [rename] with Android's part passed in: ([renameDoc]: id and new name to new id, or null).
     * Android's storage ignores case, and its provider adds " (1)" to a name that is taken, even by
     * the file being renamed. So another file's name is refused whatever its case, and a change of
     * case only goes through a temporary name.
     */
    internal fun renameIn(siblings: List<Child>, id: String, oldName: String, newName: String,
                          renameDoc: (String, String) -> String?): String? {
        if (newName == oldName) return id
        if (siblings.any { it.id != id && it.name.equals(newName, ignoreCase = true) }) return null   // FORC_PATH_EXISTS
        if (!newName.equals(oldName, ignoreCase = true)) return renameDoc(id, newName)
        val tmp = renameDoc(id, "$newName.tmp") ?: return null
        renameDoc(tmp, newName)?.let { return it }
        renameDoc(tmp, oldName)
        return null
    }

    /** Rockbox delete_fileobject(): a file, or a folder and everything in it. */
    fun delete(ctx: Context, tree: Uri, id: String): Boolean = runCatching {
        DocumentsContract.deleteDocument(ctx.contentResolver, MusicTree.docUri(tree, id))
    }.getOrDefault(false)

    /** Rockbox create_dir(): the new folder's id, or null. */
    fun mkdir(ctx: Context, tree: Uri, parentId: String, name: String): String? {
        if (exists(ctx, tree, parentId, name)) return null
        return runCatching {
            DocumentsContract.createDocument(ctx.contentResolver, MusicTree.docUri(tree, parentId), Document.MIME_TYPE_DIR, name)
        }.getOrNull()?.let { DocumentsContract.getDocumentId(it) }
    }

    /**
     * Rockbox copy_move_fileobject(): paste the clipboard into [destId]. Moving
     * tries a plain move first, then copy + delete, as Rockbox tries rename
     * first. [overwrite]: replace something of the same name (asked first); a
     * folder of the same name is merged into, as copy_move_directory() does
     * with PASTE_OVERWRITE, and is never deleted.
     */
    suspend fun paste(ctx: Context, tree: Uri, destId: String, overwrite: Boolean): Boolean = withContext(Dispatchers.IO) {
        val src = Clipboard.doc ?: return@withContext false
        val srcParent = Clipboard.parentId ?: return@withContext false
        if (srcParent == destId) return@withContext true                                  // FORC_NOOP
        // relate() of the source and the final target (destination + name): refuse anything but "different".
        if (related(src.id, destId.trimEnd('/') + "/" + src.name)) return@withContext false
        val ok = transfer(ctx, tree, src.id, src.name, src.isDir, srcParent, destId, Clipboard.cut, overwrite)
        if (ok) Clipboard.clear()
        ok
    }

    /** Rockbox relate(): is [a] the same as, inside, or around [b]? (Document ids are paths.) */
    internal fun related(a: String, b: String): Boolean {
        val x = a.trimEnd('/'); val y = b.trimEnd('/')
        return x == y || x.startsWith("$y/") || y.startsWith("$x/")
    }

    private fun transfer(ctx: Context, tree: Uri, id: String, name: String, isDir: Boolean, parentId: String,
                         destId: String, cut: Boolean, overwrite: Boolean): Boolean {
        val dest = listChildren(ctx, tree, destId) ?: return false
        val existing = dest.firstOrNull { it.name == name }
        if (existing != null && (!overwrite || existing.isDir != isDir)) return false
        if (isDir) {
            if (existing == null && cut && move(ctx, tree, id, parentId, destId)) return true
            val kids = listChildren(ctx, tree, id) ?: return false
            val newDir = existing?.id ?: mkdir(ctx, tree, destId, name) ?: return false
            if (!kids.all { transfer(ctx, tree, it.id, it.name, it.isDir, id, newDir, cut, overwrite) }) return false
            return !cut || delete(ctx, tree, id)
        }
        var copied = false
        val put = {
            (cut && move(ctx, tree, id, parentId, destId)) || copyFile(ctx, tree, id, name, destId).also { copied = it }
        }
        val ok = if (existing == null) put()
            else replacing(existing.id, name, dest.map { it.name }, { doc, to -> renameDoc(ctx, tree, doc, to) },
                { delete(ctx, tree, it) }, put)
        return ok && (!(cut && copied) || delete(ctx, tree, id))
    }

    /**
     * Puts a new file where the document [oldId] called [name] is, and never loses the old one on the way:
     * it is renamed to "[name].tmp" first, deleted only once [put] has worked, and gets its name back if
     * it hasn't. [taken]: the names in the folder (a .tmp left by a crash may be the only copy of something).
     */
    internal fun replacing(oldId: String, name: String, taken: List<String>, renameDoc: (String, String) -> String?,
                           delete: (String) -> Boolean, put: () -> Boolean): Boolean {
        val aside = generateSequence(1) { it + 1 }.map { if (it == 1) "$name.tmp" else "$name.$it.tmp" }
            .first { n -> taken.none { it.equals(n, ignoreCase = true) } }
        val kept = renameDoc(oldId, aside) ?: return false
        if (put()) { delete(kept); return true }
        renameDoc(kept, name)
        return false
    }

    private fun renameDoc(ctx: Context, tree: Uri, id: String, name: String): String? = runCatching {
        DocumentsContract.renameDocument(ctx.contentResolver, MusicTree.docUri(tree, id), name)
    }.getOrNull()?.let { DocumentsContract.getDocumentId(it) }

    private fun move(ctx: Context, tree: Uri, id: String, parentId: String, destId: String) = runCatching {
        DocumentsContract.moveDocument(ctx.contentResolver, MusicTree.docUri(tree, id),
            MusicTree.docUri(tree, parentId), MusicTree.docUri(tree, destId))
    }.getOrNull() != null

    /**
     * Writes a document and makes sure it's on the card. Android's storage takes writes into memory first, so on a
     * full card every write "works" and only the sync fails; without it a cut-off copy would pass for a good one.
     */
    private fun writeSynced(ctx: Context, doc: Uri, write: (java.io.OutputStream) -> Unit) {
        ParcelFileDescriptor.AutoCloseOutputStream(ctx.contentResolver.openFileDescriptor(doc, "wt")!!).use { o ->
            write(o)
            o.flush()
            // A cloud folder may give a pipe, which can't be synced.
            if (OsConstants.S_ISREG(Os.fstat(o.fd).st_mode)) o.fd.sync()
        }
    }

    private fun copyFile(ctx: Context, tree: Uri, id: String, name: String, destId: String): Boolean {
        val r = ctx.contentResolver
        val mime = r.getType(MusicTree.docUri(tree, id)) ?: "application/octet-stream"
        val out = runCatching { DocumentsContract.createDocument(r, MusicTree.docUri(tree, destId), mime, name) }
            .getOrNull() ?: return false
        val ok = runCatching {
            r.openInputStream(MusicTree.docUri(tree, id))!!.use { i -> writeSynced(ctx, out) { o -> i.copyTo(o, 1 shl 16) } }
            true
        }.getOrDefault(false)
        if (!ok) runCatching { DocumentsContract.deleteDocument(r, out) }      // Rockbox removes a failed copy
        return ok
    }

    /**
     * Replaces the contents of [file] without ever leaving it half-written: the bytes go to
     * "[file].tmp", which is then renamed over it (atomic within one folder). Throws
     * [java.io.IOException] if that fails; the old file is then intact and the temp file gone.
     */
    fun writeFileAtomic(file: File, bytes: ByteArray) {
        val tmp = File(file.path + ".tmp")
        try {
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) throw IOException("can't rename ${tmp.name} to ${file.name}")
        } catch (e: Exception) {
            tmp.delete()
            throw if (e is IOException) e else IOException(e)
        }
    }

    fun writeFileAtomic(file: File, text: String) = writeFileAtomic(file, text.toByteArray(Charsets.UTF_8))

    /**
     * The same for a document on the card: writes "name.tmp" beside [docId], then deletes the old
     * document and renames the temp one to the old name. If anything fails before the delete, the
     * old file is intact and the temp one removed; if the rename fails after it, the data stays
     * in the temp file. Returns the document's id afterwards, or null if it failed.
     */
    fun replaceDocument(ctx: Context, tree: Uri, docId: String, bytes: ByteArray): String? {
        val r = ctx.contentResolver
        val parent = if ('/' in docId) docId.substringBeforeLast('/') else docId.substringBefore(':') + ":"
        val name = info(ctx, tree, docId)?.name?.takeIf { it.isNotEmpty() } ?: docId.substringAfterLast('/').substringAfterLast(':')
        val tmpName = "$name.tmp"
        val siblings = listChildren(ctx, tree, parent) ?: return null
        siblings.filter { it.name == tmpName }.forEach { delete(ctx, tree, it.id) }
        val tmp = runCatching {
            DocumentsContract.createDocument(r, MusicTree.docUri(tree, parent), "application/octet-stream", tmpName)
        }.getOrNull() ?: return null
        val wrote = runCatching { writeSynced(ctx, tmp) { it.write(bytes) } }.isSuccess
        if (!wrote || !delete(ctx, tree, docId)) {
            runCatching { DocumentsContract.deleteDocument(r, tmp) }
            return null
        }
        val renamed = runCatching { DocumentsContract.renameDocument(r, tmp, name) }.getOrNull() ?: return null
        return DocumentsContract.getDocumentId(renamed)
    }

    /** Rockbox collect_dir_stats(): subfolders, files, bytes and audio files under a folder. */
    class DirStats(var dirs: Int = 0, var files: Int = 0, var bytes: Long = 0, var audio: Int = 0)

    suspend fun dirStats(ctx: Context, tree: Uri, id: String): DirStats = withContext(Dispatchers.IO) {
        val s = DirStats()
        fun go(dir: String) {
            for (c in children(ctx, tree, dir)) {
                if (c.isDir) { s.dirs++; go(c.id) }
                else {
                    s.files++; s.bytes += c.size
                    if (MusicTree.isAudio(c.name, "")) s.audio++
                }
            }
        }
        go(id)
        s
    }

    /** Rockbox human_size(): "123 KiB", switching unit at the 10K boundary. */
    fun humanSize(bytes: Long, units: List<String>): String {
        var n = bytes
        var i = 0
        while (i < units.size - 1 && n >= 10 * 1024) { n = n shr 10; i++ }
        return "$n ${units[i]}"
    }
}
