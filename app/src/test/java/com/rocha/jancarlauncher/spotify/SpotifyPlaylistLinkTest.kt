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

    @Test fun listaSalva_idaEVolta() {
        val lista = listOf(SavedPlaylist("Deus", id), SavedPlaylist("Forró", "1234567890abcdefghij"))
        assertEquals(lista, SavedPlaylists.decode(SavedPlaylists.encode(lista)))
        assertEquals(emptyList<SavedPlaylist>(), SavedPlaylists.decode(null))
        assertEquals(emptyList<SavedPlaylist>(), SavedPlaylists.decode("linha quebrada"))
        assertEquals(emptyList<SavedPlaylist>(), SavedPlaylists.decode("Deus\tid-invalido!"))
        // Nome com tab/quebra de linha vira espaço e volta inteiro.
        val comQuebra = listOf(SavedPlaylist("Deus\tForró\n2026", id))
        assertEquals("Deus Forró 2026", SavedPlaylists.decode(SavedPlaylists.encode(comQuebra)).single().name)
    }

    @Test fun listaSalva_adicionarAtualizarRemover() {
        var lista = SavedPlaylists.upsert(emptyList(), SavedPlaylist("Deus", id))
        lista = SavedPlaylists.upsert(lista, SavedPlaylist("Forró", "1234567890abcdefghij"))
        // Mesmo nome atualiza o link, sem duplicar.
        lista = SavedPlaylists.upsert(lista, SavedPlaylist("deus", "abcdefghij1234567890"))
        assertEquals(2, lista.size)
        assertEquals("abcdefghij1234567890", lista.first { it.name == "deus" }.id)
        lista = SavedPlaylists.remove(lista, "1234567890abcdefghij")
        assertEquals(1, lista.size)
    }

    @Test fun playlistsPadrao_validasESemDuplicar() {
        assertEquals(8, DEFAULT_PLAYLISTS.size)
        assertEquals(8, DEFAULT_PLAYLISTS.map { it.id }.distinct().size)
        DEFAULT_PLAYLISTS.forEach {
            assertEquals(it.id, SpotifyPlaylistLink.playlistId(SpotifyPlaylistLink.webUrl(it.id)))
        }
        assertEquals(DEFAULT_PLAYLISTS, SavedPlaylists.decode(SavedPlaylists.encode(DEFAULT_PLAYLISTS)))
    }

    @Test fun montaUriEUrl() {
        assertEquals("spotify:playlist:$id", SpotifyPlaylistLink.spotifyUri(id))
        assertEquals("https://open.spotify.com/playlist/$id", SpotifyPlaylistLink.webUrl(id))
    }
}
