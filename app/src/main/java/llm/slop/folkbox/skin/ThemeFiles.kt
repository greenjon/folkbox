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
package llm.slop.folkbox.skin

import llm.slop.folkbox.FileOps
import llm.slop.folkbox.R
import llm.slop.folkbox.tr
import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Rockbox's /.rockbox folder of theme files, kept in filesDir/rockbox: the
 * cabbiev2 files Folkbox bundles (assets/rockbox, unpacked once per install)
 * and the theme packages the user installs. Each package's files are listed
 * in .packages/NAME so Delete takes away what it brought.
 */
object ThemeFiles {
    /** A theme .cfg in themes/. */
    class Theme(val name: String, val file: File, val bundled: Boolean) {
        val text: String get() = file.readText()
        /** The .cfg's name: value pairs. */
        val values: List<Pair<String, String>> get() = text.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && ':' in it }
            .map { it.substringBefore(':').trim() to it.substringAfter(':').trim() }.toList()
        /** The value the .cfg gives [cfg], or null. */
        fun value(cfg: String): String? = values.lastOrNull { it.first == cfg }?.second
        /**
         * The name without a screen size ("cabbiev2 320x240" and "x.320x240x16" give "cabbiev2"
         * and "x"): installed themes of one family are one theme in several sizes.
         */
        val family: String get() = SIZE_TOKEN.replace(name, "").trim(' ', '.', '_', '-').ifEmpty { name }
    }

    private val SIZE_TOKEN = Regex("""[ ._-]?\d{2,4}x\d{2,4}(x\d{1,2})?""")
    private val sizes = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Pair<Int, Int>?>>()

    /** The LCD size [theme]'s skin is drawn for (see [SkinLoader.size]); null if it has none that loads. */
    fun lcdSize(ctx: Context, theme: Theme): Pair<Int, Int>? {
        val wps = wpsOf(ctx, theme) ?: return null
        return drawnFor(ctx, wps) ?: detectedSize(ctx, theme)
    }

    /** The LCD size [theme]'s skin gives itself, whatever [drawnFor] says. */
    fun detectedSize(ctx: Context, theme: Theme): Pair<Int, Int>? {
        val files = files(ctx)
        val wps = wpsOf(ctx, theme) ?: return null
        val stamp = wps.lastModified()
        sizes[wps.path]?.takeIf { it.first == stamp }?.let { return it.second }
        return SkinLoader.size(wps, files, sizeHints(ctx, wps)).also { sizes[wps.path] = stamp to it }
    }

    /** [theme]'s .wps, when it has one. */
    fun wpsOf(ctx: Context, theme: Theme): File? =
        theme.value("wps")?.let { skinFile(files(ctx), it) }?.takeIf { it.isFile }

    private fun relPath(ctx: Context, f: File) = f.normalize().relativeToOrNull(root(ctx).normalize())?.path

    /** Folkbox: the screen sizes chosen for skins (by path in [root]) that get their own wrong. */
    private fun drawnForAll(ctx: Context): Map<String, Pair<Int, Int>> =
        File(root(ctx), DRAWN_FOR).takeIf { it.isFile }?.readLines().orEmpty().mapNotNull { line ->
            val (path, size) = line.split('\t').takeIf { it.size == 2 } ?: return@mapNotNull null
            val (w, h) = size.split('x').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return@mapNotNull null
            path to (w to h)
        }.toMap()

    private fun writeDrawnFor(ctx: Context, map: Map<String, Pair<Int, Int>>) {
        FileOps.writeFileAtomic(File(root(ctx), DRAWN_FOR), map.entries.joinToString("\n") { (p, s) -> "$p\t${s.first}x${s.second}" })
        drawnForChanged.value++
    }

    /** The screen size chosen for [skin] (a .wps), or null to work it out. */
    fun drawnFor(ctx: Context, skin: File): Pair<Int, Int>? = relPath(ctx, skin)?.let { drawnForAll(ctx)[it] }

    /** The screen size chosen for [theme]'s skin, or null. */
    fun drawnFor(ctx: Context, theme: Theme): Pair<Int, Int>? = wpsOf(ctx, theme)?.let { drawnFor(ctx, it) }

    /** Draws [theme]'s skin for [size], or (null) the size it gives itself. */
    fun setDrawnFor(ctx: Context, theme: Theme, size: Pair<Int, Int>?) {
        val rel = wpsOf(ctx, theme)?.let { relPath(ctx, it) } ?: return
        val map = drawnForAll(ctx).toMutableMap()
        if (size == null) map.remove(rel) else map[rel] = size
        writeDrawnFor(ctx, map)
    }

    /** Counts changes to [drawnFor], for a theme on screen to load again. */
    val drawnForChanges: kotlinx.coroutines.flow.StateFlow<Int> get() = drawnForChanged
    private val drawnForChanged = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** The size of the .bmp a "backdrop" setting names, or null without one. */
    fun bmpSize(files: RbFiles, value: String?): Pair<Int, Int>? =
        value?.takeIf { it.isNotEmpty() && it != "-" }?.let { files.resolve(it) }?.takeIf { it.isFile }
            ?.let { RbBmp.size(it) }

    /** What the themes using [skin] (a .wps or .sbs) say about its screen: their and their package's names, their UI areas and backdrops. */
    fun sizeHints(ctx: Context, skin: File): SizeHints {
        val root = root(ctx)
        val rel = skin.relativeToOrNull(root)?.path ?: return SizeHints()
        val ext = skin.extension
        val files = files(ctx)
        val users = themes(ctx).filter { t -> t.value(ext)?.let { skinFile(files, it, ext) }?.normalize() == skin.normalize() }
        val pkgs = packages(ctx).filter { (_, list) -> rel in list }.map { it.first }
        return SizeHints(users.map { it.name } + pkgs, users.mapNotNull { SizeHints.uiArea(it.value("ui viewport")) },
            users.mapNotNull { bmpSize(files, it.value("backdrop")) })
    }

    /** What installing a package found, in the manner of Rockbox's checkwps. */
    class Report(val packageName: String, val lines: List<String>, val themes: List<String>, val failed: Boolean)

    private const val MAX_BYTES = 64L shl 20
    private const val MAX_FILES = 4000
    private const val BUNDLE_STAMP = ".bundled"
    private const val PACKAGES = ".packages"
    private const val DRAWN_FOR = ".drawnfor"
    /** Rockbox's font pack in the app's assets (app/build.gradle.kts makeFonts). */
    private const val FONT_PACK = "rbfonts"

    fun root(ctx: Context) = File(ctx.filesDir, "rockbox")
    /**
     * The skin file a "wps" (or "sbs") setting names, as Rockbox reads it: a name or a path,
     * with or without the extension. Null for "-" or nothing.
     */
    fun skinFile(files: RbFiles, value: String, ext: String = "wps"): File? {
        if (value.isBlank() || value == "-") return null
        val path = if ('/' in value) value else "/.rockbox/wps/$value"
        return files.resolve(if (path.endsWith(".$ext", ignoreCase = true)) path else "$path.$ext")
    }

    fun files(ctx: Context) = RbFiles(root(ctx)) { name ->
        ctx.assets.list(FONT_PACK)?.firstOrNull { it.equals(name, ignoreCase = true) }
            ?.let { found -> ctx.assets.open("$FONT_PACK/$found").use { it.readBytes() } }
    }

    private fun stamp(ctx: Context) =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString() }.getOrDefault("0")

    /** Whether this version's bundled files are unpacked already ([ensureBundled] would do nothing). */
    fun isBundled(ctx: Context): Boolean {
        val marker = File(root(ctx), BUNDLE_STAMP)
        return marker.isFile && marker.bufferedReader().use { it.readLine() } == stamp(ctx)
    }

    /**
     * Unpacks the bundled files when this install hasn't yet (they change only with the app).
     * One thread at a time: the others wait, then find the marker and return.
     */
    @Synchronized
    fun ensureBundled(ctx: Context) {
        val root = root(ctx)
        val stamp = stamp(ctx)
        val marker = File(root, BUNDLE_STAMP)
        if (marker.isFile && marker.readLines().firstOrNull() == stamp) return
        val list = ArrayList<String>()
        fun copy(asset: String) {
            val kids = ctx.assets.list(asset).orEmpty()
            if (kids.isEmpty()) {
                val rel = asset.removePrefix("rockbox/")
                val out = File(root, rel)
                out.parentFile?.mkdirs()
                FileOps.writeFileAtomic(out, ctx.assets.open(asset).use { it.readBytes() })
                list += rel
            } else kids.forEach { copy("$asset/$it") }
        }
        copy("rockbox")
        // Files an earlier version bundled and this one doesn't (its fonts, now in the font pack).
        val earlier = if (marker.isFile) marker.readLines().drop(1) else emptyList()
        (earlier - list.toSet()).forEach { File(root, it).delete() }
        FileOps.writeFileAtomic(marker, (listOf(stamp) + list).joinToString("\n"))
    }

    private fun bundledFiles(ctx: Context): Set<String> =
        File(root(ctx), BUNDLE_STAMP).takeIf { it.isFile }?.readLines()?.drop(1)?.toSet() ?: emptySet()

    /** The theme .cfg files, bundled first, then by name; ones whose skin wouldn't load are left out. */
    fun themes(ctx: Context): List<Theme> {
        ensureBundled(ctx)
        val bundled = bundledFiles(ctx)
        val broken = packages(ctx).flatMap { it.second.filter { l -> l.startsWith("broken ") }.map { l -> l.removePrefix("broken ") } }.toSet()
        return File(root(ctx), "themes").listFiles { f -> f.isFile && f.name.endsWith(".cfg", ignoreCase = true) }.orEmpty()
            .filter { "themes/${it.name}" !in broken }
            .map { Theme(it.nameWithoutExtension, it, "themes/${it.name}" in bundled) }
            .sortedWith(compareBy({ !it.bundled }, { it.name.lowercase() }))
    }

    /** The .wps files, for the While Playing Screen list; [ext] "sbs" for the Base Skin list. */
    fun skins(ctx: Context, ext: String = "wps"): List<File> {
        ensureBundled(ctx)
        return File(root(ctx), "wps").listFiles { f -> f.isFile && f.name.endsWith(".$ext", ignoreCase = true) }.orEmpty()
            .sortedBy { it.name.lowercase() }
    }

    /**
     * The .fnt files Rockbox's Font browser lists from /.rockbox/fonts: the font pack's and the
     * ones packages installed, by name (so by height, as Rockbox names them "15-Adobe-Helvetica").
     */
    fun fonts(ctx: Context): List<String> {
        val pack = ctx.assets.list(FONT_PACK).orEmpty().toList()
        val installed = File(root(ctx), "fonts").list().orEmpty().toList()
        return (pack + installed).filter { it.endsWith(".fnt") }.distinct().sortedBy { it.lowercase() }
    }

    private fun packages(ctx: Context): List<Pair<String, List<String>>> =
        File(root(ctx), PACKAGES).listFiles().orEmpty().map { it.name to it.readLines() }

    /**
     * Installs a Rockbox theme package: the .zip's ".rockbox/" tree goes into
     * [root], paths kept. Then each .wps and .sbs is loaded as Rockbox would
     * ([check], given the screen size when it's known: a status bar takes its
     * theme's .wps's, from [size]), and what fails or isn't supported is reported.
     */
    fun install(ctx: Context, uri: Uri, displayName: String, check: (File, Pair<Int, Int>?) -> List<String>?,
                size: (File) -> Pair<Int, Int>?): Report {
        ensureBundled(ctx)
        val root = root(ctx)
        val canon = root.canonicalFile
        val name = displayName.substringAfterLast('/').removeSuffix(".zip").ifEmpty { "theme" }
        val written = ArrayList<String>()
        val lines = ArrayList<String>()
        var total = 0L
        val bundled = bundledFiles(ctx)
        // Unpacked beside the tree first, so a package that fails part way leaves nothing behind.
        val stage = File(root, ".staging")
        stage.deleteRecursively()
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        val path = e.name.replace('\\', '/')
                        val at = path.indexOf(".rockbox/", ignoreCase = true)
                        if (at < 0 || e.isDirectory) continue
                        val rel = path.substring(at + ".rockbox/".length)
                        if (rel.isEmpty() || rel.startsWith(".")) continue
                        val out = File(root, rel).canonicalFile
                        // Nothing may land outside the folder (a "../" in the zip).
                        if (!out.path.startsWith(canon.path + File.separator)) throw SecurityException(tr(R.string.settings_theme_unsafe_path, path))
                        if (written.size >= MAX_FILES) throw IllegalStateException(tr(R.string.settings_theme_too_many_files))
                        // Into the folders and over the files already there, whatever their case, as on FAT.
                        val relCanon = files(ctx).find(canon, out.path.removePrefix(canon.path + File.separator))
                            .relativeTo(canon).path
                        if (relCanon in bundled) { lines += tr(R.string.settings_theme_skipped, relCanon); continue }
                        val staged = File(stage, relCanon)
                        staged.parentFile?.mkdirs()
                        staged.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val n = zip.read(buf)
                                if (n < 0) break
                                total += n
                                if (total > MAX_BYTES) throw IllegalStateException(tr(R.string.settings_theme_too_big, MAX_BYTES shr 20))
                                o.write(buf, 0, n)
                            }
                        }
                        written += relCanon
                    }
                }
            } ?: throw IllegalStateException(tr(R.string.settings_theme_cant_open))
            // Looked up again as each lands: names within the package can differ only by case too.
            written.replaceAll { rel ->
                val out = files(ctx).find(root, rel)
                out.parentFile?.mkdirs()
                File(stage, rel).copyTo(out, overwrite = true)
                out.relativeTo(root).path
            }
        } catch (e: Exception) {
            return Report(name, listOf(e.message ?: e.toString()), emptyList(), true)
        } finally {
            stage.deleteRecursively()
        }
        if (written.isEmpty()) return Report(name, listOf(tr(R.string.settings_theme_no_rockbox)), emptyList(), true)

        File(root, PACKAGES).mkdirs()
        val listing = File(File(root, PACKAGES), name)
        // The files just written are this package's now: other listings lose their "broken" marks for them,
        // and a listing all of whose files came again (the same package under another name) goes.
        for ((other, update) in supersede(packages(ctx).filter { it.first != name }, written.toSet())) {
            val f = File(File(root, PACKAGES), other)
            if (update == null) f.delete() else FileOps.writeFileAtomic(f, update.joinToString("\n"))
        }
        FileOps.writeFileAtomic(listing, written.distinct().joinToString("\n"))
        // Check each skin, and each theme's skin.
        val cfgs = written.filter { it.startsWith("themes/") && it.endsWith(".cfg", ignoreCase = true) }
        fun setting(cfg: String, key: String) = File(root, cfg).readLines().map { it.trim() }
            .firstOrNull { it.startsWith("$key:") }?.substringAfter(':')?.trim()?.takeIf { it.isNotEmpty() && it != "-" }
        fun skinRel(value: String?, ext: String) = value?.let { skinFile(files(ctx), it, ext)?.relativeToOrNull(root)?.path }
        val lcdOf = HashMap<String, Pair<Int, Int>>()
        for (cfg in cfgs) {
            val sbs = skinRel(setting(cfg, "sbs"), "sbs") ?: continue
            val wps = skinRel(setting(cfg, "wps"), "wps")?.let { File(root, it) }?.takeIf { it.isFile } ?: continue
            size(wps)?.let { lcdOf[sbs] = it }
        }
        val bad = HashSet<String>()
        for (rel in written.filter { it.endsWith(".wps", ignoreCase = true) || it.endsWith(".sbs", ignoreCase = true) }) {
            val problems = check(File(root, rel), lcdOf[rel])
            if (problems == null) { lines += tr(R.string.settings_theme_file_ok, rel); continue }
            lines += problems.map { "$rel: $it" }
            if (problems.any { it.startsWith("Error") }) bad += rel
        }
        val themes = ArrayList<String>()
        val broken = ArrayList<String>()
        for (rel in cfgs) {
            val wps = setting(rel, "wps")
            val wpsRel = skinRel(wps, "wps")
            if (wpsRel != null && (wpsRel in bad || !File(root, wpsRel).isFile)) {
                broken += rel
                lines += tr(R.string.settings_theme_not_listed, rel.removePrefix("themes/"), wps.orEmpty())
            } else themes += rel.removePrefix("themes/").substringBeforeLast('.')
        }
        FileOps.writeFileAtomic(listing, (written + broken.map { "broken $it" }).joinToString("\n"))
        return Report(name, lines, themes, themes.isEmpty() && broken.isNotEmpty())
    }

    /**
     * How the other packages' listings change when a package writes [written]: listed by name, with the new
     * lines, or null to delete a listing whose every file was written again. Listings that don't change are left out.
     */
    internal fun supersede(listings: List<Pair<String, List<String>>>, written: Set<String>): List<Pair<String, List<String>?>> =
        listings.mapNotNull { (name, lines) ->
            val files = lines.filterNot { it.startsWith("broken ") }
            if (files.isNotEmpty() && files.all { it in written }) return@mapNotNull name to null
            val kept = lines.filterNot { it.startsWith("broken ") && it.removePrefix("broken ") in written }
            if (kept.size == lines.size) null else name to kept
        }

    /** The package [theme] came in and the themes it lists, as delete() would take them; null if none. */
    fun packageOf(ctx: Context, theme: Theme): Pair<String, List<String>>? {
        val rel = "themes/${theme.file.name}"
        val (name, files) = packages(ctx).firstOrNull { (_, files) -> rel in files } ?: return null
        return name to files.filter { it.startsWith("themes/") && it.endsWith(".cfg") }
            .map { it.removePrefix("themes/").removeSuffix(".cfg") }
    }

    /** Takes away the package [theme] came in (every file it brought that no other package has). */
    fun delete(ctx: Context, theme: Theme): Boolean {
        if (theme.bundled) return false
        val root = root(ctx)
        val rel = "themes/${theme.file.name}"
        val pkgs = packages(ctx)
        val mine = pkgs.firstOrNull { (_, files) -> rel in files }
        if (mine == null) return theme.file.delete()
        val others = pkgs.filter { it !== mine }.flatMap { it.second }.toSet()
        for (f in mine.second) if (!f.startsWith("broken ") && f !in others) File(root, f).delete()
        File(File(root, PACKAGES), mine.first).delete()
        drawnForAll(ctx).let { m -> m.filterKeys { File(root, it).isFile }.takeIf { it.size != m.size }?.let { writeDrawnFor(ctx, it) } }
        // Folders the package left empty.
        root.walkBottomUp().filter { it.isDirectory && it != root && it.list()?.isEmpty() == true }.forEach { it.delete() }
        return true
    }
}
