// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.library.api

import com.pocketverse.core.database.api.GameEntry
import com.pocketverse.core.model.api.Platform
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryQueryTest {
    private fun game(title: String, played: Long? = null) =
        GameEntry(title, "id-$title", title, Platform.RENPY, "e", Instant.EPOCH, played?.let { Instant.ofEpochSecond(it) }, 0, 0, null)

    private val games = listOf(game("Zebra Quest", 100), game("apple Tale"), game("Mango Run", 300), game("Pineapple Days", 200))

    @Test
    fun `the default query changes nothing`() {
        assertTrue(LibraryQuery().isDefault)
        assertEquals(games, games.query(LibraryQuery()))
    }

    @Test
    fun `search matches any part of the title ignoring case and trims spaces`() {
        assertEquals(listOf("apple Tale", "Pineapple Days"), games.query(LibraryQuery(search = "  APPLE ")).map { it.title })
        assertEquals(emptyList<String>(), games.query(LibraryQuery(search = "nothing")).map { it.title })
    }

    @Test
    fun `name sort ignores case`() {
        assertEquals(listOf("apple Tale", "Mango Run", "Pineapple Days", "Zebra Quest"), games.query(LibraryQuery(sort = LibrarySort.NAME)).map { it.title })
    }

    @Test
    fun `recent sort puts the latest first and never played last`() {
        assertEquals(listOf("Mango Run", "Pineapple Days", "Zebra Quest", "apple Tale"), games.query(LibraryQuery(sort = LibrarySort.RECENT)).map { it.title })
    }

    @Test
    fun `search and sort combine`() {
        assertEquals(listOf("Pineapple Days", "apple Tale"), games.query(LibraryQuery("apple", LibrarySort.RECENT)).map { it.title })
    }
}
