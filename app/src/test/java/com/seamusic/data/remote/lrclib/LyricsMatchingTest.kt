package com.seamusic.data.remote.lrclib

import com.seamusic.domain.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsMatchingTest {

    @Test
    fun cleansFileNamesAndJunk() {
        val song = song(
            title = "01 - Watch the Sunrise (Official Lyric Video)",
            displayName = "01_-_Watch_the_Sunrise.mp3",
        )
        assertEquals("Watch the Sunrise", cleanTitle(song))
    }

    @Test
    fun fallsBackToFileNameWhenTagsLookLikeFileNames() {
        val song = song(
            title = "03_Track_Name.flac",
            displayName = "03_Track_Name.flac",
        )
        assertEquals("Track Name", cleanTitle(song))
    }

    @Test
    fun normalizesDiacriticsAndPunctuation() {
        assertEquals("cafe del mar", normalizeForMatch("Café del Mar!"))
    }

    @Test
    fun rejectsInstrumentalCandidates() {
        val candidate = track(instrumental = true, synced = "[00:01.00]x")
        assertNull(scoreCandidate(song(), candidate))
    }

    @Test
    fun scoresSyncedTitleArtistAndDuration() {
        val candidate = track(
            title = "Watch the Sunrise",
            artist = "Some Artist",
            album = "Some Album",
            duration = 200.0,
            synced = "[00:01.00]line",
        )
        val score = scoreCandidate(song(), candidate)
        assertNotNull(score)
        assertTrue(score!! > 100)
    }

    @Test
    fun prefersEnhancedAndCloseDuration() {
        val plain = track(title = "Watch the Sunrise", artist = "Some Artist", duration = 260.0, plain = "x")
        val synced = track(title = "Watch the Sunrise", artist = "Some Artist", duration = 201.0, synced = "[00:01.00]x")
        assertEquals(synced, pickBestCandidate(song(), listOf(plain, synced)))
    }

    @Test
    fun rejectsFarDurationWhenCloseCandidateExists() {
        val far = track(title = "Watch the Sunrise", artist = "Some Artist", duration = 400.0, synced = "[00:01.00]x")
        val close = track(title = "Watch the Sunrise", artist = "Some Artist", duration = 200.0, plain = "x")
        assertEquals(close, pickBestCandidate(song(), listOf(far, close)))
    }

    private fun song(
        title: String = "Watch the Sunrise",
        displayName: String = "Watch the Sunrise.mp3",
    ) = Song(
        id = 1L,
        title = title,
        artist = "Some Artist",
        artistId = 1L,
        album = "Some Album",
        albumId = 1L,
        durationMs = 200_000L,
        trackNumber = 1,
        year = 2020,
        dateAddedSeconds = 0L,
        sizeBytes = 0L,
        relativePath = "Music/$displayName",
        displayName = displayName,
        mimeType = "audio/mpeg",
    )

    private fun track(
        title: String = "Watch the Sunrise",
        artist: String = "Some Artist",
        album: String = "Some Album",
        duration: Double? = 200.0,
        instrumental: Boolean = false,
        synced: String? = null,
        plain: String? = null,
    ) = LrclibTrack(
        id = 1L,
        trackName = title,
        artistName = artist,
        albumName = album,
        duration = duration,
        instrumental = instrumental,
        plainLyrics = plain,
        syncedLyrics = synced,
    )
}
