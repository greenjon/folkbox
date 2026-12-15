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

import java.io.File
import java.util.IdentityHashMap

/** Rockbox's viewport (struct skin_viewport), after convert_viewport(). */
class Viewport(
    val node: Node,
    val label: String?,
    val isDefault: Boolean,
    /** %Vi: its tags run but it never draws (VP_NEVER_VISIBLE). */
    val neverVisible: Boolean,
    /** %Vl: shown only by %Vd (VP_DRAW_HIDEABLE). */
    val hideable: Boolean,
    val x: Int, val y: Int, val width: Int, val height: Int,
    /** 0 the system font, 1 the UI font, 2+ a %Fl slot. */
    val fontId: Int,
) {
    var font: RbFont? = null
    /** Colours as set where the viewport is declared ([%Vf], [%Vb] on its own line). */
    var baseFg = 0
    var baseBg = 0
    val lines: List<Node> get() = node.children.firstOrNull() ?: emptyList()
}

/** %Lb: list items drawn by the viewports labelled [label], each [width] x [height] (-1: the UI viewport's). */
class ListCfg(val label: String, val width: Int, val height: Int, val tile: Boolean)

/** %LT / %LI: the item [offset] from the one being drawn, [wrap] round the list's ends (struct listitem). */
class ListItemRef(val offset: Int, val wrap: Boolean)

/** A %xl image (struct gui_img); [listIcons], the iconset in use (`__list_icons__`). */
class SkinImage(val label: String, val bmp: RbBmp, val x: Int, val y: Int, val subimages: Int, val listIcons: Boolean = false) {
    val subHeight = (bmp.height / subimages.coerceAtLeast(1)).coerceAtLeast(1)
}

/** %xd: an image, a fixed subimage or the tag that picks one, and an offset. */
class ImageDisplay(val img: SkinImage, val subimage: Int, val token: Node?, val offset: Int)

/** A progress, volume or battery bar (struct progressbar). */
class Bar(
    val type: String,
    val x: Int, val y: Int, val width: Int, val height: Int,
    val image: SkinImage?, val slider: SkinImage?, val backdrop: SkinImage?,
    val invert: Boolean, val nofill: Boolean, val noborder: Boolean, val nobar: Boolean,
    val horizontal: Boolean,
)

/** %Cl. */
class AlbumArt(val x: Int, val y: Int, val width: Int, val height: Int, val xalign: Char, val yalign: Char)

/** %T and the regions bars get (struct touchregion). */
class TouchRegion(
    val vp: Viewport,
    val x: Int, val y: Int, val width: Int, val height: Int,
    val wpad: Int, val hpad: Int,
    val action: String,
    /** "press", "long_press" or "repeat_press". */
    val press: String,
    val reverse: Boolean,
    val allowLocked: Boolean,
    val bar: Bar?,
    val setting: String?, val value: String?,
    val label: String? = null,
)

/** %Vs and %Vg (struct line_desc). */
data class LineStyle(
    val style: Int = DEFAULT,
    val textColor: Int = 0,
    val lineColor: Int = 0,
    val lineEndColor: Int = 0,
    val nlines: Int = 1,
    val line: Int = 0,
) {
    companion object {
        const val DEFAULT = 0
        const val INVERT = 1
        const val COLORED = 2
        const val GRADIENT = 4
    }
}

class Gradient(val start: Int, val end: Int, val text: Int?)

/** %dr: a filled rectangle, a top-to-bottom gradient when [start] and [end] differ. */
class DrawRect(val x: Int, val y: Int, val w: Int, val h: Int, val start: Int, val end: Int)

/** %if(tag, op, operand[, options]). */
class LogicalIf(val token: Node, val op: String, val operand: Param, val options: Int?)

/**
 * A skin loaded as Rockbox's skin_data_load() does: the parsed tree with each
 * tag's parse-time data, its images, fonts and backdrop, on an LCD of
 * [width] x [height].
 */
class Skin(
    val width: Int,
    val height: Int,
    val viewports: List<Viewport>,
    /** In declaration order, the order they're drawn in. */
    val images: List<SkinImage>,
    val backdrop: RbBmp?,
    val albumArt: AlbumArt?,
    val touch: List<TouchRegion>,
    /** Parse-time data for tags, by node. */
    val data: IdentityHashMap<Node, Any>,
    /** Tags Folkbox draws nothing for, with their lines. */
    val unsupported: List<Pair<Int, String>>,
    val uiFont: RbFont,
    val sysFont: RbFont,
    /** %Vi viewports by label, the unlabelled one under [UI_DEFAULT]: where a status bar skin puts menus. */
    val uiViewports: Map<String, Viewport> = emptyMap(),
    /** %we (true) or %wd (false) in the default viewport: whether the status bar shows on this WPS; null, neither. */
    val sbOnWps: Boolean? = null,
    /** %Lt: the status bar draws the list title, so the screens don't (sb_skin_has_title()). */
    val hasTitle: Boolean = false,
    /** %QT: the status bar draws the quick screen, so the screen doesn't (quickscreen_set_skinned()). */
    val drawsQuickScreen: Boolean = false,
    /** %pL, %pR or %pm: it shows the audio's level, so it's redrawn often while playing. */
    val usesPeaks: Boolean = false,
) {
    companion object {
        /** Rockbox VP_DEFAULT_LABEL_STRING. */
        const val UI_DEFAULT = "|"
    }
}

/** Where a theme's files are: Rockbox's /.rockbox, here filesDir/rockbox. */
/**
 * A Rockbox /.rockbox tree at [root]. Fonts not in it come from [fontPack] (Rockbox's font pack,
 * which the app carries in its assets), as a player has the pack installed.
 */
class RbFiles(val root: File, private val fontPack: ((String) -> ByteArray?)? = null) {
    /** A path as a theme writes it ("/.rockbox/wps/x.wps") to the file. */
    fun resolve(path: String): File {
        val p = path.trim()
        return find(root, if (p.startsWith("/.rockbox/", ignoreCase = true)) p.substring("/.rockbox/".length) else p)
    }

    /**
     * [path] under [dir], whatever the case of its names: themes are written for Rockbox's FAT
     * disks, and Android's storage tells "BG.bmp" from "bg.bmp". A name that isn't there stays as written.
     */
    fun find(dir: File, path: String): File = path.split('/').filter { it.isNotEmpty() }.fold(dir) { d, name ->
        File(d, name).takeIf { it.exists() }
            ?: File(d, d.list()?.firstOrNull { it.equals(name, ignoreCase = true) } ?: name)
    }

    fun font(name: String): RbFont? {
        val n = name.trim().substringAfterLast('/').let { if (it.endsWith(".fnt")) it else "$it.fnt" }
        val bytes = find(root, "fonts/$n").takeIf { it.isFile }?.readBytes() ?: fontPack?.invoke(n)
        return bytes?.let { RbFont.read(it) }
    }
}

class SkinError(val line: Int, message: String) : Exception(message)

/**
 * What a skin's theme says about its screen beyond the skin itself: the other names it goes by
 * (its package's, its .cfg's), which may carry a size, the areas its .cfg puts on the screen
 * (the "ui viewport" setting), and the sizes of its .cfg's backdrops, which Rockbox shows only
 * when they're the screen's.
 */
class SizeHints(
    val names: List<String> = emptyList(),
    val areas: List<IntArray> = emptyList(),
    val backdrops: List<Pair<Int, Int>> = emptyList(),
) {
    companion object {
        /** A "ui viewport" value's x, y, width and height, when all four are numbers. */
        fun uiArea(value: String?): IntArray? {
            val p = value?.split(',')?.take(4)?.map { it.trim().toIntOrNull() ?: return null } ?: return null
            return p.takeIf { it.size == 4 && it[0] >= 0 && it[1] >= 0 && it[2] > 0 && it[3] > 0 }?.toIntArray()
        }
    }
}

object SkinLoader {
    /** Rockbox's sysfont, from firmware/fonts. */
    const val SYSFONT = "08-Schumacher-Clean"


    /** A phone has no radio and Folkbox doesn't record: these are Rockbox's on a player without them. */
    val NO_HARDWARE = setOf(
        "tp", "tt", "tm", "ts", "ta", "tb", "tf", "tr", "tl", "th", "Ti", "Tn", "Tf", "Tc", "tx", "ty", "tz",
        "Rp", "Rr", "Rf", "Re", "Rb", "Rm", "Rs", "Rn", "Rh", "RS", "RP", "Rc", "Rt", "Rw", "Ri", "Rg",
    )

    /** Tags whose meaning Folkbox carries; any other draws nothing (and install lists it). */
    val SUPPORTED = setOf(
        "ac", "al", "aL", "ar", "aR", "ax", "if", "and", "or",
        "fb", "fc", "ff", "fk", "fm", "fn", "fp", "fs", "fv", "Fb", "Fc", "Ff", "Fk", "Fm", "Fn", "Fp", "Fs", "Fv",
        "d", "D", "xl", "xd", "x", "X", "bl", "bc", "bp", "bt", "bv", "bu",
        "cc", "cd", "ce", "cf", "cH", "ck", "cI", "cl", "cm", "cM", "cS", "cy", "cY", "cP", "cp", "ca", "cb", "cu", "cw",
        "ia", "ic", "id", "iA", "iG", "ig", "ik", "in", "it", "iv", "iy", "iC",
        "Ia", "Ic", "Id", "IA", "IG", "Ig", "Ik", "In", "It", "Iv", "Iy", "IC",
        "lh", "mh", "mr", "mm", "mp", "mv", "pb", "pv", "px", "pc", "pr", "pt", "Pt", "pp", "pP", "pe", "ps", "pS", "pE",
        "rp", "rr", "s", "t", "we", "wd", "Tp", "Tl", "T", "cs", "ss", "St", "Sx", "Sr", "Sp", "Ss",
        "V", "Vl", "Vi", "Vd", "Vf", "Vb", "Vs", "Vg", "Fl", "Cl", "Cd", "C", "xf", "rg", "vs", "vg", "vl",
        "pn", "pL", "pR", "pm", "Vp", "bs", "ra", "dr", "VB", "VI", "Lt", "Li", "wi", "Lb", "LT", "LI", "LN", "Lc", "LR", "LC",
        "QT", "Qt", "QR", "Qr", "QB", "Qb", "QL", "Ql",
        "ft",
    ) + NO_HARDWARE

    private val SIZE_IN_NAME = Regex("""\.(\d+)x(\d+)x\d+""")

    /**
     * Loads the skin at [file], or throws [SkinError] where Rockbox's
     * skin_data_load() would fail: a parse error, a viewport off the LCD,
     * an image or font that won't load.
     */
    fun load(
        file: File, files: RbFiles, uiFontName: String, fg: Int, bg: Int,
        englishToText: (String) -> String?,
        /** The parse, when it's done already (tests decode one made on the host). */
        parsed: SkinParser.Result? = null,
        /**
         * The LCD's size when it's known: a status bar skin takes its theme's screen (its .wps's),
         * as on the player, since it often has no backdrop or size in its name to give one.
         */
        lcd: Pair<Int, Int>? = null,
        /** The "backdrop" setting: what a skin without %X, or with %X(d), shows (skin_backdrop_show(-1)). */
        defaultBackdrop: String? = null,
        /** The iconset in use, for `%xl(…,__list_icons__,…)`. */
        listIcons: RbBmp? = null,
        /** For a skin that gives no size of its own. */
        hints: SizeHints = SizeHints(),
    ): Skin {
        val vps = when (val r = parsed ?: SkinParser.parse(file.readBytes())) {
            is SkinParser.Result.Error -> throw SkinError(r.line, r.message)
            is SkinParser.Result.Ok -> r.viewports
        }
        fun readBmp(name: String, line: Int): RbBmp {
            val f = bmpFile(file, files, name)
            if (!f.isFile) throw SkinError(line, "Couldn't load image: $name")
            return RbBmp.read(f.readBytes()) ?: throw SkinError(line, "Unsupported image: $name")
        }

        // The skin's own backdrop, which also gives the LCD size.
        val backdropName = backdropName(vps)
        val own = backdropName?.takeIf { it != "-" && it != "d" }?.let { readBmp(it, 0) }
        val (lw, lh) = lcd ?: lcdSize(file, files, vps, own?.let { it.width to it.height }, hints)
        // Without one (or with %X(d)), the "backdrop" setting's, when it fits the screen.
        val backdrop = own ?: if (backdropName == "-") null else defaultBackdrop?.trim()
            ?.takeIf { it.isNotEmpty() && it != "-" }?.let { files.resolve(it) }?.takeIf { it.isFile }
            ?.let { runCatching { RbBmp.read(it.readBytes()) }.getOrNull() }
            ?.takeIf { it.width == lw && it.height == lh }

        val sysFont = files.font(SYSFONT) ?: throw SkinError(0, "Couldn't load font: $SYSFONT")
        val uiFont = files.font(uiFontName) ?: sysFont

        val data = IdentityHashMap<Node, Any>()
        val viewports = ArrayList<Viewport>()
        val images = ArrayList<SkinImage>()
        val touch = ArrayList<TouchRegion>()
        val unsupported = ArrayList<Pair<Int, String>>()
        val fontNames = HashMap<Int, String>()
        var art: AlbumArt? = null
        var sbOnWps: Boolean? = null
        var hasTitle = false
        var drawsQuickScreen = false
        var usesPeaks = false
        lateinit var cur: Viewport

        fun findImage(label: String) = images.firstOrNull { it.label == label }
        fun pct(p: Param, of: Int) = if (p.kind == Param.PERCENT) p.num * of / 1000 else p.num

        fun bar(n: Node): Bar {
            val vp = cur
            val type = n.tag!!
            if (n.params.isEmpty())
                return Bar(type, 0, -1, vp.width, sysFont.height - 2, null, null, null,
                    false, false, false, false, true)
            val p = n.params
            fun bad(): Nothing = throw SkinError(n.line, "Invalid parameter in %$type")
            val x = if (!p[0].isDefault) pct(p[0], vp.width).also { if (it < 0 || it >= vp.width) bad() } else 0
            var y = if (p.size > 1 && !p[1].isDefault) pct(p[1], vp.height).also { if (it < 0 || it >= vp.height) bad() } else -1
            val w = if (p.size > 2 && !p[2].isDefault) pct(p[2], vp.width).also { if (it <= 0 || x + it > vp.width) bad() } else vp.width - x
            var h = if (p.size > 3 && !p[3].isDefault) pct(p[3], vp.height).also {
                val max = if (y > 0) y + it else it
                if (it <= 0 || max > vp.height) bad()
            } else -1
            var horizontal = w > (if (h < 0) (if (vp.fontId > 1) 0 else uiFont.height) else h)
            var invert = false; var nofill = false; var noborder = false; var nobar = false
            var image: String? = null; var slider: SkinImage? = null; var bd: SkinImage? = null
            var notouch = false
            var i = 4
            if (p.size > 4 && p[4].isDefault) i++
            while (i < p.size) {
                val text = p[i].str ?: ""
                when (text.lowercase()) {
                    "invert" -> invert = true
                    "nofill" -> nofill = true
                    "noborder" -> noborder = true
                    "nobar" -> nobar = true
                    "hold" -> if (i + 1 < p.size && (p[i + 1].kind == Param.INTEGER || p[i + 1].str?.firstOrNull()?.isDigit() == true)) i++
                    "slider" -> { if (++i >= p.size) bad(); slider = findImage(p[i].str ?: "") }
                    "image" -> { if (++i >= p.size) bad(); image = p[i].str }
                    "backdrop" -> { if (++i >= p.size) bad(); bd = findImage(p[i].str ?: "") }
                    "vertical" -> { horizontal = false; if (p.size <= 3 || p[3].isDefault) h = vp.height - y }
                    "horizontal" -> horizontal = true
                    "notouch" -> notouch = true
                    "touchlabel", "setting", "soffset" -> i++
                    else -> if (i == 4) image = text
                }
                i++
            }
            if (image != null && noborder) bad()
            val img = image?.let { name ->
                findImage(name) ?: SkinImage(name, readBmp(name, n.line), 0, 0, 1).also { images += it }
            }
            val b = Bar(type, x, y, w, h, img, slider, bd, invert, nofill, noborder, nobar, horizontal)
            if (!notouch && (type == "pb" || type == "pv")) {
                val bh = if (h < 0) uiFont.height else h
                touch += TouchRegion(vp, x.coerceAtLeast(0), y.coerceAtLeast(0), w, bh,
                    (w * 5 / 100).coerceAtMost(10), (bh * 5 / 100).coerceAtMost(10),
                    if (type == "pv") "volume" else "progressbar", "press", false, false, b, null, null)
            }
            return b
        }

        fun tag(n: Node) {
            val t = n.tag ?: return
            if (t !in SUPPORTED) { unsupported += n.line to t; return }
            if (t == "pL" || t == "pR" || t == "pm") usesPeaks = true
            val p = n.params
            when (t) {
                // Only when the skin starts in the default viewport (skin_parser.c parse_statusbar_tags()).
                "we", "wd" -> if (viewports.first().isDefault) sbOnWps = t == "we"
                "Lt" -> hasTitle = true
                "QT" -> drawsQuickScreen = true
                // parse_listitemviewport(), parse_listitem().
                "Lb" -> data[n] = ListCfg(p[0].str ?: "", if (p.size > 1 && !p[1].isDefault) p[1].num else -1,
                    if (p.size > 2 && !p[2].isDefault) p[2].num else -1, p.size > 3 && p[3].str == "tile")
                "LT", "LI" -> data[n] = if (p.isEmpty()) ListItemRef(0, false)
                    else ListItemRef(p[0].num, p.size < 2 || !p[1].str.equals("nowrap", ignoreCase = true))
                "xl", "x" -> {
                    val label = p[0].str ?: ""
                    if (findImage(label) != null) throw SkinError(n.line, "Image label used twice: $label")
                    var x = 0; var y = 0; var sub = 1
                    if (p.size == 3) sub = p[2].num
                    else if (p.size > 3) {
                        x = pct(p[2], cur.width); y = pct(p[3], cur.height)
                        if (p.size == 5) sub = p[4].num
                    }
                    val name = p[1].str ?: ""
                    // parse_image_load(): __list_icons__ is the iconset, one subimage per themable icon.
                    val img = if (name == "__list_icons__")
                        SkinImage(label, listIcons ?: throw SkinError(n.line, "Couldn't load image: $name"), x, y, Icons.COUNT, listIcons = true)
                    else SkinImage(label, readBmp(name, n.line), x, y, sub.coerceAtLeast(1))
                    images += img
                    if (t == "x") data[n] = img
                }
                "xd" -> {
                    var label = p[0].str ?: ""
                    var sub = 0
                    var letter: Char? = null
                    if (p.size == 1 && label.length <= 2 && label.length == 2) { letter = label[1]; label = label.substring(0, 1) }
                    val img = findImage(label) ?: throw SkinError(n.line, "Unknown image: $label")
                    var token: Node? = null
                    var offset = 0
                    if (p.size > 1) {
                        if (p[1].kind == Param.CODE) token = p[1].code?.firstOrNull()
                        else if (p[1].kind == Param.INTEGER) sub = p[1].num - 1
                        if (p.size > 2) offset = p[2].num
                    } else if (letter != null) {
                        sub = when (letter) { in 'a'..'z' -> letter - 'a'; in 'A'..'Z' -> letter - 'A' + 26; else -> -1 }
                        if (sub < 0) sub = 0
                        if (sub >= img.subimages) throw SkinError(n.line, "Invalid subimage: ${p[0].str}")
                    }
                    data[n] = ImageDisplay(img, sub, token, offset)
                }
                "Fl" -> {
                    val id = p[0].num
                    val name = p[1].str ?: ""
                    if (id < 2 || !name.contains(".fnt")) throw SkinError(n.line, "Invalid font: $name")
                    fontNames[id] = name
                }
                "pb" -> data[n] = bar(n)
                "pv", "bl", "pL", "pR", "pP" -> if (p.isNotEmpty()) data[n] = bar(n)
                "Cl" -> {
                    val x = pct(p[0], cur.width); val y = pct(p[1], cur.height)
                    val w = pct(p[2], cur.width).coerceAtLeast(0); val h = pct(p[3], cur.height).coerceAtLeast(0)
                    val xa = p.getOrNull(4)?.takeIf { !it.isDefault }?.str?.firstOrNull()?.lowercaseChar() ?: 'c'
                    val ya = p.getOrNull(5)?.takeIf { !it.isDefault }?.str?.firstOrNull()?.lowercaseChar() ?: 'c'
                    art = AlbumArt(x, y, w, h, xa, ya)
                }
                "Vf", "Vb" -> {
                    val c = if (p.isEmpty() || p[0].isDefault) (if (t == "Vf") fg else bg)
                    else parseColour(p[0].str) ?: throw SkinError(n.line, "Invalid colour: ${p[0].str}")
                    data[n] = c
                    if (n.line == cur.node.line) { if (t == "Vf") cur.baseFg = c else cur.baseBg = c }
                }
                "Vs" -> {
                    val mode = p[0].str?.lowercase()
                    data[n] = when (mode) {
                        "invert" -> LineStyle(LineStyle.INVERT)
                        "color", "colour" -> LineStyle(LineStyle.COLORED or LineStyle.DEFAULT,
                            textColor = p.getOrNull(1)?.let { parseColour(it.str ?: it.num.toString()) }
                                ?: throw SkinError(n.line, "Invalid colour in %Vs"))
                        "gradient" -> LineStyle(LineStyle.GRADIENT,
                            nlines = p.getOrNull(1)?.let { it.str?.toIntOrNull() ?: it.num } ?: 1)
                        "clear" -> LineStyle(LineStyle.DEFAULT)
                        else -> throw SkinError(n.line, "Invalid text style: ${p[0].str}")
                    }
                }
                "dr" -> {
                    // parse_drawrectangle(): the viewport's colour as it stands here, or the given ones.
                    val x = pct(p[0], cur.width); val y = pct(p[1], cur.height)
                    val w = p.getOrNull(2)?.takeIf { !it.isDefault }?.let { pct(it, cur.width) } ?: (cur.width - x)
                    val h = p.getOrNull(3)?.takeIf { !it.isDefault }?.let { pct(it, cur.height) } ?: (cur.height - y)
                    fun colour(q: Param?) = q?.let { parseColour(it.str ?: it.num.toString()) ?: throw SkinError(n.line, "Invalid colour in %dr") }
                    val s = colour(p.getOrNull(4)) ?: cur.baseFg
                    data[n] = DrawRect(x, y, w, h, s, colour(p.getOrNull(5)) ?: s)
                }
                "Vg" -> {
                    val s = parseColour(p[0].str); val e = parseColour(p.getOrNull(1)?.str)
                    if (s == null || e == null) throw SkinError(n.line, "Invalid colour in %Vg")
                    data[n] = Gradient(s, e, p.getOrNull(2)?.let { parseColour(it.str) } ?: cur.baseFg)
                }
                // Read once, as the skin loads; nothing there leaves no data.
                "ft" -> fileText(files, p)?.let { data[n] = if (n.type == Node.CONDITIONAL) it.first.take(1) else it.second }
                "Sx" -> data[n] = englishToText(p[0].str ?: "") ?: (p[0].str ?: "")
                "if" -> data[n] = LogicalIf(p[0].code!!.first(), p[1].str ?: "", p[2], p.getOrNull(3)?.num)
                "T" -> {
                    var k = 0
                    if (p[0].kind == Param.STRING) { k = 1; if (p.size < 6) throw SkinError(n.line, "Invalid touch region") }
                    val vp = cur
                    fun coord(q: Param, of: Int, dflt: Int) = when {
                        q.isDefault -> dflt
                        q.kind == Param.PERCENT -> q.num * of / 1000
                        else -> q.num
                    }
                    val x = coord(p[k], vp.width, 0)
                    // Rockbox takes a percentage y of the viewport's width (sic).
                    val y = coord(p[k + 1], vp.width, 0)
                    val w = coord(p[k + 2], vp.width, vp.width)
                    val h = coord(p[k + 3], vp.height, vp.height)
                    var q = k + 4
                    var action = p.getOrNull(q++)?.str ?: throw SkinError(n.line, "Invalid touch region")
                    var press = "press"; var reverse = false; var locked = false
                    // Rockbox before 3.8 put these as a prefix (&action is now "action, repeat_press");
                    // themes made for it are still about.
                    while (action.length > 1 && action[0] in "&*!^") {
                        when (action[0]) { '&' -> press = "repeat_press"; '*' -> press = "long_press"
                            '!' -> reverse = true; else -> locked = true }
                        action = action.substring(1)
                    }
                    // An action Folkbox hasn't (the radio's) leaves the region doing nothing, where Rockbox
                    // refuses the skin: themes for players without a touchscreen carry them unused.
                    if (action !in TOUCH_ACTIONS) {
                        if (action !in RADIO_ACTIONS) unsupported += n.line to "T:$action"
                        action = "none"
                    }
                    var setting: String? = null; var value: String? = null
                    if (action.startsWith("setting_")) {
                        setting = p.getOrNull(q++)?.str ?: throw SkinError(n.line, "Touch region needs a setting")
                        if (action == "setting_set") value = p.getOrNull(q++)?.let { it.str ?: it.num.toString() }
                    }
                    while (q < p.size) when (p[q++].str) {
                        "allow_while_locked" -> locked = true
                        "reverse_bar" -> reverse = true
                        "repeat_press" -> press = "repeat_press"
                        "long_press" -> press = "long_press"
                    }
                    touch += TouchRegion(vp, x, y, w, h, 0, 0, action, press, reverse, locked, null, setting, value,
                        if (k == 1) p[0].str else null)
                }
            }
        }

        fun visit(list: List<Node>) {
            for (n in list) {
                when (n.type) {
                    Node.TAG -> tag(n)
                    Node.CONDITIONAL -> {
                        if (n.tag != null && n.tag !in SUPPORTED) unsupported += n.line to n.tag
                        if (n.tag == "if" || n.tag == "ft") tag(n)
                    }
                }
                for (q in n.params) q.code?.let { visit(it) }
                for (c in n.children) visit(c)
            }
        }

        for (v in vps) {
            val vp = viewport(v, lw, lh)
            vp.baseFg = fg; vp.baseBg = bg
            viewports += vp
            cur = vp
            for (c in v.children) visit(c)
        }

        // skin_load_fonts().
        val fonts = HashMap<Int, RbFont>()
        for (vp in viewports) {
            vp.font = when {
                vp.fontId == 1 -> uiFont
                vp.fontId <= 0 -> sysFont
                else -> fonts.getOrPut(vp.fontId) {
                    val name = fontNames[vp.fontId] ?: throw SkinError(vp.node.line, "Font ${vp.fontId} not loaded with %Fl")
                    files.font(name) ?: throw SkinError(vp.node.line, "Couldn't load font: $name")
                }
            }
        }
        val ui = viewports.filter { it.neverVisible }.associateBy { it.label ?: Skin.UI_DEFAULT }
        return Skin(lw, lh, viewports, images, backdrop, art, touch, data, unsupported, uiFont, sysFont, ui, sbOnWps, hasTitle, drawsQuickScreen, usesPeaks)
    }

    /**
     * parse_filetext(): the line of a file under /.rockbox that %ft(file[,line or start of line]) names,
     * whole and without what was searched for. Null where Rockbox drops the tag: no file, no such line.
     */
    private fun fileText(files: RbFiles, p: List<Param>): Pair<String, String>? {
        val f = files.find(files.root, p[0].str?.trimStart('/') ?: return null)
        // Themes are strangers' files: nothing outside the folder is read.
        if (!f.isFile || !f.canonicalPath.startsWith(files.root.canonicalPath + File.separator)) return null
        val search = p.getOrNull(1)?.str
        val number = if (search == null) p.getOrNull(1)?.num ?: 0 else 0
        if (number !in 0..FT_LAST_LINE) return null
        val line = f.bufferedReader().useLines { lines ->
            val first = lines.take(FT_LAST_LINE + 1)
            if (search == null) first.elementAtOrNull(number)
            else first.map { it.removePrefix("\uFEFF") }.firstOrNull { it.startsWith(search, ignoreCase = true) }
        }?.removePrefix("\uFEFF")?.take(FT_LINE_CHARS) ?: return null
        return line to line.drop(search?.length ?: 0)
    }

    private const val FT_LAST_LINE = 0x3FF
    private const val FT_LINE_CHARS = 259

    // The radio's, which Rockbox only knows on a player with one.
    private val RADIO_ACTIONS = setOf("mode", "record", "presets")

    val TOUCH_ACTIONS = setOf("none", "lock", "prev", "next", "hotkey", "select", "menu", "cancel", "contextmenu",
        "quickscreen", "resumeplayback", "voldown", "volup", "mute", "setting_inc", "setting_dec", "setting_set",
        "rwd", "ffwd", "wps_prev", "wps_next", "browse", "play", "stop", "shuffle", "repmode", "pitch", "trackinfo",
        "playlist", "listbookmarks", "createbookmark", "progressbar", "volume")

    /** convert_viewport(). */
    private fun viewport(n: Node, lw: Int, lh: Int): Viewport {
        if (n.params.isEmpty())
            return Viewport(n, null, true, false, false, 0, 0, lw, lh, 1)
        var k = 0
        var label: String? = null
        var never = false
        var hideable = false
        if (n.params.size == 6) {
            label = n.params[0].takeUnless { it.isDefault }?.str
            if (n.tag == "Vi") never = true else hideable = true
            k = 1
        }
        val p = n.params
        var x = 0; var y = 0
        if (!p[k].isDefault) x = if (p[k].num < 0) p[k].num + lw else if (p[k].kind == Param.PERCENT) p[k].num * lw / 1000 else p[k].num
        if (!p[k + 1].isDefault) y = if (p[k + 1].num < 0) p[k + 1].num + lh else if (p[k + 1].kind == Param.PERCENT) p[k + 1].num * lh / 1000 else p[k + 1].num
        val w = if (!p[k + 2].isDefault) {
            if (p[k + 2].num < 0) p[k + 2].num + lw - x else if (p[k + 2].kind == Param.PERCENT) p[k + 2].num * lw / 1000 else p[k + 2].num
        } else lw - x
        val h = if (!p[k + 3].isDefault) {
            if (p[k + 3].num < 0) p[k + 3].num + lh - y else if (p[k + 3].kind == Param.PERCENT) p[k + 3].num * lh / 1000 else p[k + 3].num
        } else lh - y
        val font = if (!p[k + 4].isDefault) p[k + 4].num else 1
        if (x < 0 || x >= lw || w + x > lw || y < 0 || y >= lh || h + y > lh)
            throw SkinError(n.line, "Viewport ($x,$y,$w,$h) is off the ${lw}x$lh screen")
        return Viewport(n, label, false, never, hideable, x, y, w, h, font)
    }

    /** An image a skin names: a path, or a name in the folder named after the skin. */
    private fun bmpFile(skin: File, files: RbFiles, name: String) =
        if (name.startsWith("/")) files.resolve(name) else files.find(skin.parentFile!!, "${skin.name.substringBeforeLast('.')}/$name")

    private fun backdropName(vps: List<Node>): String? {
        var name: String? = null
        walk(vps) { n -> if (n.tag == "X" && n.params.isNotEmpty() && !n.params[0].isDefault) name = n.params[0].str }
        return name
    }

    /**
     * The LCD a skin is drawn for: its own backdrop's size, else the size in its file name, else
     * its theme's backdrop's, if the viewports fit it (images may hang over the edge), else one in
     * its theme's names that holds what the skin draws in place, else the smallest Rockbox
     * screen that holds it.
     */
    private fun lcdSize(file: File, files: RbFiles, vps: List<Node>, backdrop: Pair<Int, Int>?, hints: SizeHints): Pair<Int, Int> {
        backdrop?.let { return it }
        SIZE_IN_NAME.find(file.name)?.let { return it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        if (hints.backdrops.isNotEmpty()) {
            val (vw, vh) = extent(vps, hints.areas) { null }
            hints.backdrops.firstOrNull { it.first >= vw && it.second >= vh }?.let { return it }
        }
        val (w, h) = extent(vps, hints.areas) { name ->
            runCatching { bmpFile(file, files, name).inputStream().use { RbBmp.size(it.readNBytes(26)) } }.getOrNull()
        }
        return hints.names.firstNotNullOfOrNull { screenIn(it) }?.takeIf { it.first >= w && it.second >= h }
            ?: RockboxScreens.holding(w, h)
    }

    /** A Rockbox screen size in a name ("Snappy-Touch-480x800", "cabbiev2.320x240x16"). */
    private fun screenIn(name: String): Pair<Int, Int>? = SIZE_TOKEN.findAll(name)
        .map { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        .firstOrNull { (w, h) -> RockboxScreens.all.any { it.w == w && it.h == h } }

    private val SIZE_TOKEN = Regex("""(?<!\d)(\d{2,4})x(\d{2,4})(?!\d)""")

    /** The LCD size [load] would give [file] (a .wps), without loading its images; null if it doesn't parse. */
    fun size(file: File, files: RbFiles, hints: SizeHints = SizeHints()): Pair<Int, Int>? {
        val r = runCatching { SkinParser.parse(file.readBytes()) }.getOrNull() as? SkinParser.Result.Ok ?: return null
        val name = backdropName(r.viewports)?.takeIf { it != "-" && it != "d" }
        val backdrop = name?.let { bmpFile(file, files, it) }?.takeIf { it.isFile }?.let { runCatching { RbBmp.read(it.readBytes()) }.getOrNull() }?.let { it.width to it.height }
        return lcdSize(file, files, r.viewports, backdrop, hints)
    }

    /**
     * What a skin draws in place reaches to: its viewports, its %x images (in viewports placed
     * from the top left), and [areas].
     */
    private fun extent(vps: List<Node>, areas: List<IntArray>, imageSize: (String) -> Pair<Int, Int>?): Pair<Int, Int> {
        var w = 1; var h = 1
        fun reach(x: Int, y: Int) { w = maxOf(w, x); h = maxOf(h, y) }
        for (v in vps) {
            var origin: Pair<Int, Int>? = 0 to 0
            if (v.params.size >= 5) {
                val k = if (v.params.size == 6) 1 else 0
                val p = v.params
                fun pos(q: Param) = if (q.isDefault || q.kind != Param.INTEGER || q.num < 0) 0 else q.num
                fun at(q: Param) = if (q.isDefault) 0 else if (q.kind != Param.INTEGER || q.num < 0) null else q.num
                reach(pos(p[k]) + pos(p[k + 2]), pos(p[k + 1]) + pos(p[k + 3]))
                origin = at(p[k])?.let { x -> at(p[k + 1])?.let { y -> x to y } }
            }
            val (ox, oy) = origin ?: continue
            walk(v.children.flatten()) { n ->
                val p = n.params
                if (n.tag == "x" && p.size >= 4 && p[2].kind == Param.INTEGER && p[3].kind == Param.INTEGER &&
                    p[2].num >= 0 && p[3].num >= 0)
                    p[1].str?.let(imageSize)?.let { (iw, ih) -> reach(ox + p[2].num + iw, oy + p[3].num + ih) }
            }
        }
        for (a in areas) reach(a[0] + a[2], a[1] + a[3])
        return w to h
    }

    private fun walk(list: List<Node>, f: (Node) -> Unit) {
        for (n in list) {
            f(n)
            for (q in n.params) q.code?.let { walk(it, f) }
            for (c in n.children) walk(c, f)
        }
    }

    /** Rockbox parse_color() (hex_to_rgb()): six hex digits; anything after them is ignored, as there. */
    fun parseColour(s: String?): Int? {
        val t = s?.trim()?.removePrefix("#") ?: return null
        if (t.length < 6 || !t.take(6).all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        return t.take(6).toInt(16)
    }
}
