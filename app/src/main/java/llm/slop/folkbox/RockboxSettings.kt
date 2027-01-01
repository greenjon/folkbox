/*
 * Folkbox - https://github.com/greenjon/folkbox
 * Copyright (C) 2026 greenjon and the Folkbox contributors
 *
 * Derived from Rockbox (https://www.rockbox.org/):
 *   apps/settings.c - Copyright (C) 2002 by Stuart Martin
 *   apps/settings_list.c - Copyright (C) 2007 Jonathan Gordon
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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.util.Log
import llm.slop.folkbox.ui.nativeui.NativeSettingsMap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/*
 * Rockbox's settings, as extracted from its own source by settings-gen/
 * (apps/settings_list.c and the Settings menus in apps/menus/), plus the
 * user's values, stored as a Rockbox-format config.cfg.
 */

/** Rockbox settings_list.h flags used here. */
object RbFlags {
    const val F_T_MASK = 0x7L
    const val F_T_BOOL = 3L
    const val F_T_CUSTOM = 6L
    const val F_RGB = 0x20L
    const val F_TABLE_SETTING = 0x2000L
    const val F_ALLOW_ARBITRARY_VALS = 0x4000L
    const val F_TIME_SETTING = 0x10000L
    const val F_THEMERESET = 0x80000L
    const val F_INT_SETTING = 0x80L
    const val F_THEMESETTING = 0x800000L
    const val F_EQSETTING = 0x2000000L
    const val F_SOUNDSETTING = 0x4000000L
    const val F_DEPRECATED = 0x40000000L
}

class RbSetting(
    val index: Int,
    val cfg: String?,
    val flags: Long,
    val title: String,
    /** "bool", "choice", "int", "table", "sound", "custom", ... */
    val kind: String,
    val defaultInt: Int,
    /** Default as .cfg text, for custom settings. */
    val defaultText: String?,
    /** Every selectable value with Rockbox's display text, in screen order. */
    val labels: List<Pair<Int, String>>,
    /** Symbolic .cfg values; the i'th maps to value i (or table value i). */
    val cfgVals: List<String>?,
    val tableValues: List<Int>?,
    /** Rockbox int_setting / sound range, when it has one (string_to_cfg() clamps a .cfg value to it). */
    val intMin: Int? = null,
    val intMax: Int? = null,
) {
    val isCustom get() = kind == "custom"
    /**
     * Rockbox is_setting_quickscreenable(): a titled bool, or an int/choice
     * setting with its value table, not F_BANFROMQS. (Also what may become a
     * settings shortcut.)
     */
    val quickscreenable get() = flags and 0x80000000L == 0L && labels.isNotEmpty() &&
        kind in setOf("bool", "choice", "int", "table", "sound")
    /** Kept as text in config.cfg: custom settings and Rockbox's string settings (F_T_CHARPTR/UCHARPTR). */
    val isText get() = isCustom || (flags and RbFlags.F_T_MASK).let { it == 4L || it == 5L }
    fun has(flag: Long) = flags and flag != 0L

    /** As .cfg text, what loading a theme that doesn't name this setting leaves it at ([SettingsStore.loadCfg]). */
    val themeDefault: String get() = when {
        !isText -> toCfg(defaultInt)
        has(RbFlags.F_THEMERESET) -> "-"
        else -> defaultText.orEmpty()
    }

    fun label(value: Int): String =
        labels.firstOrNull { it.first == value }?.second ?: value.toString()

    /** Rockbox cfg_to_string(). */
    fun toCfg(value: Int): String {
        // Rockbox cfg_to_string(): colours as rrggbb.
        if (flags and RbFlags.F_RGB != 0L) return "%06x".format(value and 0xFFFFFF)
        val vals = cfgVals
        if (vals != null) {
            val i = if (tableValues != null) tableValues.indexOf(value) else value
            vals.getOrNull(i)?.let { return it }
        }
        if (flags and RbFlags.F_T_MASK == RbFlags.F_T_BOOL) return if (value != 0) "on" else "off"
        return value.toString()
    }

    /** Rockbox cfg_string_to_int(), falling back to a number. */
    fun fromCfg(text: String): Int? {
        val t = text.trim()
        // Rockbox hex_to_rgb(): six hex digits.
        if (flags and RbFlags.F_RGB != 0L) return t.takeIf { it.length == 6 }?.toIntOrNull(16)
        if (cfgVals != null) {
            cfgVals.indexOf(t).takeIf { it >= 0 }?.let { i -> return tableValues?.getOrNull(i) ?: i }
            if (flags and RbFlags.F_T_MASK == RbFlags.F_T_BOOL) {
                return when (t.lowercase()) { "on", "yes", "true" -> 1; "off", "no", "false" -> 0; else -> null }
            }
            // Rockbox string_to_cfg(): a number is taken only for an arbitrary-value setting; a table
            // setting takes a number that is in its table and else its default; anything else is refused.
            if (has(RbFlags.F_ALLOW_ARBITRARY_VALS)) return t.toIntOrNull()
            if (tableValues != null || has(RbFlags.F_TABLE_SETTING)) {
                val n = t.toIntOrNull() ?: 0
                return if (tableValues?.contains(n) == true) n else defaultInt
            }
            return null
        }
        if (flags and RbFlags.F_T_MASK == RbFlags.F_T_BOOL) {
            return when (t.lowercase()) { "on", "yes", "true" -> 1; "off", "no", "false" -> 0; else -> null }
        }
        val v = t.toIntOrNull() ?: return null
        // A hand-edited .cfg isn't trusted (Rockbox commit 86a3bb0678): clamp to the declared range,
        // which some settings declare high to low.
        if (intMin != null && intMax != null) return v.coerceIn(minOf(intMin, intMax), maxOf(intMin, intMax))
        return v
    }
}

class RbMenuItem(
    val type: Int,
    val text: String,
    val setting: Int,
    val function: String?,
    val param: String?,
    val items: List<RbMenuItem>,
    /** Rockbox's dynamic-text callback for function items (e.g. "wps_context_menu_get_name"). */
    val textFn: String? = null,
) {
    companion object {
        const val MT_MENU = 0
        const val MT_SETTING = 1
        const val MT_SETTING_W_TEXT = 2
        const val MT_FUNCTION_CALL = 3
        const val MT_FUNCTION_CALL_W_PARAM = 4
    }
    val isMenu get() = type == MT_MENU
    val isSetting get() = type == MT_SETTING || type == MT_SETTING_W_TEXT
}

class RbCatalog(
    val settings: List<RbSetting>,
    val menu: RbMenuItem,
    val lang: Map<String, String>,
    val rockboxRevision: String,
    /** The Rockbox language these texts are in ([Languages]), and whether it's right-to-left. */
    val language: String = Languages.ENGLISH,
    val rtl: Boolean = false,
    /** Rockbox's <voice> text for what Folkbox speaks (Talk), English where the language has none. */
    val voiceText: Map<String, String> = emptyMap(),
) {
    val byCfg: Map<String, RbSetting> = settings.filter { it.cfg != null }.associateBy { it.cfg!! }
    fun str(id: String): String = lang[id] ?: id
    /** What Rockbox's voice says for [id]: its <voice> string, else its text. */
    fun voice(id: String): String = voiceText[id] ?: lang[id] ?: id

    companion object {
        /**
         * Rockbox's settings and menus in [language]: English, with what that
         * language's .lng changes (Rockbox lang_core_load(): strings it doesn't
         * translate stay English), from assets/langs/<language>.json.
         */
        fun load(context: Context, language: String = Languages.ENGLISH): RbCatalog {
            val json = JSONObject(context.assets.open("rockbox_settings.json").bufferedReader().readText())
            val over = language.takeIf { it != Languages.ENGLISH }?.let {
                runCatching { JSONObject(context.assets.open("langs/$it.json").bufferedReader().readText()) }.getOrNull()
            }
            val lang = HashMap<String, String>()
            for (o in listOfNotNull(json.getJSONObject("lang"), over?.optJSONObject("strings")))
                for (k in o.keys()) lang[k] = o.getString(k)
            val names = json.optJSONArray("lang_names")
            val tr = Texts(lang, names, over?.optJSONObject("labels"))
            val rockbox = json.getJSONArray("settings").objects().map { tr.parseSetting(it) }
                .map { if (it.cfg == "volume") mediaVolume(context, it) else it }
            // The Native interface's own settings come after ALL, so ALL's menu indexes stay as they are.
            val extra = (FolkboxSettings.ALL + FolkboxSettings.NATIVE_ONLY).mapIndexed { i, x -> x.setting(rockbox.size + i, lang) }
            val settings = rockbox + extra
            val limit = rockbox.firstOrNull { it.cfg == "volume limit" }?.index ?: -1
            val unavailable = NativeSettingsMap.NOT_AVAILABLE.mapNotNull { k -> lang[k.removePrefix("text:")].takeIf { k.startsWith("text:") } }
            val menu = usedOnly(FolkboxSettings.addMenu(
                withoutSetting(tr.parseMenu(json.getJSONObject("menu"), settings), limit), lang, rockbox.size, settings),
                { SettingsStore.isUsed(settings.getOrNull(it.setting)?.cfg) },
                { it.function in NativeSettingsMap.NOT_AVAILABLE || (it.function == null && it.textFn == null && it.text in unavailable) })
            val voice = HashMap<String, String>()
            val english = runCatching { JSONObject(context.assets.open("langs/english.json").bufferedReader().readText()) }.getOrNull()
            for (o in listOfNotNull(english?.optJSONObject("voice"), over?.optJSONObject("voice")))
                for (k in o.keys()) voice[k] = o.getString(k)
            return RbCatalog(settings, menu, lang, json.optString("rockbox_revision"),
                if (over != null) language else Languages.ENGLISH, over?.optInt("rtl") == 1, voice)
        }

        /**
         * Folkbox: Volume is Android's media volume, in its own steps (as in
         * Rockbox's Android port, RockboxPCM.java), so there is one volume.
         */
        private fun mediaVolume(context: Context, s: RbSetting): RbSetting {
            val max = context.getSystemService(AudioManager::class.java)
                .getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            return RbSetting(s.index, s.cfg, s.flags, s.title, "int", max / 2, null,
                (0..max).map { it to "$it / $max" }, null, null)
        }

        /** Folkbox drops Maximum Volume Limit: Android's media volume can't be capped. */
        private fun withoutSetting(m: RbMenuItem, setting: Int): RbMenuItem =
            if (!m.isMenu) m
            else RbMenuItem(m.type, m.text, m.setting, m.function, m.param,
                m.items.filter { it.setting != setting || !it.isSetting }.map { withoutSetting(it, setting) }, m.textFn)


        /** Folkbox leaves out settings it doesn't use, items it doesn't have, and the submenus that leaves empty. */
        internal fun usedOnly(m: RbMenuItem, used: (RbMenuItem) -> Boolean, unavailable: (RbMenuItem) -> Boolean): RbMenuItem =
            RbMenuItem(m.type, m.text, m.setting, m.function, m.param, m.items.mapNotNull { i ->
                when {
                    i.isMenu -> usedOnly(i, used, unavailable).takeIf { it.items.isNotEmpty() }
                    i.isSetting -> i.takeIf(used)
                    else -> i.takeUnless(unavailable)
                }
            }, m.textFn)

        /**
         * Defaults Folkbox changes from Rockbox's (each listed in DIFFERENCES.md).
         * Status Bar: Bottom, where the mini-player is in thumb reach (Rockbox: Top).
         * Colours: cabbiev2's (wps/WPSLIST), the theme Rockbox installs as its default.
         */
        private val FOLKBOX_DEFAULTS: Map<String, Any> = mapOf(
            // On, or chapters stay hidden: Rockbox has no setting any more and always reads them.
            "cuesheet support" to true,
            "statusbar" to 2,
            "foreground color" to 0xCCCCCC,
            "background color" to 0x000000,
            "line selector start color" to 0xFDE89E,
            "line selector end color" to 0xB58C00,
            "line selector text color" to 0x000000,
            // WPSLIST "list separator height..+&touchscreen: auto"
            "list separator height" to -1,
        )

        /** Texts in the catalog's language: {"lang": id} by its LANG_* name, labels from the language's own. */
        private class Texts(val lang: Map<String, String>, val names: JSONArray?, val labels: JSONObject?) {
            fun text(v: Any?): String? = when (v) {
                is JSONObject -> v.optInt("lang", -1).takeIf { it >= 0 }?.let { names?.optString(it) }?.let { lang[it] }
                    ?: v.optString("text")
                is String -> v
                else -> null
            }

            fun parseSetting(o: JSONObject): RbSetting {
                val kind = o.getString("kind")
                val sub = o.optJSONObject(kind)
                val labels = (labels?.optJSONArray(o.getInt("index").toString()) ?: o.optJSONArray("labels"))?.let { a ->
                    (0 until a.length()).map { a.getJSONArray(it).let { p -> p.getInt(0) to p.getString(1) } }
                } ?: when (kind) {
                    "bool" -> listOf(
                        0 to (text(sub?.opt("no")) ?: "Off"),
                        1 to (text(sub?.opt("yes")) ?: "On"),
                    )
                    "choice" -> sub!!.getJSONArray("options").let { a ->
                        (0 until a.length()).map { it to (text(a.get(it)) ?: it.toString()) }
                    }
                    else -> emptyList()
                }
                val cfgVals = (sub?.optString("cfg_vals")?.takeIf { it.isNotEmpty() && it != "null" }
                    ?: o.optString("cfg_vals").takeIf { it.isNotEmpty() && it != "null" })
                    ?.split(',')
                val def = FOLKBOX_DEFAULTS[o.optString("cfg")] ?: o.opt("default")
                return RbSetting(
                    index = o.getInt("index"),
                    cfg = o.optString("cfg").takeIf { !o.isNull("cfg") },
                    flags = o.getLong("flags"),
                    title = text(o.opt("title")) ?: o.optString("cfg"),
                    kind = kind,
                    defaultInt = when (def) {
                        is Boolean -> if (def) 1 else 0
                        is Int -> def
                        else -> 0
                    },
                    defaultText = o.optString("default_cfg").takeIf { o.has("default_cfg") }
                        ?: (def as? String)?.takeIf { !it.startsWith("?") && kind != "custom" },
                    labels = labels,
                    cfgVals = cfgVals,
                    tableValues = sub?.optJSONArray("values")?.let { a -> (0 until a.length()).map { a.getInt(it) } },
                    intMin = sub?.takeIf { (kind == "int" && o.getLong("flags") and RbFlags.F_INT_SETTING != 0L || kind == "sound") && it.has("min") && it.has("max") }?.getInt("min"),
                    intMax = sub?.takeIf { (kind == "int" && o.getLong("flags") and RbFlags.F_INT_SETTING != 0L || kind == "sound") && it.has("min") && it.has("max") }?.getInt("max"),
                )
            }

            fun parseMenu(o: JSONObject, settings: List<RbSetting>): RbMenuItem {
                val type = o.getInt("type")
                val setting = o.optInt("setting", -1)
                // MT_SETTING_W_TEXT's own text is only what its value screen shows; menus list the setting's title.
                val text = text(o.opt("text")).takeIf { type != RbMenuItem.MT_SETTING_W_TEXT }
                    ?: settings.getOrNull(setting)?.title
                    ?: when (o.optString("text_fn")) {
                        "sleeptimer_getname" -> lang["LANG_SLEEP_TIMER"]
                        else -> null
                    }
                    ?: "?"
                val items = o.optJSONArray("items")?.objects()?.map { parseMenu(it, settings) } ?: emptyList()
                return RbMenuItem(
                    type = type,
                    text = text,
                    setting = setting,
                    function = o.optString("function").takeIf { o.has("function") && !o.isNull("function") },
                    param = o.optString("param").takeIf { o.has("param") },
                    items = items,
                    textFn = o.optString("text_fn").takeIf { o.has("text_fn") && !o.isNull("text_fn") },
                )
            }
        }

        private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    }
}

/** Rockbox EQ band ("eq filter N"): type 0 low shelf / 1 peak / 2 high shelf; Q, gain in tenths. */
data class EqBand(val type: Int, val cutoff: Int, val q: Int, val gain: Int) {
    /** Rockbox eq_write_to_cfg(). */
    fun toCfg() = "$cutoff, $q, $gain, ${TYPES[type]}"

    companion object {
        val TYPES = listOf("LOW_SHELF", "PEAK", "HIGH_SHELF")

        /** Rockbox eq_load_from_cfg() (new format). */
        fun parse(text: String): EqBand? {
            val p = text.split(',').map { it.trim() }
            if (p.size < 3) return null
            val type = TYPES.indexOf(p.getOrNull(3)?.uppercase()).takeIf { it >= 0 } ?: 1
            return EqBand(type, p[0].toIntOrNull() ?: return null, p[1].toIntOrNull() ?: return null,
                p[2].toIntOrNull() ?: return null)
        }
    }
}

/**
 * The user's settings: Rockbox values keyed by .cfg name, saved as
 * filesDir/config.cfg in Rockbox's format (changed settings only, like
 * Rockbox's own config.cfg), and pushed to the engine.
 */
class SettingsStore private constructor(private val context: Context, initial: RbCatalog) {
    /** Rockbox's settings and menus, in the language in use ([applyLanguage]). */
    var catalog: RbCatalog = initial
        private set
    private val ints = HashMap<String, Int>()
    private val texts = HashMap<String, String>()
    private val file = File(context.filesDir, "config.cfg")
    private val listeners = mutableListOf<() -> Unit>()

    private val audio = context.getSystemService(AudioManager::class.java)

    init {
        if (file.exists()) loadCfg(file.readText(), save = false)
        // Volume is the media volume: show changes from the volume keys too.
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) == AudioManager.STREAM_MUSIC)
                    listeners.toList().forEach { it() }
            }
        }, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), Context.RECEIVER_NOT_EXPORTED)
    }

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }

    fun int(s: RbSetting): Int =
        if (s.cfg == "volume") audio.getStreamVolume(AudioManager.STREAM_MUSIC) else ints[s.cfg] ?: s.defaultInt
    fun text(s: RbSetting): String = texts[s.cfg] ?: s.defaultText ?: ""
    fun int(cfg: String): Int = catalog.byCfg[cfg]?.let { int(it) } ?: 0

    fun set(s: RbSetting, value: Int) {
        val cfg = s.cfg ?: return
        if (cfg == "volume") {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
            listeners.toList().forEach { it() }
            return
        }
        if (value == s.defaultInt) ints.remove(cfg) else ints[cfg] = value
        applyToEngine(s)
        changed()
    }

    fun setText(s: RbSetting, value: String) {
        val cfg = s.cfg ?: return
        if (value == s.defaultText) texts.remove(cfg) else texts[cfg] = value
        applyToEngine(s)
        changed()
        if (cfg == "lang") applyLanguage()
    }

    /** Rockbox reset_setting(): back to the default. */
    fun reset(s: RbSetting) {
        if (s.cfg == "volume") return  // the media volume has no default
        if (s.isText) setText(s, s.defaultText ?: "") else set(s, s.defaultInt)
    }

    /** Rockbox cfg_to_string(): the value as .cfg text. */
    /** Whether the settings hold every value of [values] (a .cfg's), text settings included. */
    fun holds(values: List<Pair<String, String>>): Boolean = values.all { (cfg, v) ->
        val s = catalog.byCfg[cfg] ?: return@all true
        if (s.isText) text(s).trim() == v.trim()
        else s.fromCfg(v)?.let { int(s) == it } ?: false
    }

    fun cfgText(s: RbSetting): String = if (s.isText) text(s) else s.toCfg(int(s))

    fun eqBand(band: Int): EqBand {
        val s = catalog.byCfg["eq filter $band"] ?: return DEFAULT_BANDS[band]
        return EqBand.parse(text(s)) ?: DEFAULT_BANDS[band]
    }

    fun setEqBand(band: Int, value: EqBand) {
        catalog.byCfg["eq filter $band"]?.let { setText(it, value.toCfg()) }
    }

    /** Rockbox reset_settings(): everything back to defaults. */
    fun resetAll() {
        ints.clear()
        texts.clear()
        applyAllToEngine()
        changed()
        applyLanguage()
    }

    /**
     * Restore From Backup: every setting from [text], the rest at their defaults, with one change
     * notification (resetAll() then loadCfg() would show listeners the defaults in between).
     */
    fun replaceAll(text: String): Int {
        ints.clear()
        texts.clear()
        return loadCfg(text)
    }

    fun resetEq() {
        for (b in 0 until EQ_BANDS) catalog.byCfg["eq filter $b"]?.let { texts.remove(it.cfg) }
        applyAllToEngine()
        changed()
    }

    /** Rockbox settings_write_config(): [mode] is SAVE_ALL / SAVE_CHANGED / SAVE_SOUND / SAVE_THEME / SAVE_EQ. */
    fun toCfg(mode: Int): String {
        val sb = StringBuilder()
        sb.append("# .cfg file created by Folkbox (settings from Rockbox ${catalog.rockboxRevision})\r\n\r\n")
        for (s in catalog.settings) {
            val cfg = s.cfg ?: continue
            if (s.has(RbFlags.F_DEPRECATED) || cfg in MEDIA_VOLUME) continue
            when (mode) {
                SAVE_CHANGED -> if (cfg !in ints && cfg !in texts) continue
                SAVE_SOUND -> if (!s.has(RbFlags.F_SOUNDSETTING)) continue
                SAVE_THEME -> if (!s.has(RbFlags.F_THEMESETTING)) continue
                SAVE_EQ -> if (!s.has(RbFlags.F_EQSETTING)) continue
            }
            val value = if (s.isText) text(s) else s.toCfg(int(s))
            if (value.isEmpty()) continue
            sb.append(cfg).append(": ").append(value).append("\r\n")
        }
        return sb.toString()
    }

    /** Rockbox settings_load_config(): unknown names are ignored. Returns how many were applied. */
    fun loadCfg(text: String, save: Boolean = true, resetTheme: Boolean = false): Int {
        var n = 0
        // Rockbox settings_load_config() for a file in the themes folder: first reset every theme setting
        // so none is kept from the previous theme (the backdrop, F_THEMERESET, goes to "-").
        if (resetTheme) for (s in catalog.settings) {
            val cfg = s.cfg ?: continue
            if (!s.has(RbFlags.F_THEMESETTING)) continue
            if (s.has(RbFlags.F_THEMERESET)) { if (s.isText) texts[cfg] = "-" }
            else { ints.remove(cfg); texts.remove(cfg) }
        }
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val colon = line.indexOf(':').takeIf { it > 0 } ?: continue
            // .cfg files saved under the app's earlier names call our own settings "slopbox ..." or "sockhop ...".
            val name = line.substring(0, colon).trim().let { n ->
                LEGACY_PREFIXES.firstOrNull { n.startsWith(it) }?.let { "folkbox " + n.substring(it.length) } ?: n
            }
            val value = line.substring(colon + 1).trim()
            // 1.12 had Dark Mode (system/light/dark) beside its colour settings: a forced mode becomes Light or Dark.
            if (name == FolkboxSettings.OLD_DARK_MODE && !text.contains(FolkboxSettings.COLOURS + ":")) {
                when (value) {
                    "light" -> ints[FolkboxSettings.COLOURS] = 2
                    "dark" -> ints[FolkboxSettings.COLOURS] = 3
                }
                continue
            }
            val s = catalog.byCfg[name] ?: continue
            if (name in MEDIA_VOLUME) continue
            if (s.isText) {
                if (value == s.defaultText) texts.remove(name) else texts[name] = value
            } else {
                val v = s.fromCfg(value) ?: continue
                if (v == s.defaultInt) ints.remove(name) else ints[name] = v
            }
            n++
        }
        // Old-style EQ band names map onto the new "eq filter N".
        OLD_EQ_NAMES.forEachIndexed { band, old ->
            texts.remove(old)?.let { v ->
                EqBand.parse("$v, ${EqBand.TYPES[if (band == 0) 0 else if (band == 9) 2 else 1]}")
                    ?.let { texts["eq filter $band"] = it.toCfg() }
            }
        }
        if (save) {
            applyAllToEngine()
            changed()
            applyLanguage()
        }
        return n
    }

    /**
     * Rockbox settings_apply() loading "lang": switch the catalog to the
     * language now chosen (or the phone's, when none is). Screens that kept
     * the old catalog see it on their next start; MainActivity restarts them.
     */
    fun applyLanguage() {
        val l = Languages.effective(context, texts["lang"] ?: "")
        if (l != catalog.language) {
            SlopText.use(context, l)
            catalog = RbCatalog.load(context, l)
            listeners.toList().forEach { it() }
        }
    }

    private fun changed() {
        try {
            FileOps.writeFileAtomic(file, toCfg(SAVE_CHANGED))
        } catch (e: Exception) {
            Log.w("Folkbox", "can't save config.cfg", e)
        }
        listeners.toList().forEach { it() }
    }

    // ---- Engine ----------------------------------------------------------------

    /** Is this setting wired to anything in Folkbox yet? */
    fun isLive(s: RbSetting): Boolean = isUsed(s.cfg)

    fun applyAllToEngine() {
        Engine.prepare(context)
        catalog.byCfg["default codepage"]?.let { Engine.setCodepage(int(it)) }
        for (s in catalog.settings) applyToEngine(s)
    }

    private fun applyToEngine(s: RbSetting) {
        val cfg = s.cfg ?: return
        if (cfg == "default codepage") { Engine.prepare(context); Engine.setCodepage(int(s)); return }
        ENGINE_IDS[cfg]?.let { id ->
            // Rockbox's software volume stays at 0 dB; Android's media volume is the volume.
            if (cfg in MEDIA_VOLUME) { Engine.setSetting(id, 0); return }
            val v = if (s.isCustom) text(s).trim().toIntOrNull() ?: 0 else int(s)
            Engine.setSetting(id, v)
            return
        }
        if (cfg.startsWith("eq filter ")) {
            val band = cfg.removePrefix("eq filter ").toIntOrNull() ?: return
            val b = eqBand(band)
            Engine.setEqBand(band, b.type, b.cutoff, b.q, b.gain)
        }
    }

    companion object {
        const val SAVE_CHANGED = 0
        const val SAVE_ALL = 1
        const val SAVE_THEME = 2
        const val SAVE_SOUND = 3
        const val SAVE_EQ = 100
        const val EQ_BANDS = 10

        /** Rockbox eq_defaults. */
        val DEFAULT_BANDS = listOf(
            EqBand(0, 32, 7, 0), EqBand(1, 64, 10, 0), EqBand(1, 125, 10, 0), EqBand(1, 250, 10, 0),
            EqBand(1, 500, 10, 0), EqBand(1, 1000, 10, 0), EqBand(1, 2000, 10, 0), EqBand(1, 4000, 10, 0),
            EqBand(1, 8000, 10, 0), EqBand(2, 16000, 7, 0),
        )
        private val LEGACY_PREFIXES = listOf("slopbox ", "sockhop ")
        private val OLD_EQ_NAMES = listOf("eq low shelf filter") +
            (1..8).map { "eq peak filter $it" } + "eq high shelf filter"

        /** Rockbox settings that Android's media volume replaces: not saved, loaded or sent to the engine. */
        val MEDIA_VOLUME = setOf("volume", "volume limit")

        /** .cfg name -> engine/sb_settings.h id. Keep in step with enum sb_setting_id. */
        val ENGINE_IDS = listOf(
            "volume", "volume limit", "bass", "treble", "balance", "channels", "stereo_width",
            "crossfeed", "crossfeed direct gain", "crossfeed cross gain", "crossfeed hf attenuation",
            "crossfeed hf cutoff", "eq enabled", "eq precut", "dithering enabled", "surround enabled",
            "surround balance", "surround_fx1", "surround_fx2", "side only", "surround mix", "pbe",
            "pbe precut", "afr enabled", "timestretch enabled", "compressor threshold",
            "compressor makeup gain", "compressor ratio", "compressor knee", "compressor attack time",
            "compressor release time", "replaygain type", "replaygain noclip", "replaygain preamp",
            "crossfade", "crossfade fade in delay", "crossfade fade in duration",
            "crossfade fade out delay", "crossfade fade out duration", "crossfade fade out mode",
            "playback frequency",
        ).withIndex().associate { (i, name) -> name to i }

        /**
         * Voice settings Folkbox acts on: Say File Type (through TalkBack), Voice
         * Menus (the "talk" shortcut), Announce Battery Level and Voice Prompt
         * Volume (Talk, Android's text-to-speech).
         */
        val VOICE_SETTINGS = setOf("talk filetype", "talk menu", "Announce Battery Level", "talk mixer level")

        /** Playback Settings that SlopPlayer acts on. */
        val PLAYER_SETTINGS = setOf(
            "shuffle", "repeat", "play selected", "volume fade", "skip length",
            "prevent track skip", "rewind across tracks", "rewind duration on pause",
            "single mode", "party mode", "beep", "folder navigation", "constrain next folder",
            "resume rewind", "play log", "album art", "scan min step", "seek acceleration",
            "autoresume enable", "autoresume next track", "start in screen",
            "idle poweroff", "sleeptimer duration", "sleeptimer on startup",
            "keypress restarts sleeptimer", "show shutdown message",
            "autocreate bookmarks", "autoupdate bookmarks", "autoload bookmarks",
            "use most-recent-bookmarks", "cuesheet support",
            "sort playlists", "playlist viewer icons", "playlist viewer indices",
            "playlist viewer track display", "recursive directory insert",
            "warn when erasing dynamic playlist", "keep current track when replacing playlist",
            "show shuffled adding options", "show queue options",
            "context_wps", "Semitone pitch change", "Timestretch mode",
            "start directory", "playlist catalog directory", "gather runtime data",
            "qs top", "qs left", "qs right", "qs bottom", "shortcuts instead of quickscreen",
            "autoresume next track paths", "default codepage", "tagcache_autoupdate", "max files in dir", "max files in playlist", "root menu order", "sort case", "sort dirs", "sort files", "sort interpret number", "show files",
            "show filename exts", "follow playlist", "show path in browser", "keep directory", "show icons", "statusbar",
            "foreground color", "background color", "line selector start color", "line selector end color",
            "line selector text color", "list separator color", "list separator height", "selector type",
            "scrollbar", "scrollbar width",
            "list padding", "scroll speed", "scroll delay", "scroll step", "bidir limit",
            "peak meter release", "peak meter hold", "peak meter clip hold", "peak meter dbfs",
            FolkboxSettings.SWIPE_TRACKS, FolkboxSettings.SWIPE_PLAYLIST, FolkboxSettings.DOUBLE_TAP,
            FolkboxSettings.LONG_PRESS, FolkboxSettings.EDGE_VOLUME, FolkboxSettings.HAPTICS,
            FolkboxSettings.ART_ACCENT, "wps", FolkboxSettings.FLAT, FolkboxSettings.TEXT_SIZE, FolkboxSettings.BOTTOM_NAV,
            FolkboxSettings.THEME_SCALING, FolkboxSettings.LANDSCAPE_THEME,
            FolkboxSettings.WHEEL, FolkboxSettings.PANEL_PLAYLIST, FolkboxSettings.WHEEL_SIDE, FolkboxSettings.WHEEL_SENSITIVITY, "list wraparound",
            FolkboxSettings.RATER_SKIP_RATED, FolkboxSettings.RATER_NEXT,
            FolkboxSettings.MIN_STARS, FolkboxSettings.PLAY_UNRATED, FolkboxSettings.HEADSET_MULTI_PRESS,
            FolkboxSettings.INTERFACE, FolkboxSettings.COLOURS,
            FolkboxSettings.PURE_BLACK, FolkboxSettings.ONLINE_INFO, FolkboxSettings.SLEEP_FADE, FolkboxSettings.RATING_MODE,
            FolkboxSettings.UNPLUG_MODE, FolkboxSettings.UNPLUG_AUTORESUME, FolkboxSettings.SOUND_PER_OUTPUT,
            FolkboxSettings.BT_AUTOPLAY, FolkboxSettings.SHUFFLE_BY, FolkboxSettings.PLAYLIST_DUPLICATES, FolkboxSettings.SONG_LINE, FolkboxSettings.SONG_RIGHT,
            FolkboxSettings.SWIPE_SONGS, FolkboxSettings.GRID_SIZE,
            FolkboxSettings.NP_BUTTONS, FolkboxSettings.HOME_SECTIONS, FolkboxSettings.LIBRARY_LISTS,
            FolkboxSettings.NP_STARS, FolkboxSettings.NP_FORMAT, FolkboxSettings.NP_FROM,
            FolkboxSettings.START_TAB, FolkboxSettings.LIST_ROWS, FolkboxSettings.OPEN_NOW_PLAYING,
        )

        /** Does Folkbox act on the setting [cfg]? The ones it doesn't are saved, but are in no menu. */
        fun isUsed(cfg: String?): Boolean =
            cfg in ENGINE_IDS || cfg in PLAYER_SETTINGS || cfg?.startsWith("eq filter ") == true || cfg in VOICE_SETTINGS

        @Volatile private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore = instance ?: synchronized(this) {
            instance ?: context.applicationContext.let { app ->
                // The language comes first: config.cfg is read with the catalog it picks.
                val lang = File(app.filesDir, "config.cfg").takeIf { it.exists() }?.readLines()
                    ?.firstOrNull { it.trimStart().startsWith("lang:") }?.substringAfter(':')?.trim() ?: ""
                val language = Languages.effective(app, lang)
                SlopText.use(app, language)
                SettingsStore(app, RbCatalog.load(app, language))
            }.also { instance = it; it.applyAllToEngine() }
        }
    }
}

/**
 * Settings Folkbox has and Rockbox doesn't, in Theme Settings › Folkbox
 * (and the rating filter and Headset Multi-Press Time, at the end of Playback Settings).
 * They live in config.cfg under "folkbox ..." names, which Rockbox ignores.
 */
object FolkboxSettings {
    /** [title] is a string resource, resolved when the settings are loaded (the language can change). */
    sealed class Extra(val cfg: String, @androidx.annotation.StringRes val title: Int) { abstract fun setting(index: Int, lang: Map<String, String>): RbSetting }
    class Bool(cfg: String, title: Int, val default: Boolean) : Extra(cfg, title) {
        // Rockbox's own Off and On (OFFON_SETTING), in the language in use.
        override fun setting(index: Int, lang: Map<String, String>) = RbSetting(index, cfg, RbFlags.F_T_BOOL, tr(title), "bool",
            if (default) 1 else 0, null, listOf(0 to (lang["LANG_OFF"] ?: tr(R.string.settings_off)),
                1 to (lang["LANG_ON"] ?: tr(R.string.settings_on))), listOf("off", "on"), null)
    }
    /** A choice: [labels] (string resources) shown, [cfgVals] written to config.cfg. */
    class Choice(cfg: String, title: Int, val labels: List<Int>, val cfgVals: List<String>, val default: Int) : Extra(cfg, title) {
        override fun setting(index: Int, lang: Map<String, String>) = RbSetting(index, cfg, 1L, tr(title), "choice", default,
            null, labels.mapIndexed { i, l -> i to tr(l) }, cfgVals, null)
    }
    /** What to show and in which order, out of [names] (OrderList); kept as text, like Rockbox's "root menu order". */
    class Order(cfg: String, title: Int, val names: List<String>) : Extra(cfg, title) {
        override fun setting(index: Int, lang: Map<String, String>) = RbSetting(index, cfg, 0L, tr(title), "custom", 0,
            names.joinToString(", "), emptyList(), null, null)
    }
    /** A time in milliseconds from [millis]; 0 is Off. */
    class Millis(cfg: String, title: Int, val millis: List<Int>, val default: Int) : Extra(cfg, title) {
        override fun setting(index: Int, lang: Map<String, String>) = RbSetting(index, cfg, 1L, tr(title), "choice", default,
            null, millis.mapIndexed { i, ms -> i to if (ms == 0) (lang["LANG_OFF"] ?: tr(R.string.settings_off)) else tr(R.string.settings_ms, ms) },
            millis.map { if (it == 0) "off" else it.toString() }, null)
    }

    const val SWIPE_TRACKS = "folkbox swipe tracks"
    const val SWIPE_PLAYLIST = "folkbox swipe playlist"
    const val DOUBLE_TAP = "folkbox double tap play"
    const val LONG_PRESS = "folkbox long press menu"
    const val EDGE_VOLUME = "folkbox edge volume"
    const val HAPTICS = "folkbox haptics"
    const val ART_ACCENT = "folkbox art colours"
    const val FLAT = "folkbox flat style"
    const val TEXT_SIZE = "folkbox text size"
    const val BOTTOM_NAV = "folkbox navigation at bottom"
    const val THEME_SCALING = "folkbox theme scaling"
    const val LANDSCAPE_THEME = "folkbox own landscape theme"
    const val WHEEL = "folkbox click wheel"
    const val PANEL_PLAYLIST = "folkbox panel playlist"
    const val WHEEL_SIDE = "folkbox wheel side"
    const val WHEEL_SENSITIVITY = "folkbox wheel sensitivity"
    const val RATER_SKIP_RATED = "folkbox rater skip rated"
    const val RATER_NEXT = "folkbox rater next after rating"
    const val MIN_STARS = "folkbox minimum stars"
    const val PLAY_UNRATED = "folkbox play unrated"
    const val HEADSET_MULTI_PRESS = "folkbox headset multi-press time"
    /** Which interface draws the app: Native (Material) or Classic (Rockbox's look). See docs/native-ui-plan.md. */
    const val INTERFACE = "folkbox interface"
    /** Native's colours: System (wallpaper, system dark mode), Album (the playing cover), Light or Dark (Folkbox green). */
    const val COLOURS = "folkbox colours"
    const val PURE_BLACK = "folkbox pure black"
    /** Native's rating mode: big star keys on Now Playing, and the Rater's two settings apply (ui/Rater.kt). */
    const val RATING_MODE = "folkbox rating mode"
    /** 1.12's Native colour settings, read once from old .cfg files into [COLOURS] (SettingsStore.loadCfg). */
    const val OLD_DARK_MODE = "folkbox dark mode"
    /** Lyrics and artist, album and song info from open online services; off = nothing goes online (online/Online.kt). */
    const val ONLINE_INFO = "folkbox online info"
    /**
     * Rockbox's Headphone Unplug settings (HAVE_HEADPHONE_DETECTION targets; Rockbox's settings
     * JSON comes from a target without them), under Rockbox's names. See Headphones.kt.
     */
    const val UNPLUG_MODE = "pause on headphone unplug"
    const val UNPLUG_AUTORESUME = "disable autoresume if phones not present"
    /** Play When Bluetooth Connects: off, any device, or the one chosen (BluetoothAutoplay.kt). */
    const val BT_AUTOPLAY = "folkbox play when bluetooth connects"
    /** The sleep timer's fade-out before it stops playback, in PowerMgmt.FADE_SECONDS. */
    const val SLEEP_FADE = "folkbox sleep timer fade"
    /** Native's song rows: what the second line shows, and what goes on the right (ui/nativeui/NativeParts.kt). */
    const val SONG_LINE = "folkbox native song line"
    const val SONG_RIGHT = "folkbox native song right"
    /** Native: swiping a song row adds it to the queue, and how large the album grid's covers are. */
    const val SWIPE_SONGS = "folkbox native swipe songs"
    const val GRID_SIZE = "folkbox native grid size"
    /** Native's Customize page (ui/nativeui/NativeCustomize.kt): three lists of what to show, in order. */
    const val NP_BUTTONS = "folkbox native now playing buttons"
    const val HOME_SECTIONS = "folkbox native home sections"
    const val LIBRARY_LISTS = "folkbox native library lists"
    /** Native: what Now Playing shows, the tab it starts on, how tall list rows are, and whether playing opens Now Playing. */
    const val NP_STARS = "folkbox native now playing stars"
    const val NP_FORMAT = "folkbox native now playing format"
    const val NP_FROM = "folkbox native now playing from"
    const val START_TAB = "folkbox native start tab"
    const val LIST_ROWS = "folkbox native list rows"
    const val OPEN_NOW_PLAYING = "folkbox native open now playing"
    /** What Shuffle mixes: songs, albums, artists, or songs with each artist spread out (ShuffleBy.kt). */
    const val SHUFFLE_BY = "folkbox shuffle by"
    /** Adding songs a saved playlist already has: ask, add them again or skip them (PlaylistDuplicates.kt). */
    const val PLAYLIST_DUPLICATES = "folkbox playlist duplicates"
    /** A set of sound settings for each kind of output, switched with the output (OutputSets.kt). */
    const val SOUND_PER_OUTPUT = "folkbox sound per output"

    val ALL: List<Extra> = listOf(
        Bool(SWIPE_TRACKS, R.string.settings_swipe_tracks, true),
        Bool(SWIPE_PLAYLIST, R.string.settings_swipe_playlist, true),
        Bool(DOUBLE_TAP, R.string.settings_double_tap, true),
        Bool(LONG_PRESS, R.string.settings_long_press, true),
        Bool(EDGE_VOLUME, R.string.settings_edge_volume, true),
        // The first item of the Folkbox menu itself (after the gestures): how Classic users find Native.
        Choice(INTERFACE, R.string.settings_interface,
            listOf(R.string.settings_interface_native, R.string.settings_interface_classic), listOf("native", "classic"), 0),
        Bool(HAPTICS, R.string.settings_haptics, true),
        Bool(ART_ACCENT, R.string.settings_art_accent, false),
        Bool(FLAT, R.string.settings_flat, false),
        Choice(TEXT_SIZE, R.string.settings_text_size,
            listOf(R.string.settings_size_small, R.string.settings_size_normal, R.string.settings_size_large, R.string.settings_size_huge), listOf("small", "normal", "large", "huge"), 1),
        Bool(BOTTOM_NAV, R.string.settings_bottom_nav, false),
        // How a theme's LCD fills the screen (ui/LcdScale.kt fit()).
        Choice(THEME_SCALING, R.string.settings_theme_scaling,
            listOf(R.string.settings_scaling_pixel_perfect, R.string.settings_scaling_fill), listOf("pixel perfect", "fill"), 1),
        // Theme settings of their own in landscape (ui/ThemeSizes.kt).
        Bool(LANDSCAPE_THEME, R.string.settings_landscape_theme, false),
        // The panels (ui/Panels.kt): these four are the Panels menu. Click Wheel ticks the wheel
        // panel (ui/ClickWheel.kt); the side is for any panel; sensitivity indexes WheelMotion.STEP_DEGREES.
        Bool(WHEEL, R.string.settings_click_wheel, false),
        Bool(PANEL_PLAYLIST, R.string.settings_panel_playlist, false),
        Choice(WHEEL_SIDE, R.string.settings_wheel_side,
            listOf(R.string.settings_side_right, R.string.settings_side_left, R.string.settings_side_none), listOf("right", "left", "none"), 0),
        Choice(WHEEL_SENSITIVITY, R.string.settings_wheel_sensitivity,
            listOf(R.string.settings_sens_low, R.string.settings_sens_normal, R.string.settings_sens_high), listOf("low", "normal", "high"), 1),
        // The Rater While Playing Screen's two settings (also in its context menu).
        Bool(RATER_SKIP_RATED, R.string.settings_rater_skip_rated, true),
        Bool(RATER_NEXT, R.string.settings_rater_next, true),
        // The last item of the Folkbox menu: off by default, see docs/online-info-plan.md.
        Bool(ONLINE_INFO, R.string.settings_online_info, false),
        // In Playback Settings, not the Folkbox menu (see [PLAYBACK]).
        Choice(MIN_STARS, R.string.settings_min_stars,
            listOf(R.string.settings_off, R.string.settings_stars_1, R.string.settings_stars_2, R.string.settings_stars_3, R.string.settings_stars_4, R.string.settings_stars_5),
            listOf("off", "1", "2", "3", "4", "5"), 0),
        Bool(PLAY_UNRATED, R.string.settings_play_unrated, true),
        Millis(HEADSET_MULTI_PRESS, R.string.settings_headset_multi_press, HeadsetButton.WINDOWS_MS, HeadsetButton.DEFAULT_INDEX),
        // [PLACED]: each goes after a Rockbox setting of its own kind, not in the Folkbox menu.
        // Rockbox's default is Off; a phone's speaker would take over, so Folkbox's is Pause.
        Choice(UNPLUG_MODE, R.string.settings_unplug_mode,
            listOf(R.string.settings_off, R.string.settings_unplug_pause, R.string.settings_unplug_resume),
            listOf("off", "pause", "pause and resume"), Headphones.PAUSE),
        Bool(UNPLUG_AUTORESUME, R.string.settings_unplug_autoresume, false),
        Choice(BT_AUTOPLAY, R.string.settings_bt_autoplay,
            listOf(R.string.settings_off, R.string.bt_autoplay_any, R.string.bt_autoplay_device),
            listOf("off", "any device", "this device"), BluetoothAutoplay.OFF),
        Choice(SLEEP_FADE, R.string.settings_sleep_fade,
            listOf(R.string.settings_off, R.string.settings_seconds_10, R.string.settings_seconds_30, R.string.settings_minute_1),
            listOf("off", "10", "30", "60"), 0),
        // Off by default: Rockbox keeps one set of sound settings (docs/output-sets-plan.md).
        Bool(SOUND_PER_OUTPUT, R.string.settings_sound_per_output, false),
        Choice(SHUFFLE_BY, R.string.settings_shuffle_by,
            listOf(R.string.native_songs, R.string.native_albums, R.string.native_artists, R.string.settings_shuffle_spread),
            listOf("songs", "albums", "artists", "songs spread out"), ShuffleBy.SONGS),
        // Rockbox always adds (docs/playlist-duplicates-plan.md).
        Choice(PLAYLIST_DUPLICATES, R.string.settings_playlist_duplicates,
            listOf(R.string.settings_duplicates_ask, R.string.settings_duplicates_add, R.string.settings_duplicates_skip),
            listOf("ask", "add", "skip"), PlaylistDuplicates.ASK),
    )

    /**
     * Settings only the Native interface reads. They're in no Classic menu: Native's own
     * Settings screen (ui/nativeui/NativeSettingsMap.kt) shows them.
     */
    val NATIVE_ONLY: List<Extra> = listOf(
        Choice(COLOURS, R.string.settings_native_colours,
            listOf(R.string.settings_colours_system, R.string.settings_colours_album, R.string.settings_colours_light, R.string.settings_colours_dark),
            listOf("system", "album", "light", "dark"), 0),
        Bool(PURE_BLACK, R.string.settings_pure_black, false),
        Bool(RATING_MODE, R.string.settings_rating_mode, false),
        Choice(SONG_LINE, R.string.settings_song_line,
            listOf(R.string.song_line_artist_album, R.string.song_line_artist, R.string.song_line_artist_year, R.string.song_line_album_year,
                R.string.song_line_albumartist_album, R.string.song_line_composer_album, R.string.song_line_genre_year, R.string.song_line_artist_album_year),
            listOf("artist album", "artist", "artist year", "album year", "album artist album", "composer album", "genre year", "artist album year"), 0),
        Choice(SONG_RIGHT, R.string.settings_song_right,
            listOf(R.string.settings_song_right_none, R.string.song_right_length, R.string.song_right_tracknum, R.string.song_right_rating,
                R.string.song_right_playcount, R.string.song_right_year, R.string.song_right_bitrate),
            listOf("none", "length", "track number", "rating", "play count", "year", "bitrate"), 0),
        Bool(SWIPE_SONGS, R.string.settings_swipe_songs, true),
        Choice(GRID_SIZE, R.string.settings_grid_size,
            listOf(R.string.settings_size_small, R.string.settings_size_normal, R.string.settings_size_large), listOf("small", "normal", "large"), 1),
        Order(NP_BUTTONS, R.string.settings_np_buttons, listOf("queue", "sound", "sleep", "lyrics", "rate", "bookmark")),
        Order(HOME_SECTIONS, R.string.settings_home_sections, listOf("continue", "recently played", "recently added", "pinned", "plugins")),
        Order(LIBRARY_LISTS, R.string.settings_library_lists, listOf("albums", "artists", "songs", "genres", "composers", "years",
            "playlists", "top rated", "unrated", "most played", "smart")),
        Bool(NP_STARS, R.string.settings_np_stars, true),
        Bool(NP_FORMAT, R.string.settings_np_format, true),
        Bool(NP_FROM, R.string.settings_np_from, true),
        Choice(START_TAB, R.string.settings_start_tab,
            listOf(R.string.native_tab_home, R.string.native_tab_library, R.string.native_tab_files, R.string.native_tab_search),
            listOf("home", "library", "files", "search"), 0),
        Choice(LIST_ROWS, R.string.settings_list_rows, listOf(R.string.settings_size_normal, R.string.settings_rows_compact),
            listOf("normal", "compact"), 0),
        Bool(OPEN_NOW_PLAYING, R.string.settings_open_now_playing, true),
    )

    /** Text Size as a scale for type and line heights. */
    val TEXT_SCALES = listOf(0.85f, 1f, 1.2f, 1.45f)
    /** How many of [ALL] are Now Playing gestures (the rest sit directly in the Folkbox menu). */
    private const val GESTURES = 5
    /** The last [PLACED] of [ALL], and the Rockbox setting each one follows in Rockbox's menus. */
    private val PLACED = listOf(UNPLUG_MODE to "cuesheet support", UNPLUG_AUTORESUME to "cuesheet support",
        BT_AUTOPLAY to "cuesheet support",
        SLEEP_FADE to "keypress restarts sleeptimer", SOUND_PER_OUTPUT to "timestretch enabled", SHUFFLE_BY to "shuffle",
        PLAYLIST_DUPLICATES to "sort playlists")
    /** The [PLAYBACK] before [PLACED] go at the end of Playback Settings. */
    private const val PLAYBACK = 3
    /** Where in [ALL] the Panels menu's [PANEL_ITEMS] settings start. */
    private val PANELS = ALL.indexOfFirst { it.cfg == WHEEL }
    private const val PANEL_ITEMS = 4

    /** Theme Settings gets a Folkbox menu holding a Now Playing Gestures menu; Playback Settings gets the rating filter and Headset Multi-Press Time. */
    fun addMenu(root: RbMenuItem, lang: Map<String, String>, first: Int, settings: List<RbSetting>): RbMenuItem {
        val theme = lang["LANG_THEME_MENU"] ?: "Theme Settings"
        fun item(i: Int) = RbMenuItem(RbMenuItem.MT_SETTING, tr(ALL[i].title), first + i, null, null, emptyList())
        val gestures = RbMenuItem(RbMenuItem.MT_MENU, tr(R.string.settings_now_playing_gestures), -1, null, null,
            (0 until GESTURES).map(::item))
        val panels = RbMenuItem(RbMenuItem.MT_MENU, tr(R.string.settings_panels), -1, null, null,
            (PANELS until PANELS + PANEL_ITEMS).map(::item))
        val folkbox = RbMenuItem(RbMenuItem.MT_MENU, "Folkbox", -1, null, null,
            listOf(gestures) + (GESTURES until PANELS).map(::item) + panels +
                (PANELS + PANEL_ITEMS until ALL.size - PLACED.size - PLAYBACK).map(::item))
        val playback = lang["LANG_PLAYBACK"] ?: "Playback Settings"
        val playbackItems = (ALL.size - PLACED.size - PLAYBACK until ALL.size - PLACED.size).map(::item)
        // Manage Settings ends with Folkbox's backup and restore (Backup.kt): Rockbox has neither.
        val manage = lang["LANG_MANAGE_MENU"] ?: "Manage Settings"
        val manageItems = listOf(R.string.backup_create to llm.slop.folkbox.ui.BackupActions.BACKUP,
            R.string.backup_restore to llm.slop.folkbox.ui.BackupActions.RESTORE).map { (title, fn) ->
            RbMenuItem(RbMenuItem.MT_FUNCTION_CALL, tr(title), -1, fn, null, emptyList())
        }
        val after = PLACED.groupBy({ it.second }, { (cfg, _) -> item(ALL.indexOfFirst { it.cfg == cfg }) })
        fun place(m: RbMenuItem): RbMenuItem = if (!m.isMenu) m else RbMenuItem(m.type, m.text, m.setting, m.function, m.param,
            m.items.flatMap { i -> listOf(place(i)) + (settings.getOrNull(i.setting)?.cfg?.let { after[it] } ?: emptyList()) }, m.textFn)
        return place(RbMenuItem(root.type, root.text, root.setting, root.function, root.param,
            root.items.map { m ->
                if (m.isMenu && m.text == theme) RbMenuItem(m.type, m.text, m.setting, m.function, m.param, m.items + folkbox, m.textFn)
                else if (m.isMenu && m.text == playback) RbMenuItem(m.type, m.text, m.setting, m.function, m.param, m.items + playbackItems, m.textFn)
                else if (m.isMenu && m.text == manage) RbMenuItem(m.type, m.text, m.setting, m.function, m.param, m.items + manageItems, m.textFn)
                else m
            }, root.textFn))
    }
}
