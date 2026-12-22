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

import llm.slop.folkbox.FolkboxSettings
import llm.slop.folkbox.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every setting Folkbox uses, and every action of Rockbox's Settings menu that Folkbox does,
 * has exactly one place in the Native interface's settings. A new setting fails this until
 * it's given one (docs/native-ui-plan.md, Phase 1).
 */
class NativeSettingsMapTest {
    private val json = Json.parse(File("src/main/assets/rockbox_settings.json").readText()) as Map<*, *>
    private val settings = json["settings"] as List<*>
    private val langNames = json["lang_names"] as List<*>

    private val live: Set<String> = SettingsStore.ENGINE_IDS.keys + SettingsStore.PLAYER_SETTINGS + SettingsStore.VOICE_SETTINGS

    private fun langOf(text: Any?): String? = ((text as? Map<*, *>)?.get("lang") as? Number)?.toInt()?.let { langNames[it] as String }

    /** The menu's settings (by .cfg name) and actions (by key). */
    private fun walk(m: Map<*, *>, cfgs: MutableList<String>, actions: MutableList<String>) {
        for (o in (m["items"] as? List<*>).orEmpty()) {
            val it = o as Map<*, *>
            when ((it["type"] as Number).toInt()) {
                0 -> walk(it, cfgs, actions)
                1, 2 -> {
                    val i = (it["setting"] as Number).toInt()
                    (settings[i] as Map<*, *>)["cfg"]?.let { c -> cfgs += c as String }
                }
                else -> NativeSettingsMap.keyOf(it["function"] as String?, it["param"] as String?, it["text_fn"] as String?) {
                    langOf(it["text"])
                }?.let { k -> actions += k }
            }
        }
    }

    private val mapped = NativeSettingsMap.GROUPS.flatMap { g -> g.sections.flatMap { it.rows } }

    @Test fun everyUsedSettingHasOnePlace() {
        val cfgs = mutableListOf<String>(); val actions = mutableListOf<String>()
        walk(json["menu"] as Map<*, *>, cfgs, actions)
        val folkbox = (FolkboxSettings.ALL + FolkboxSettings.NATIVE_ONLY).map { it.cfg }
        val wanted = (cfgs.filter { it in live && it !in SettingsStore.MEDIA_VOLUME } + folkbox + "volume").toSet()
        val have = mapped.filterIsInstance<NativeSettingsMap.Setting>().map { it.cfg }
        assertEquals("settings placed twice", emptyList<String>(), have.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
        assertEquals("settings with no place", emptyList<String>(), (wanted - have.toSet()).toList())
        assertEquals("placed settings Folkbox doesn't use", emptyList<String>(), (have.toSet() - wanted).toList())
    }

    @Test fun everyActionHasOnePlace() {
        val cfgs = mutableListOf<String>(); val actions = mutableListOf<String>()
        walk(json["menu"] as Map<*, *>, cfgs, actions)
        val have = mapped.filterIsInstance<NativeSettingsMap.Action>().map { it.key }
        assertEquals("actions placed twice", emptyList<String>(), have.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
        // Folkbox's own items (FolkboxSettings.addMenu) aren't in Rockbox's menu JSON.
        val folkbox = setOf(llm.slop.folkbox.ui.BackupActions.BACKUP, llm.slop.folkbox.ui.BackupActions.RESTORE)
        val wanted = actions.toSet() - NativeSettingsMap.NOT_AVAILABLE + folkbox
        assertEquals("actions with no place", emptyList<String>(), (wanted - have.toSet()).toList())
        assertEquals("placed actions not in Rockbox's menu", emptyList<String>(), (have.toSet() - wanted).toList())
    }

    @Test fun dependenciesAreInTheSameGroup() {
        for (g in NativeSettingsMap.GROUPS) {
            val cfgs = g.sections.flatMap { it.rows }.filterIsInstance<NativeSettingsMap.Setting>().map { it.cfg }.toSet()
            for (r in g.sections.flatMap { it.rows }) r.dep?.let { assertTrue("${g.id}: $it", it in cfgs) }
        }
    }

    /** Just enough JSON for the settings file: objects, arrays, strings, numbers, true/false/null. */
    private object Json {
        fun parse(s: String): Any? = P(s).value()
        private class P(val s: String) {
            var i = 0
            fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
            fun value(): Any? {
                ws()
                return when (s[i]) {
                    '{' -> obj()
                    '[' -> arr()
                    '"' -> str()
                    't' -> { i += 4; true }
                    'f' -> { i += 5; false }
                    'n' -> { i += 4; null }
                    else -> num()
                }
            }
            fun obj(): Map<String, Any?> {
                val m = LinkedHashMap<String, Any?>(); i++
                ws(); if (s[i] == '}') { i++; return m }
                while (true) {
                    ws(); val k = str(); ws(); i++ // ':'
                    m[k] = value(); ws()
                    if (s[i++] == '}') return m
                }
            }
            fun arr(): List<Any?> {
                val l = ArrayList<Any?>(); i++
                ws(); if (s[i] == ']') { i++; return l }
                while (true) {
                    l += value(); ws()
                    if (s[i++] == ']') return l
                }
            }
            fun str(): String {
                val b = StringBuilder(); i++
                while (s[i] != '"') {
                    if (s[i] == '\\') {
                        i++
                        when (val c = s[i]) {
                            'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r')
                            'b' -> b.append('\b'); 'f' -> b.append('\u000c')
                            'u' -> { b.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }
                            else -> b.append(c)
                        }
                    } else b.append(s[i])
                    i++
                }
                i++
                return b.toString()
            }
            fun num(): Number {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                val t = s.substring(st, i)
                return if (t.any { it in ".eE" }) t.toDouble() else t.toLong()
            }
        }
    }
}
