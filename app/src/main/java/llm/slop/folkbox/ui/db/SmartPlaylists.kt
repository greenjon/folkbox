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
package llm.slop.folkbox.ui.db

/**
 * Smart playlists: rules written as ordinary Rockbox tagnavi entries in the `custom` menu of
 * tagnavi_custom.config, inside a block Folkbox owns. Lines outside the block are left alone.
 * See docs/smart-playlists-plan.md.
 */
object SmartPlaylists {
    const val FILE = "tagnavi_custom.config"
    const val BEGIN = "# >>> Folkbox smart playlists"
    const val END = "# <<< Folkbox smart playlists"
    private const val FMT = "fmt_folkbox_"
    private const val MENU = "custom"
    private const val MENU_TITLE = "Custom menu"

    /** Bumped when Folkbox writes the file, so the database menus are read again. */
    @Volatile var revision = 0

    enum class Kind { TEXT, NUMBER, STARS }

    enum class Field(val tag: String, val kind: Kind) {
        TITLE("title", Kind.TEXT), ARTIST("artist", Kind.TEXT), ALBUM_ARTIST("albumartist", Kind.TEXT),
        ALBUM("album", Kind.TEXT), GENRE("genre", Kind.TEXT), COMPOSER("composer", Kind.TEXT),
        PATH("filename", Kind.TEXT),
        RATING("rating", Kind.STARS), PLAYCOUNT("playcount", Kind.NUMBER), AUTOSCORE("autoscore", Kind.NUMBER),
        YEAR("year", Kind.NUMBER), LENGTH("lm", Kind.NUMBER), BITRATE("bitrate", Kind.NUMBER),
        AGE("entryage", Kind.NUMBER);

        val numeric: Boolean get() = kind != Kind.TEXT
        val ops: List<Op> get() = Op.entries.filter { if (numeric) it.number else it.text }
    }

    enum class Op(val sym: String, val text: Boolean, val number: Boolean) {
        IS("=", true, true), IS_NOT("!=", true, true),
        CONTAINS("~", true, false), NOT_CONTAINS("!~", true, false),
        STARTS("^", true, false), ENDS("$", true, false), ONE_OF("@", true, false),
        MORE(">", false, true), AT_LEAST(">=", false, true), LESS("<", false, true), AT_MOST("<=", false, true),
    }

    /**
     * A sort key in front of the line (zero-padded, then stripped), or none. RANDOM is written
     * as Rockbox's Shuffle Songs entry (`~>`), which plays what it matches shuffled.
     */
    enum class Order(val tag: String?, val width: Int, val inverse: Boolean) {
        ARTIST(null, 0, false),
        RATING("rating", 2, true),
        MOST_PLAYED("playcount", 5, true),
        LEAST_PLAYED("playcount", 5, false),
        RECENT("lastplayed", 8, true),
        LEAST_RECENT("lastplayed", 8, false),
        SCORE("autoscore", 3, true),
        NEWEST("year", 4, true),
        OLDEST("year", 4, false),
        ADDED("commitid", 6, true),
        RANDOM(null, 0, false),
    }

    data class Rule(val field: Field, val op: Op, val value: String) {
        /** What's written: stars become Rockbox's 0-10, quotes go (tagnavi can't escape them). */
        fun written(): String {
            val v = value.replace("\"", "").trim()
            return if (field.kind == Kind.STARS) ((v.toIntOrNull() ?: 0) * 2).toString() else v
        }
        val usable: Boolean get() = written().isNotEmpty() && (!this.field.numeric || value.trim().toLongOrNull() != null)
    }

    data class Playlist(
        val name: String,
        val rules: List<Rule> = emptyList(),
        val any: Boolean = false,
        val order: Order = Order.ARTIST,
        val limit: Int = 0,
    )

    fun cleanName(s: String) = s.replace("\"", "").trim()

    // ---- Writing ---------------------------------------------------------

    /** The block for [lists], markers included; "" for none. [title] is the custom menu's title. */
    fun block(lists: List<Playlist>, title: String = MENU_TITLE): String {
        if (lists.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append(BEGIN).append(": written by Folkbox. Edit these in Folkbox; changes made here are lost.\n")
        lists.forEachIndexed { i, p -> sb.append(format(p, "$FMT${i + 1}")).append('\n') }
        sb.append("%menu_start \"").append(MENU).append("\" \"").append(title).append("\"\n")
        lists.forEachIndexed { i, p -> sb.append(entry(p, "$FMT${i + 1}")).append('\n') }
        sb.append(END).append('\n')
        return sb.toString()
    }

    private fun format(p: Playlist, name: String): String {
        val o = p.order
        val sb = StringBuilder("%format \"$name\" ")
        if (o.tag == null) sb.append("\"%s - %s\" canonicalartist title")
        else sb.append("\"%0${o.width}d%s - %s\" ${o.tag} canonicalartist title")
        if (o.inverse) sb.append(" %sort = \"inverse\"")
        if (p.limit > 0) sb.append(" %limit = \"${p.limit}\"")
        if (o.tag != null) sb.append(" %strip = \"${o.width}\"")
        return sb.toString()
    }

    private fun entry(p: Playlist, fmt: String): String {
        val rules = p.rules.filter { it.usable }
        val arrow = if (p.order == Order.RANDOM) "~>" else "->"
        val sb = StringBuilder("\"${cleanName(p.name)}\" $arrow title = \"$fmt\"")
        if (rules.isNotEmpty()) {
            sb.append(" ? ")
            sb.append(rules.joinToString(if (p.any) " | " else " & ") { "${it.field.tag} ${it.op.sym} \"${it.written()}\"" })
        }
        return sb.toString()
    }

    /** [file] (null: there is none) with Folkbox's block replaced by one for [lists]. */
    fun replaceBlock(file: String?, lists: List<Playlist>): String {
        val (before, after) = split(file.orEmpty())
        val outside = before + after
        val title = Regex("""^\s*%menu_start\s+"custom"\s+"([^"]*)"""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
            .find(outside)?.groupValues?.get(1) ?: MENU_TITLE
        val block = block(lists, title)
        if (block.isEmpty()) return outside
        val head = if (outside.isEmpty() || outside.endsWith("\n")) outside else "$outside\n"
        return head + block
    }

    /** The text before and after the block (the whole text and "" when there is none). */
    private fun split(text: String): Pair<String, String> {
        val lines = text.split('\n')
        val b = lines.indexOfFirst { it.trimEnd('\r').startsWith(BEGIN) }
        if (b < 0) return text to ""
        val e = lines.drop(b).indexOfFirst { it.trimEnd('\r').startsWith(END) }.let { if (it < 0) lines.size - 1 else b + it }
        val before = lines.take(b).joinToString("\n").let { if (b > 0) "$it\n" else "" }
        val after = lines.drop(e + 1).joinToString("\n")
        return before to after
    }

    // ---- Reading ---------------------------------------------------------

    /** The block's text inside [file], or "" if there is none. */
    fun blockOf(file: String?): String {
        val text = file ?: return ""
        val (before, after) = split(text)
        return text.substring(before.length, text.length - after.length)
    }

    /** The smart playlists in [file]'s block, in order. */
    fun read(file: String?): List<Playlist> {
        val block = blockOf(file)
        if (block.isEmpty()) return emptyList()
        val navi = TagNavi.parse(block) { null }
        val menu = navi.menu(MENU) ?: return emptyList()
        return menu.entries.filterIsInstance<TagNavi.Entry.Chain>().mapNotNull { e ->
            val step = e.steps.singleOrNull() ?: return@mapNotNull null
            val fmt = step.fmt?.let { navi.formats[it]?.firstOrNull() }
            val groups = step.cond?.groups.orEmpty()
            val rules = groups.flatten().mapNotNull { c ->
                val f = Field.entries.firstOrNull { it.tag == c.tag } ?: return@mapNotNull null
                val op = f.ops.firstOrNull { it.sym == c.op || (it == Op.IS && c.op == "==") } ?: return@mapNotNull null
                val v = if (f.kind == Kind.STARS) ((c.value.toIntOrNull() ?: 0) / 2).toString() else c.value
                Rule(f, op, v)
            }
            val order = if (e.shuffle) Order.RANDOM else fmt?.let { f ->
                val key = f.tags.firstOrNull().takeIf { f.strip > 0 }
                Order.entries.firstOrNull { it.tag == key && (key == null || it.inverse == f.inverse) }
            } ?: Order.ARTIST
            Playlist(e.label, rules, any = groups.size > 1, order = order, limit = fmt?.limit ?: 0)
        }
    }

    // ---- Running ---------------------------------------------------------

    /** The tracks of [p], in its order, as Rockbox's database would list them. */
    fun tracks(p: Playlist, tracks: List<Track>, commits: Int, stats: (String) -> Stats = { TagDb.statsOf(it) },
               random: kotlin.random.Random = kotlin.random.Random): List<Track> {
        // Random: [limit] tracks picked at random from everything that matches.
        if (p.order == Order.RANDOM) {
            val all = tracks(p.copy(order = Order.ARTIST, limit = 0), tracks, commits, stats).shuffled(random)
            return if (p.limit > 0) all.take(p.limit) else all
        }
        val navi = TagNavi.parse(block(listOf(p))) { null }
        val entry = navi.menu(MENU)?.entries?.firstOrNull() as? TagNavi.Entry.Chain ?: return emptyList()
        val q = Query(navi, tracks, commits, null, stats)
        return q.allTracks(Level(entry, 0, emptyList(), emptyMap(), p.name))
    }
}
