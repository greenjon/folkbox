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

    /** Rockbox's limit on one entry's clauses, each `|` included (TAGCACHE_MAX_CLAUSES in tagcache.h). */
    const val MAX_CLAUSES = 32
    /** Rockbox reads tagnavi lines into a 1024-byte buffer (tagtree.c, tagtree_load): a longer line ends the file. */
    const val MAX_LINE = 1023
    /** A menu entry's name (MENUENTRY_MAX_NAME 64) and a clause's value (SEARCHSTR_SIZE 256), less the NUL. */
    const val MAX_NAME = 63
    const val MAX_VALUE = 255
    /** Rockbox keeps 32 %formats (TAGMENU_MAX_FMTS); its stock tagnavi.config uses 11, and each list needs one. */
    const val MAX_LISTS = 21

    /** What stops [p] being written as Rockbox would read it, or null if nothing does. */
    sealed interface Problem {
        data class TooManyClauses(val count: Int) : Problem
        data class LineTooLong(val length: Int) : Problem
        data object ValueTooLong : Problem
    }

    fun problem(p: Playlist): Problem? {
        val clauses = p.clauseCount()
        if (clauses > MAX_CLAUSES) return Problem.TooManyClauses(clauses)
        if ((p.include.flatten() + p.exclude).any { it.usable && it.written().toByteArray().size > MAX_VALUE }) return Problem.ValueTooLong
        val longest = entry(p, "${FMT}${MAX_LISTS}").lines().maxOf { it.toByteArray().size }
        if (longest > MAX_LINE) return Problem.LineTooLong(longest)
        return null
    }

    /** [s] cut to Rockbox's [MAX_NAME] bytes (UTF-8), without splitting a character. */
    fun fitName(s: String): String {
        var out = s
        while (out.toByteArray().size > MAX_NAME) out = out.dropLast(1)
        return out
    }

    enum class Kind { TEXT, NUMBER, STARS, TIME }

    /** [legacy] fields are read back from older files but not offered for new rules. */
    enum class Field(val tag: String, val kind: Kind, val legacy: Boolean = false) {
        TITLE("title", Kind.TEXT), ARTIST("artist", Kind.TEXT), ALBUM_ARTIST("albumartist", Kind.TEXT),
        ALBUM("album", Kind.TEXT), GENRE("genre", Kind.TEXT), COMPOSER("composer", Kind.TEXT),
        COMMENT("comment", Kind.TEXT), GROUPING("grouping", Kind.TEXT),
        PATH("filename", Kind.TEXT),
        RATING("rating", Kind.STARS), PLAYCOUNT("playcount", Kind.NUMBER), AUTOSCORE("autoscore", Kind.NUMBER),
        YEAR("year", Kind.NUMBER), LENGTH("length", Kind.TIME), BITRATE("bitrate", Kind.NUMBER),
        AGE("entryage", Kind.NUMBER),
        /** Whole minutes (`lm`): what Folkbox wrote before lengths took seconds. */
        LENGTH_MIN("lm", Kind.NUMBER, legacy = true);

        val numeric: Boolean get() = kind != Kind.TEXT
        val ops: List<Op> get() = Op.entries.filter { if (numeric) it.number else it.text }

        companion object {
            val offered: List<Field> get() = entries.filter { !it.legacy }
        }
    }

    enum class Op(val sym: String, val text: Boolean, val number: Boolean) {
        IS("=", true, true), IS_NOT("!=", true, true),
        CONTAINS("~", true, false), NOT_CONTAINS("!~", true, false),
        STARTS("^", true, false), NOT_STARTS("!^", true, false),
        ENDS("$", true, false), NOT_ENDS("!$", true, false),
        ONE_OF("@", true, false), NOT_ONE_OF("!@", true, false),
        MORE(">", false, true), AT_LEAST(">=", false, true), LESS("<", false, true), AT_MOST("<=", false, true);

        /** The operator that matches exactly what this one doesn't: how an exclude rule is written. */
        val negated: Op get() = when (this) {
            IS -> IS_NOT; IS_NOT -> IS
            CONTAINS -> NOT_CONTAINS; NOT_CONTAINS -> CONTAINS
            STARTS -> NOT_STARTS; NOT_STARTS -> STARTS
            ENDS -> NOT_ENDS; NOT_ENDS -> ENDS
            ONE_OF -> NOT_ONE_OF; NOT_ONE_OF -> ONE_OF
            MORE -> AT_MOST; AT_MOST -> MORE
            AT_LEAST -> LESS; LESS -> AT_LEAST
        }
    }

    /**
     * What a playlist is sorted by. A number is zero-padded in front of the line, sorted, then
     * stripped (the stock "Recently played tracks" trick); text is the line's first field.
     * Descending is `%sort = "inverse"`. RANDOM is written as Rockbox's Shuffle Songs entry (`~>`).
     */
    enum class Sort(val tag: String?, val width: Int) {
        ARTIST("canonicalartist", 0), ALBUM_ARTIST("albumartist", 0), ALBUM("album", 0), TITLE("title", 0),
        GENRE("genre", 0), COMPOSER("composer", 0),
        YEAR("year", 4), LENGTH("length", 8), RATING("rating", 2), PLAYCOUNT("playcount", 5), AUTOSCORE("autoscore", 3),
        LAST_PLAYED("lastplayed", 8), ADDED("commitid", 6),
        RANDOM(null, 0);

        val numeric: Boolean get() = width > 0
    }

    data class Rule(val field: Field, val op: Op, val value: String) {
        /**
         * What's written with [op]: m:ss becomes milliseconds, quotes go (tagnavi can't escape them), and stars
         * become Rockbox's 0-10 so that a rating counts as the stars Folkbox shows for it, (rating + 1) / 2:
         * "at least 4 stars" takes in 7 as well as 8. "Is" and "is not" stay exact (2 per star).
         */
        fun written(op: Op = this.op): String {
            val v = value.replace("\"", "").trim()
            return when (field.kind) {
                Kind.STARS -> v.toIntOrNull()?.let { n ->
                    when (op) {
                        Op.AT_LEAST, Op.LESS -> (2 * n - 1).coerceAtLeast(0)
                        else -> 2 * n
                    }.toString()
                } ?: ""
                Kind.TIME -> parseTime(v)?.toString() ?: ""
                else -> v
            }
        }
        val usable: Boolean get() = written().isNotEmpty() && (this.field.kind == Kind.TEXT || written().toLongOrNull() != null)
        fun clause(op: Op = this.op) = "${field.tag} ${op.sym} \"${written(op)}\""
    }

    /**
     * A smart playlist. A song is in it when it matches every rule of at least one [include] group
     * and no [exclude] rule. [unrated] also lets in unrated songs wherever a group asks for a rating.
     * An empty [include] (or one empty group) matches every song.
     */
    data class Playlist(
        val name: String,
        val include: List<List<Rule>> = emptyList(),
        val exclude: List<Rule> = emptyList(),
        val unrated: Boolean = false,
        val sort: Sort = Sort.ARTIST,
        val descending: Boolean = false,
        val limit: Int = 0,
    ) {
        /** The condition as `&` groups joined by `|`, excludes negated into every group. */
        fun groups(): List<List<String>> {
            val ex = exclude.filter { it.usable }.map { it.clause(it.op.negated) }
            val inc = include.map { g -> g.filter { it.usable } }.filter { it.isNotEmpty() }.ifEmpty { listOf(emptyList()) }
            val out = mutableListOf<List<String>>()
            for (g in inc) {
                out += g.map { it.clause() } + ex
                if (unrated && g.any { it.field == Field.RATING }) {
                    out += g.filter { it.field != Field.RATING }.map { it.clause() } + Rule(Field.RATING, Op.IS, "0").clause() + ex
                }
            }
            return out.filter { it.isNotEmpty() }
        }

        /** Clauses Rockbox counts: each rule written, and each `|`. */
        fun clauseCount(): Int = groups().let { g -> g.sumOf { it.size } + (g.size - 1).coerceAtLeast(0) }
    }

    fun cleanName(s: String) = fitName(s.replace("\"", "").trim())

    /** "3:45" (or "3") as milliseconds; null if it isn't one. */
    fun parseTime(s: String): Long? {
        val m = Regex("""(\d{1,4})(?::(\d{1,2}))?""").matchEntire(s.trim()) ?: return null
        val sec = m.groupValues[2].ifEmpty { "0" }.toLong()
        if (sec >= 60) return null
        return (m.groupValues[1].toLong() * 60 + sec) * 1000
    }

    /** Milliseconds as "m:ss". */
    fun formatTime(ms: Long): String = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)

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
        val o = p.sort
        val sb = StringBuilder("%format \"$name\" ")
        when {
            o.numeric -> sb.append("\"%0${o.width}d%s - %s\" ${o.tag} canonicalartist title")
            o == Sort.ARTIST || o == Sort.RANDOM -> sb.append("\"%s - %s\" canonicalartist title")
            o == Sort.TITLE -> sb.append("\"%s - %s\" title canonicalartist")
            else -> sb.append("\"%s - %s - %s\" ${o.tag} canonicalartist title")
        }
        if (p.descending && o != Sort.RANDOM) sb.append(" %sort = \"inverse\"")
        if (p.limit > 0) sb.append(" %limit = \"${p.limit}\"")
        if (o.numeric) sb.append(" %strip = \"${o.width}\"")
        return sb.toString()
    }

    /**
     * What the condition alone can't say, as a comment before the entry: which clauses at the end of
     * each group are excludes, and whether unrated songs were let in. Rockbox ignores it.
     */
    private fun meta(p: Playlist): String? {
        val ex = p.exclude.count { it.usable }
        if (ex == 0 && !p.unrated) return null
        return "# folkbox \"${cleanName(p.name)}\" exclude $ex" + if (p.unrated) " unrated" else ""
    }

    internal fun entry(p: Playlist, fmt: String): String {
        val arrow = if (p.sort == Sort.RANDOM) "~>" else "->"
        val sb = StringBuilder()
        meta(p)?.let { sb.append(it).append('\n') }
        sb.append("\"${cleanName(p.name)}\" $arrow title = \"$fmt\"")
        val groups = p.groups()
        if (groups.isNotEmpty()) sb.append(" ? ").append(groups.joinToString(" | ") { it.joinToString(" & ") })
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
        val metas = Regex("""^# folkbox "([^"]*)" exclude (\d+)( unrated)?""", RegexOption.MULTILINE).findAll(block)
            .associate { it.groupValues[1] to (it.groupValues[2].toInt() to it.groupValues[3].isNotEmpty()) }
        return menu.entries.filterIsInstance<TagNavi.Entry.Chain>().mapNotNull { e ->
            val step = e.steps.singleOrNull() ?: return@mapNotNull null
            val fmt = step.fmt?.let { navi.formats[it]?.firstOrNull() }
            val (nEx, unrated) = metas[e.label] ?: (0 to false)
            var groups = step.cond?.groups.orEmpty().map { g -> g.mapNotNull { c -> rule(c) } }
            val exclude = groups.firstOrNull()?.takeLast(nEx)?.map { it.copy(op = it.op.negated) }.orEmpty()
            groups = groups.map { it.dropLast(nEx) }
            if (unrated) {
                // Drop each group's unrated twin: the group before it, rating rules swapped for rating = 0.
                val zero = Rule(Field.RATING, Op.IS, "0")
                groups = groups.filterIndexed { i, g ->
                    val prev = groups.getOrNull(i - 1)
                    !(zero in g && prev != null && prev.any { it.field == Field.RATING } && g - zero == prev.filter { it.field != Field.RATING })
                }
            }
            val sort = if (e.shuffle) Sort.RANDOM else fmt?.let { f ->
                val key = f.tags.firstOrNull()
                Sort.entries.firstOrNull { it.tag == key && (it.numeric == (f.strip > 0)) }
            } ?: Sort.ARTIST
            Playlist(e.label, groups.filter { it.isNotEmpty() }, exclude, unrated, sort,
                descending = sort != Sort.RANDOM && fmt?.inverse == true, limit = fmt?.limit ?: 0)
        }.distinctBy { it.name }   // names are their keys (a hand-edited block could repeat one)
    }

    private fun rule(c: TagNavi.Clause): Rule? {
        val f = Field.entries.firstOrNull { it.tag == c.tag } ?: return null
        val op = f.ops.firstOrNull { it.sym == c.op || (it == Op.IS && c.op == "==") } ?: return null
        val v = when (f.kind) {
            Kind.STARS -> (c.value.toIntOrNull() ?: 0).let { if (op == Op.AT_LEAST || op == Op.LESS) (it + 1) / 2 else it / 2 }.toString()
            Kind.TIME -> c.value.toLongOrNull()?.let { formatTime(it) } ?: c.value
            else -> c.value
        }
        return Rule(f, op, v)
    }

    // ---- Running ---------------------------------------------------------

    /** The tracks of [p], in its order, as Rockbox's database would list them. */
    fun tracks(p: Playlist, tracks: List<Track>, commits: Int, stats: (String) -> Stats = { TagDb.statsOf(it) },
               random: kotlin.random.Random = kotlin.random.Random, natural: Boolean = true): List<Track> {
        // Random: [limit] tracks picked at random from everything that matches.
        if (p.sort == Sort.RANDOM) {
            val all = tracks(p.copy(sort = Sort.ARTIST, limit = 0), tracks, commits, stats, natural = natural).shuffled(random)
            return if (p.limit > 0) all.take(p.limit) else all
        }
        val navi = TagNavi.parse(block(listOf(p))) { null }
        val entry = navi.menu(MENU)?.entries?.firstOrNull() as? TagNavi.Entry.Chain ?: return emptyList()
        val q = Query(navi, tracks, commits, null, stats, natural)
        return q.allTracks(Level(entry, 0, emptyList(), emptyMap(), p.name))
    }
}
