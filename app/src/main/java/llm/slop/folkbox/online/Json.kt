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
package llm.slop.folkbox.online

/**
 * A small JSON reader for the online services' answers, in plain Kotlin so it
 * runs in unit tests and on the desktop (Android's org.json is a stub there).
 * Objects become [Map], arrays [List], numbers [Double], and null is null.
 */
object Json {
    class Error(msg: String) : Exception(msg)

    fun parse(text: String): Any? {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i != text.length) throw Error("trailing text at ${p.i}")
        return v
    }

    private class Parser(val s: String) {
        var i = 0

        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }

        fun value(): Any? {
            if (i >= s.length) throw Error("unexpected end")
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> if (c == '-' || c.isDigit()) num() else throw Error("unexpected '$c' at $i")
            }
        }

        fun word(w: String, v: Any?): Any? {
            if (!s.startsWith(w, i)) throw Error("bad literal at $i")
            i += w.length
            return v
        }

        fun num(): Double {
            val start = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] in ".eE+-")) i++
            return s.substring(start, i).toDoubleOrNull() ?: throw Error("bad number at $start")
        }

        fun str(): String {
            i++ // "
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw Error("unterminated string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) throw Error("unterminated escape")
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000c')
                            'n' -> sb.append('\n'); 'r' -> sb.append('\r'); 't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) throw Error("bad \\u escape")
                                sb.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> throw Error("bad escape \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        fun obj(): Map<String, Any?> {
            i++ // {
            val m = LinkedHashMap<String, Any?>()
            ws()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                ws()
                if (i >= s.length || s[i] != '"') throw Error("expected a key at $i")
                val k = str()
                ws()
                if (i >= s.length || s[i] != ':') throw Error("expected ':' at $i")
                i++
                ws()
                m[k] = value()
                ws()
                if (i >= s.length) throw Error("unterminated object")
                when (s[i++]) {
                    ',' -> continue
                    '}' -> return m
                    else -> throw Error("expected ',' or '}' at ${i - 1}")
                }
            }
        }

        fun arr(): List<Any?> {
            i++ // [
            val l = ArrayList<Any?>()
            ws()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                ws()
                l += value()
                ws()
                if (i >= s.length) throw Error("unterminated array")
                when (s[i++]) {
                    ',' -> continue
                    ']' -> return l
                    else -> throw Error("expected ',' or ']' at ${i - 1}")
                }
            }
        }
    }
}

// Lenient accessors: a missing or mistyped field is null, never an exception.
@Suppress("UNCHECKED_CAST")
internal fun Any?.obj(key: String): Map<String, Any?>? = (this as? Map<String, Any?>)?.get(key) as? Map<String, Any?>
@Suppress("UNCHECKED_CAST")
internal fun Any?.arr(key: String): List<Any?> = ((this as? Map<String, Any?>)?.get(key) as? List<Any?>).orEmpty()
@Suppress("UNCHECKED_CAST")
internal fun Any?.str(key: String): String? = ((this as? Map<String, Any?>)?.get(key) as? String)?.takeIf { it.isNotEmpty() }
@Suppress("UNCHECKED_CAST")
internal fun Any?.num(key: String): Double? = (this as? Map<String, Any?>)?.get(key) as? Double
@Suppress("UNCHECKED_CAST")
internal fun Any?.bool(key: String): Boolean = (this as? Map<String, Any?>)?.get(key) == true
