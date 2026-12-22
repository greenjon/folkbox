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
package llm.slop.folkbox

import llm.slop.folkbox.ShuffleBy.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShuffleByTest {
    private class Song(val key: Key)
    private fun song(artist: String, album: String, year: Int, disc: Int, track: Int) = Song(Key(artist, album, year, disc, track, "$track"))

    /** Three artists with two albums each (the later album first in the list), two discs of two songs. */
    private val songs = listOf("a", "b", "c").flatMap { ar -> listOf(2 to 2001, 1 to 1999).flatMap { (al, year) ->
        listOf(2, 1).flatMap { d -> listOf(2, 1).map { t -> song(ar, "$ar$al", year, d, t) } } } }

    private fun order(kind: Int, list: List<Song>, first: Song?, seed: Int) = ShuffleBy.order(kind, list, first, Random(seed)) { it.key }
    private fun <T> runs(l: List<T>) = l.filterIndexed { i, x -> i == 0 || l[i - 1] != x }

    @Test fun everySongComesOnce() {
        for (kind in 0..3) for (seed in 0..20) for (first in listOf(null, songs[5])) {
            val o = order(kind, songs, first, seed)
            assertEquals(songs.size, o.size); assertEquals(songs.toSet(), o.toSet())
        }
        for (kind in 0..3) assertTrue(order(kind, emptyList(), null, 1).isEmpty())
    }

    @Test fun albumsStayWholeAndInOrder() {
        val seen = mutableSetOf<List<String>>()
        for (seed in 0..20) {
            val o = order(ShuffleBy.ALBUMS, songs, null, seed)
            val albums = runs(o.map { it.key.album })
            assertEquals(6, albums.size); seen += albums
            for (al in albums) assertEquals(listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2), o.filter { it.key.album == al }.map { it.key.disc to it.key.track })
        }
        assertTrue("albums are mixed", seen.size > 5)
    }

    @Test fun artistsPlayTheirAlbumsByYear() {
        for (seed in 0..20) {
            val o = order(ShuffleBy.ARTISTS, songs, null, seed)
            assertEquals(3, runs(o.map { it.key.artist }).size)
            for (ar in listOf("a", "b", "c")) assertEquals(listOf("${ar}1", "${ar}2"), runs(o.filter { it.key.artist == ar }.map { it.key.album }))
        }
    }

    @Test fun thePlayingAlbumComesFirstAndKeepsItsPlace() {
        val playing = songs.first { it.key.album == "b2" && it.key.disc == 1 && it.key.track == 2 }
        for (seed in 0..20) {
            val o = order(ShuffleBy.ALBUMS, songs, playing, seed)
            assertEquals(1, o.indexOf(playing)); assertTrue(o.take(4).all { it.key.album == "b2" })
            val a = order(ShuffleBy.ARTISTS, songs, playing, seed)
            assertEquals(5, a.indexOf(playing)); assertTrue(a.take(8).all { it.key.artist == "b" })
            assertEquals(playing, order(ShuffleBy.SONGS, songs, playing, seed).first())
            assertEquals(playing, order(ShuffleBy.SPREAD, songs, playing, seed).first())
        }
    }

    @Test fun spreadKeepsAnArtistApartWhenItCan() {
        for (seed in 0..200) {
            // 4 of 7 is the most one artist can have and still never repeat.
            val tight = List(4) { song("x", "x", 0, 0, it) } + List(3) { song("y$it", "y", 0, 0, it) }
            for (l in listOf(songs, tight)) {
                val o = order(ShuffleBy.SPREAD, l, null, seed).map { it.key.artist }
                assertEquals("seed $seed: $o", o.size, runs(o).size)
            }
            // The playing song counts too: x x y y y starting from y has one way only.
            val l = List(2) { song("x", "x", 0, 0, it) } + List(3) { song("y", "y", 0, 0, it) }
            assertEquals("yxyxy", order(ShuffleBy.SPREAD, l, l.last(), seed).joinToString("") { it.key.artist })
        }
    }

    @Test fun spreadCopesWithOneArtistMostly() {
        val l = List(3000) { song("x", "x", 0, 0, it) } + List(20) { song("y", "y", 0, 0, it) }
        val o = order(ShuffleBy.SPREAD, l, null, 3).map { it.key.artist }
        assertEquals(3020, o.size)
        assertTrue("no y is wasted beside another", o.zipWithNext().none { (a, b) -> a == "y" && b == "y" })
    }

    @Test fun aBookmarkFindsItsSongInsideItsAlbum() {
        for (seed in 0..20) {
            val (o, i) = PlaylistRules.bookmarkLayout(songs, 9, true, Random(seed), ShuffleBy.ALBUMS) { it.key }
            assertTrue(o[i] === songs[9])
        }
    }
}
