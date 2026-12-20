package me.hufman.androidautoidrive.road

import org.junit.Assert.*
import org.junit.Test

class RoadMusicTest {
    private data class Session(val pkg: String, val token: Int)
    private val spotify = Session("com.spotify.music", 1)
    private val other = Session("com.example.player", 2)

    @Test fun onlyExactSpotifySessionsAreEligibleInAndroidPriorityOrder() {
        val others = listOf(other, Session("com.spotify.music.fake", 3), Session("com.spotify", 4))
        assertNull(RoadMusic.spotify(others, Session::pkg))
        assertSame(spotify, RoadMusic.spotify(others + spotify + spotify.copy(token = 5), Session::pkg))
    }

    @Test fun commandRequiresTheDisplayedSessionToStillBeActive() {
        assertFalse(RoadMusic.sameSession(null, null))
        assertFalse(RoadMusic.sameSession(null, spotify.token))
        assertFalse(RoadMusic.sameSession(spotify.token, null))
        assertFalse(RoadMusic.sameSession(spotify.token, 5))
        assertTrue(RoadMusic.sameSession(spotify.token, spotify.copy().token))
    }

    @Test fun metadataIsSingleLineArtistFirstWithoutControlOrDirectionOverrides() {
        assertEquals("Björk · De Zee", RoadMusic.label("  Björk\u0000", "\u202e De\r\n\t Zee\u2028"))
        assertEquals("Titel", RoadMusic.label("\t", "Titel"))
        assertEquals("Artiest", RoadMusic.label("Artiest", null))
        assertEquals("", RoadMusic.label(null, null))
    }

    @Test fun labelBoundsBothFieldsWithoutSplittingEmoji() {
        val label = RoadMusic.label("a".repeat(500), "b".repeat(500))
        assertTrue(label.length <= 120)
        assertTrue(label.contains("a · b"))
        val emoji = RoadMusic.label(null, "🎵".repeat(150))
        assertTrue(emoji.isNotEmpty() && emoji.length <= 120)
        assertEquals("🎵".repeat(emoji.length / 2), emoji)
    }
}