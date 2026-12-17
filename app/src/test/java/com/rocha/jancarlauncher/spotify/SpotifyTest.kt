package com.rocha.jancarlauncher.spotify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyTest {

    @Test
    fun `pkce challenge segue o exemplo da RFC 7636`() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", SpotifyPkce.challenge(verifier))
    }

    @Test
    fun `url de autorizacao leva redirect, escopos e challenge`() {
        val url = SpotifyConfig.authorizeUrl("abc123", "desafio", "estado")
        assertTrue(url.startsWith("https://accounts.spotify.com/authorize?"))
        assertTrue(url.contains("client_id=abc123"))
        assertTrue(url.contains("redirect_uri=myacar%3A%2F%2Fspotify-callback"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("code_challenge=desafio"))
        assertTrue(url.contains("playlist-read-private"))
        assertTrue(url.contains("user-modify-playback-state"))
    }

    @Test
    fun `playlists sao lidas com nome capa e total`() {
        val json = """
            {"items":[
              {"id":"p1","name":"Favoritas","uri":"spotify:playlist:p1",
               "images":[{"url":"https://img/p1.jpg"}],"items":{"total":12}},
              {"id":"","name":"sem id"},
              {"id":"p2","name":"","uri":"","images":[],"items":{"total":0}}
            ]}
        """.trimIndent()
        val playlists = SpotifyJson.parsePlaylists(json)
        assertEquals(2, playlists.size)
        assertEquals("Favoritas", playlists[0].name)
        assertEquals("https://img/p1.jpg", playlists[0].imageUrl)
        assertEquals(12, playlists[0].trackCount)
        assertEquals("Playlist sem nome", playlists[1].name)
        assertEquals("spotify:playlist:p2", playlists[1].uri)
        assertNull(playlists[1].imageUrl)
    }

    @Test
    fun `musicas da playlist pulam faixa removida e juntam artistas`() {
        val json = """
            {"items":[
              {"item":{"id":"t1","name":"Musica Um","uri":"spotify:track:t1","duration_ms":200000,
                "artists":[{"name":"Ana"},{"name":"Beto"}],
                "album":{"images":[{"url":"https://img/t1.jpg"}]}}},
              {"item":null},
              {"item":{"name":"sem uri"}}
            ]}
        """.trimIndent()
        val tracks = SpotifyJson.parsePlaylistTracks(json)
        assertEquals(1, tracks.size)
        assertEquals("Musica Um", tracks[0].name)
        assertEquals("Ana, Beto", tracks[0].artists)
        assertEquals("https://img/t1.jpg", tracks[0].imageUrl)
    }

    @Test
    fun `tocando agora le musica estado e progresso`() {
        val json = """
            {"is_playing":true,"progress_ms":42000,
             "item":{"id":"t9","name":"Agora","uri":"spotify:track:t9","duration_ms":180000,
                     "artists":[{"name":"Cida"}],"album":{"images":[{"url":"https://img/t9.jpg"}]}}}
        """.trimIndent()
        val now = SpotifyJson.parseNowPlaying(json)
        assertTrue(now.isPlaying)
        assertEquals(42000L, now.progressMs)
        assertEquals("Agora", now.track?.name)
        assertEquals("Cida", now.track?.artists)
    }

    @Test
    fun `json quebrado nao quebra a tela`() {
        assertTrue(SpotifyJson.parsePlaylists("nada").isEmpty())
        assertTrue(SpotifyJson.parsePlaylistTracks("{}").isEmpty())
        assertNull(SpotifyJson.parseNowPlaying("").track)
    }
}
