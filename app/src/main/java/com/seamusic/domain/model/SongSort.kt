package com.seamusic.domain.model

/** How the flat song list is ordered. Persisted as a setting default. */
enum class SongSort {
    Title,
    Artist,
    Album,
    DateAdded,
    Duration,
    ;

    companion object {
        fun fromKey(key: String?): SongSort =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: Title
    }
}
