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
