package com.rocha.jancarlauncher.spotify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpotifyPlaylistLinkTest {
    private val id = "37i9dQZF1DXcBWIGoYBM5M"

    @Test fun aceitaLinkDeCompartilhar() {
        assertEquals(id, SpotifyPlaylistLink.playlistId("https://open.spotify.com/playlist/$id?si=abc123"))
        assertEquals(id, SpotifyPlaylistLink.playlistId("https://open.spotify.com/intl-pt/playlist/$id"))
        assertEquals(id, SpotifyPlaylistLink.playlistId("  https://open.spotify.com/playlist/$id  "))
    }

    @Test fun aceitaUri() {
        assertEquals(id, SpotifyPlaylistLink.playlistId("spotify:playlist:$id"))
        assertEquals(id, SpotifyPlaylistLink.playlistId("spotify:user:mayra:playlist:$id"))
    }

    @Test fun rejeitaOutrosLinks() {
        assertNull(SpotifyPlaylistLink.playlistId(""))
        assertNull(SpotifyPlaylistLink.playlistId("https://open.spotify.com/track/$id"))
        assertNull(SpotifyPlaylistLink.playlistId("https://example.com/playlist/$id"))
        assertNull(SpotifyPlaylistLink.playlistId("minha playlist favorita"))
    }

    @Test fun montaUriEUrl() {
        assertEquals("spotify:playlist:$id", SpotifyPlaylistLink.spotifyUri(id))
        assertEquals("https://open.spotify.com/playlist/$id", SpotifyPlaylistLink.webUrl(id))
    }
}
