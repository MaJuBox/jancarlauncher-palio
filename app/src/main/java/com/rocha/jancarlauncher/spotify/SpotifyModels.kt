package com.rocha.jancarlauncher.spotify

import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64

/** Playlist da usuária no Spotify (Web API `GET /me/playlists`). */
data class SpotifyPlaylist(
    val id: String,
    val name: String,
    val uri: String,
    val imageUrl: String?,
    val trackCount: Int,
)

/** Música de uma playlist ou a que está tocando agora. */
data class SpotifyTrack(
    val id: String?,
    val name: String,
    val uri: String,
    val artists: String,
    val imageUrl: String?,
    val durationMs: Long,
)

/** Estado do player (`GET /me/player/currently-playing`); [track] null = nada tocando. */
data class SpotifyNowPlaying(
    val track: SpotifyTrack?,
    val isPlaying: Boolean,
    val progressMs: Long,
)

/** Erros da integração, já com mensagem curta em português simples para a tela. */
sealed class SpotifyError(val message: String) {
    class NoClientId : SpotifyError("Falta o código do Spotify (Client ID). Cole ele abaixo para ligar.")
    class NotLoggedIn : SpotifyError("Faça login no Spotify para ver suas playlists.")
    class NoActiveDevice : SpotifyError(
        "O Spotify não está aberto no tablet. Toque em \"Abrir o Spotify\", dê play uma vez lá e volte aqui."
    )
    class PremiumRequired : SpotifyError("Essa função pede Spotify Premium.")
    class Forbidden(detail: String?) : SpotifyError(
        "O Spotify não liberou isso. Playlist que você só segue (de outra pessoa) não abre as músicas " +
            "aqui dentro — só as suas e as colaborativas." + (detail?.let { " ($it)" } ?: "")
    )
    class Network : SpotifyError("Sem internet ou o Spotify não respondeu. Confira a conexão e tente de novo.")
    class Http(val code: Int, detail: String?) : SpotifyError(
        "O Spotify respondeu com erro $code" + (detail?.let { ": $it" } ?: ".")
    )
}

sealed interface SpotifyResult<out T> {
    data class Ok<T>(val value: T) : SpotifyResult<T>
    data class Err(val error: SpotifyError) : SpotifyResult<Nothing>
}

/** Leitura das respostas JSON da Web API — funções puras, testáveis sem Android. */
object SpotifyJson {
    fun parsePlaylists(json: String): List<SpotifyPlaylist> = runCatching {
        val items = JSONObject(json).optJSONArray("items") ?: return emptyList()
        (0 until items.length()).mapNotNull { i ->
            val o = items.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SpotifyPlaylist(
                id = id,
                name = o.optString("name").ifBlank { "Playlist sem nome" },
                uri = o.optString("uri").ifBlank { "spotify:playlist:$id" },
                imageUrl = firstImage(o),
                // API atual (fev/2026): "items.total"; formato antigo: "tracks.total".
                trackCount = o.optJSONObject("items")?.optInt("total", 0)
                    ?: o.optJSONObject("tracks")?.optInt("total", 0) ?: 0,
            )
        }
    }.getOrDefault(emptyList())

    fun parsePlaylistTracks(json: String): List<SpotifyTrack> = runCatching {
        val items = JSONObject(json).optJSONArray("items") ?: return emptyList()
        (0 until items.length()).mapNotNull { i ->
            // API atual (fev/2026): items[].item; formato antigo: items[].track. Episódio/removida: pula.
            val entry = items.optJSONObject(i) ?: return@mapNotNull null
            val t = entry.optJSONObject("item") ?: entry.optJSONObject("track") ?: return@mapNotNull null
            parseTrack(t)
        }
    }.getOrDefault(emptyList())

    fun parseNowPlaying(json: String): SpotifyNowPlaying = runCatching {
        val o = JSONObject(json)
        val item = o.optJSONObject("item")
        SpotifyNowPlaying(
            track = item?.let(::parseTrack),
            isPlaying = o.optBoolean("is_playing", false),
            progressMs = o.optLong("progress_ms", 0L),
        )
    }.getOrDefault(SpotifyNowPlaying(null, false, 0L))

    fun parseTrack(t: JSONObject): SpotifyTrack? {
        val uri = t.optString("uri").takeIf { it.isNotBlank() } ?: return null
        val artists = t.optJSONArray("artists")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }
                .joinToString(", ")
        }.orEmpty()
        return SpotifyTrack(
            id = t.optString("id").takeIf { it.isNotBlank() },
            name = t.optString("name").ifBlank { "Música sem nome" },
            uri = uri,
            artists = artists,
            imageUrl = t.optJSONObject("album")?.let(::firstImage),
            durationMs = t.optLong("duration_ms", 0L),
        )
    }

    private fun firstImage(o: JSONObject): String? {
        val images = o.optJSONArray("images") ?: return null
        // A primeira imagem é a maior; se faltar, tenta as seguintes.
        for (i in 0 until images.length()) {
            val url = images.optJSONObject(i)?.optString("url")
            if (!url.isNullOrBlank()) return url
        }
        return null
    }
}

/** PKCE (RFC 7636) do login OAuth — sem segredo de cliente no app. */
object SpotifyPkce {
    fun verifier(random: ByteArray): String = base64Url(random)

    fun challenge(verifier: String): String =
        base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    fun base64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

object SpotifyConfig {
    /** Volta do login: precisa estar cadastrado igualzinho no painel de desenvolvedor do Spotify. */
    const val REDIRECT_URI = "myacar://spotify-callback"
    const val PACKAGE = "com.spotify.music"
    const val SCOPES =
        "playlist-read-private playlist-read-collaborative user-read-playback-state " +
            "user-modify-playback-state user-read-currently-playing"

    fun authorizeUrl(clientId: String, challenge: String, state: String): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        return "https://accounts.spotify.com/authorize" +
            "?client_id=${enc(clientId)}" +
            "&response_type=code" +
            "&redirect_uri=${enc(REDIRECT_URI)}" +
            "&code_challenge_method=S256" +
            "&code_challenge=${enc(challenge)}" +
            "&state=${enc(state)}" +
            "&scope=${enc(SCOPES)}"
    }
}
