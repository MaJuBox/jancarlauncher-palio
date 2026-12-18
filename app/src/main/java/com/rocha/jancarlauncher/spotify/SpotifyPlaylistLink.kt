package com.rocha.jancarlauncher.spotify

/**
 * Link da playlist colado pela dona (fluxo sem Client ID/cadastro de desenvolvedor, decisão da
 * Mayra em 2026-12-17): aceita o link de compartilhar do Spotify e a URI dele, e normaliza para
 * abrir direto no app do Spotify.
 */
object SpotifyPlaylistLink {
    private val ID = Regex("[A-Za-z0-9]{10,}")
    private val HTTPS = Regex(
        """^https?://open\.spotify\.com/(?:intl-[a-z]{2}(?:-[a-z]{2})?/)?(?:embed/)?playlist/([A-Za-z0-9]{10,})(?:[/?#].*)?$""",
        RegexOption.IGNORE_CASE,
    )
    private val URI = Regex(
        """^spotify:(?:user:[^:]+:)?playlist:([A-Za-z0-9]{10,})(?::play)?$""",
        RegexOption.IGNORE_CASE,
    )

    /** ID da playlist a partir do texto colado; `null` se não for link/URI de playlist do Spotify. */
    fun playlistId(text: String): String? {
        val clean = text.trim()
        val id = HTTPS.matchEntire(clean)?.groupValues?.get(1)
            ?: URI.matchEntire(clean)?.groupValues?.get(1)
            ?: return null
        return id.takeIf { ID.matches(it) }
    }

    /** URI que abre a playlist no app do Spotify. */
    fun spotifyUri(playlistId: String): String = "spotify:playlist:$playlistId"

    /** Link web da playlist (reserva, se o app não aceitar a URI). */
    fun webUrl(playlistId: String): String = "https://open.spotify.com/playlist/$playlistId"
}

/** Uma playlist salva pela dona: nome que ela deu + ID do link colado. */
data class SavedPlaylist(val name: String, val id: String)

/** Lista de playlists salvas, guardada como texto simples (nome TAB id por linha). */
object SavedPlaylists {
    fun encode(playlists: List<SavedPlaylist>): String =
        playlists.joinToString("\n") { "${it.name.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')}\t${it.id}" }

    fun decode(text: String?): List<SavedPlaylist> =
        text.orEmpty().lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 2) return@mapNotNull null
            val name = parts[0].trim()
            val id = parts[1].trim()
            if (name.isEmpty() || SpotifyPlaylistLink.playlistId(SpotifyPlaylistLink.spotifyUri(id)) != id) {
                null
            } else {
                SavedPlaylist(name, id)
            }
        }

    /** Adiciona ou atualiza pelo nome (sem duplicar a mesma playlist). */
    fun upsert(playlists: List<SavedPlaylist>, playlist: SavedPlaylist): List<SavedPlaylist> =
        playlists.filterNot { it.id == playlist.id || it.name.equals(playlist.name, ignoreCase = true) } + playlist

    fun remove(playlists: List<SavedPlaylist>, id: String): List<SavedPlaylist> =
        playlists.filterNot { it.id == id }
}
