package com.seamusic.data.local.db

import com.seamusic.data.local.db.entity.SongEntity
import com.seamusic.data.local.db.model.AlbumSummary
import com.seamusic.data.local.db.model.ArtistSummary
import com.seamusic.data.local.db.model.PlaylistSummary
import com.seamusic.domain.model.Album
import com.seamusic.domain.model.Artist
import com.seamusic.domain.model.Playlist
import com.seamusic.domain.model.Song

fun SongEntity.toDomain(): Song = Song(
    id = id,
    title = titleOverride ?: title,
    artist = artistOverride ?: artist,
    artistId = artistId,
    album = albumOverride ?: album,
    albumId = albumId,
    durationMs = durationMs,
    trackNumber = trackNumber,
    year = year,
    dateAddedSeconds = dateAddedSeconds,
    sizeBytes = sizeBytes,
    relativePath = relativePath,
    displayName = displayName,
    mimeType = mimeType,
    isFavorite = isFavorite,
)

fun AlbumSummary.toDomain(): Album = Album(
    id = id,
    title = title,
    artist = artist,
    year = year,
    trackCount = trackCount,
)

fun ArtistSummary.toDomain(): Artist = Artist(
    id = id,
    name = name,
    albumCount = albumCount,
    trackCount = trackCount,
)

fun PlaylistSummary.toDomain(): Playlist = Playlist(
    id = id,
    name = name,
    trackCount = trackCount,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
