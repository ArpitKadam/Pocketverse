// SPDX-License-Identifier: GPL-3.0-only
package com.pocketverse.feature.library.api

import com.pocketverse.core.database.api.GameEntry

/** How a library is ordered. [UNSORTED] keeps the order the database gives. */
enum class LibrarySort(val label: String) {
    UNSORTED("Unsorted"),
    NAME("Name (A to Z)"),
    RECENT("Recently played"),
}

/** What the player typed into search and chose in sort. Applies to one library view; nothing is stored. */
data class LibraryQuery(val search: String = "", val sort: LibrarySort = LibrarySort.UNSORTED) {
    val isDefault: Boolean get() = search.isBlank() && sort == LibrarySort.UNSORTED
}

/** Filters by a case-insensitive match on the title, then sorts. Games never played go last under [LibrarySort.RECENT]. */
fun List<GameEntry>.query(q: LibraryQuery): List<GameEntry> {
    val term = q.search.trim()
    val found = if (term.isEmpty()) this else filter { it.title.contains(term, ignoreCase = true) }
    return when (q.sort) {
        LibrarySort.UNSORTED -> found
        LibrarySort.NAME -> found.sortedBy { it.title.lowercase() }
        LibrarySort.RECENT -> found.sortedWith(compareByDescending<GameEntry> { it.lastPlayedAt != null }.thenByDescending { it.lastPlayedAt })
    }
}
