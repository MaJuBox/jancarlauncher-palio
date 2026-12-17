package com.rocha.jancarlauncher.spotify

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Cliente da Spotify Web API (só HttpURLConnection, sem dependência nova).
 *
 * Quem toca a música é o app do Spotify em segundo plano — o Mya Car lista as playlists e manda os comandos
 * (tocar/pausar/próxima/anterior) pela API oficial, o que pede Premium para escolher música e controlar.
 * Vídeo/Canvas o Spotify não libera para outros apps: a tela mostra a capa grande e oferece abrir no Spotify.
 */
class SpotifyApi(private val auth: SpotifyAuth) {

    /** Troca o código do login pelos tokens (PKCE, sem segredo). */
    suspend fun exchangeCode(code: String): SpotifyResult<Unit> = tokenRequest(
        mapOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to SpotifyConfig.REDIRECT_URI,
            "client_id" to auth.clientId,
            "code_verifier" to (auth.codeVerifier ?: return SpotifyResult.Err(SpotifyError.NotLoggedIn())),
        )
    )

    suspend fun playlists(): SpotifyResult<List<SpotifyPlaylist>> =
        get("/me/playlists?limit=50") { SpotifyJson.parsePlaylists(it) }

    suspend fun playlistTracks(playlistId: String): SpotifyResult<List<SpotifyTrack>> =
        get("/playlists/${enc(playlistId)}/items?limit=50") { SpotifyJson.parsePlaylistTracks(it) }

    suspend fun nowPlaying(): SpotifyResult<SpotifyNowPlaying> =
        get("/me/player/currently-playing", allowNoContent = true) {
            if (it.isBlank()) SpotifyNowPlaying(null, false, 0L) else SpotifyJson.parseNowPlaying(it)
        }

    /** Toca uma música dentro da playlist (mantém a fila da playlist); sem playlist, toca a música solta. */
    suspend fun play(track: SpotifyTrack, playlist: SpotifyPlaylist?): SpotifyResult<Unit> {
        val body = JSONObject()
        if (playlist != null) {
            body.put("context_uri", playlist.uri)
            body.put("offset", JSONObject().put("uri", track.uri))
        } else {
            body.put("uris", org.json.JSONArray().put(track.uri))
        }
        return command("PUT", "/me/player/play", body.toString())
    }

    suspend fun resume(): SpotifyResult<Unit> = command("PUT", "/me/player/play", null)
    suspend fun pause(): SpotifyResult<Unit> = command("PUT", "/me/player/pause", null)
    suspend fun next(): SpotifyResult<Unit> = command("POST", "/me/player/next", null)
    suspend fun previous(): SpotifyResult<Unit> = command("POST", "/me/player/previous", null)

    // --- infra ---

    private suspend fun <T> get(
        path: String,
        allowNoContent: Boolean = false,
        parse: (String) -> T,
    ): SpotifyResult<T> = withContext(Dispatchers.IO) {
        when (val r = request("GET", path, null)) {
            is Raw.Ok -> SpotifyResult.Ok(parse(r.body))
            is Raw.NoContent ->
                if (allowNoContent) SpotifyResult.Ok(parse("")) else SpotifyResult.Err(SpotifyError.Network())
            is Raw.Fail -> SpotifyResult.Err(r.error)
        }
    }

    private suspend fun command(method: String, path: String, jsonBody: String?): SpotifyResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val r = request(method, path, jsonBody)) {
                is Raw.Ok, is Raw.NoContent -> SpotifyResult.Ok(Unit)
                is Raw.Fail -> SpotifyResult.Err(r.error)
            }
        }

    private sealed interface Raw {
        data class Ok(val body: String) : Raw
        data object NoContent : Raw
        data class Fail(val error: SpotifyError) : Raw
    }

    /** Uma chamada à API com token válido (renova antes se venceu; se tomar 401, renova e tenta 1 vez). */
    private fun request(method: String, path: String, jsonBody: String?): Raw {
        if (auth.clientId.isEmpty()) return Raw.Fail(SpotifyError.NoClientId())
        var token = auth.validAccessToken() ?: refresh() ?: return Raw.Fail(SpotifyError.NotLoggedIn())
        var raw = call(method, path, jsonBody, token)
        if (raw is Raw.Fail && raw.error is SpotifyError.Http && raw.error.code == 401) {
            token = refresh() ?: return Raw.Fail(SpotifyError.NotLoggedIn())
            raw = call(method, path, jsonBody, token)
        }
        return raw
    }

    private fun call(method: String, path: String, jsonBody: String?, token: String): Raw {
        return try {
            val c = (URL(API_BASE + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                if (jsonBody != null) c.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
                when (val code = c.responseCode) {
                    in 200..299 -> {
                        val body = if (code == 204) "" else c.inputStream.bufferedReader().readText()
                        if (body.isBlank()) Raw.NoContent else Raw.Ok(body)
                    }
                    403 -> {
                        // 403 nem sempre é Premium: em modo de desenvolvimento, playlist que a usuária só
                        // segue (não é dona nem colaboradora) também responde 403 nas músicas.
                        val detail = runCatching {
                            JSONObject(c.errorStream?.bufferedReader()?.readText().orEmpty())
                                .optJSONObject("error")?.optString("message")
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                        Raw.Fail(SpotifyError.Forbidden(detail))
                    }
                    404 -> Raw.Fail(SpotifyError.NoActiveDevice())
                    else -> {
                        val detail = runCatching {
                            JSONObject(c.errorStream?.bufferedReader()?.readText().orEmpty())
                                .optJSONObject("error")?.optString("message")
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                        Raw.Fail(SpotifyError.Http(code, detail))
                    }
                }
            } finally {
                c.disconnect()
            }
        } catch (_: IOException) {
            Raw.Fail(SpotifyError.Network())
        }
    }

    /** Renova o access token com o refresh token guardado; devolve o novo ou null (precisa logar de novo). */
    private fun refresh(): String? {
        val refreshToken = auth.refreshToken() ?: return null
        val form = mapOf(
            "grant_type" to "refresh_token",
            "refresh_token" to refreshToken,
            "client_id" to auth.clientId,
        )
        val result = tokenCall(form) ?: return null
        auth.saveTokens(result.first, result.second, result.third)
        return result.first
    }

    private suspend fun tokenRequest(form: Map<String, String>): SpotifyResult<Unit> =
        withContext(Dispatchers.IO) {
            if (auth.clientId.isEmpty()) return@withContext SpotifyResult.Err(SpotifyError.NoClientId())
            val result = tokenCall(form)
                ?: return@withContext SpotifyResult.Err(SpotifyError.Http(400, "login não confirmado, tente de novo"))
            auth.saveTokens(result.first, result.second, result.third)
            SpotifyResult.Ok(Unit)
        }

    /** POST em accounts.spotify.com/api/token; (access, refresh?, expiresIn) ou null. */
    private fun tokenCall(form: Map<String, String>): Triple<String, String?, Long>? {
        return try {
            val body = form.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
            val c = (URL("https://accounts.spotify.com/api/token").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            try {
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (c.responseCode !in 200..299) return null
                val o = JSONObject(c.inputStream.bufferedReader().readText())
                val access = o.optString("access_token").takeIf { it.isNotBlank() } ?: return null
                Triple(access, o.optString("refresh_token").takeIf { it.isNotBlank() }, o.optLong("expires_in", 3600L))
            } finally {
                c.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private companion object {
        const val API_BASE = "https://api.spotify.com/v1"
    }
}
