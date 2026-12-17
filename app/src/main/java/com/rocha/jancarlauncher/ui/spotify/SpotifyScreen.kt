package com.rocha.jancarlauncher.ui.spotify

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.media.NowPlayingHandle
import com.rocha.jancarlauncher.spotify.SpotifyApi
import com.rocha.jancarlauncher.spotify.SpotifyAuth
import com.rocha.jancarlauncher.spotify.SpotifyCallbackBus
import com.rocha.jancarlauncher.spotify.SpotifyConfig
import com.rocha.jancarlauncher.spotify.SpotifyError
import com.rocha.jancarlauncher.spotify.SpotifyNowPlaying
import com.rocha.jancarlauncher.spotify.SpotifyPlaylist
import com.rocha.jancarlauncher.spotify.SpotifyResult
import com.rocha.jancarlauncher.spotify.SpotifyTrack
import com.rocha.jancarlauncher.ui.builtin.BuiltinBody
import com.rocha.jancarlauncher.ui.builtin.BuiltinButton
import com.rocha.jancarlauncher.ui.builtin.BuiltinCaption
import com.rocha.jancarlauncher.ui.builtin.BuiltinCard
import com.rocha.jancarlauncher.ui.builtin.BuiltinRow
import com.rocha.jancarlauncher.ui.builtin.BuiltinScreen
import com.rocha.jancarlauncher.ui.builtin.BuiltinTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val SpotifyGreen = Color(0xFF1DB954)

/**
 * Spotify dentro do Mya Car: playlists da usuária, escolher a música sem sair do app, capa grande do que está
 * tocando e play/pause/próxima/anterior. Quem toca é o app do Spotify em segundo plano (regra do Spotify);
 * os comandos vão pela Web API oficial (Premium) e, como reserva, pela sessão de mídia do Android
 * ([nowPlaying], o mesmo cartão da Home). Vídeo/Canvas o Spotify não libera para outros apps: capa grande
 * com fundo animado aqui e botão para abrir no Spotify.
 */
@Composable
fun SpotifyRoute(nowPlaying: NowPlayingHandle, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { SpotifyAuth(context) }
    val api = remember { SpotifyApi(auth) }

    var clientIdInput by remember { mutableStateOf(auth.clientId) }
    var loggedIn by remember { mutableStateOf(auth.isLoggedIn) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf<List<SpotifyPlaylist>>(emptyList()) }
    var openPlaylist by remember { mutableStateOf<SpotifyPlaylist?>(null) }
    var tracks by remember { mutableStateOf<List<SpotifyTrack>>(emptyList()) }
    var now by remember { mutableStateOf<SpotifyNowPlaying?>(null) }

    fun showError(e: SpotifyError) {
        status = e.message
        if (e is SpotifyError.NotLoggedIn) loggedIn = false
    }

    fun loadPlaylists() {
        scope.launch {
            busy = true
            when (val r = api.playlists()) {
                is SpotifyResult.Ok -> { playlists = r.value; status = null }
                is SpotifyResult.Err -> showError(r.error)
            }
            busy = false
        }
    }

    fun refreshNow() {
        if (!loggedIn) return
        scope.launch {
            when (val r = api.nowPlaying()) {
                is SpotifyResult.Ok -> now = r.value
                is SpotifyResult.Err -> Unit // silêncio: o cartão da Home/sessão de mídia cobre a reserva
            }
        }
    }

    fun handleCallback(uri: String) {
        val code = auth.codeFromCallback(uri)
        if (code == null) {
            status = "O login não foi confirmado. Toque em \"Entrar no Spotify\" e tente de novo."
            return
        }
        scope.launch {
            busy = true
            status = "Confirmando o login…"
            when (val r = api.exchangeCode(code)) {
                is SpotifyResult.Ok -> {
                    loggedIn = true
                    status = null
                    loadPlaylists()
                    refreshNow()
                }
                is SpotifyResult.Err -> showError(r.error)
            }
            busy = false
        }
    }

    // Volta do login no navegador (inclusive se o processo morreu no meio).
    LaunchedEffect(Unit) {
        SpotifyCallbackBus.consumePending()?.let(::handleCallback)
        SpotifyCallbackBus.events.collect { uri ->
            SpotifyCallbackBus.consumePending()
            handleCallback(uri)
        }
    }
    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            if (playlists.isEmpty()) loadPlaylists()
            while (true) {
                refreshNow()
                delay(5_000)
            }
        }
    }

    fun command(action: suspend () -> SpotifyResult<Unit>, fallback: () -> Unit, allowFallback: Boolean = true) {
        scope.launch {
            when (val r = action()) {
                is SpotifyResult.Ok -> { status = null; delay(600); refreshNow() }
                is SpotifyResult.Err -> {
                    // Sem aparelho ativo, sem login ou sem Client ID: a sessão de mídia do Android
                    // ainda controla o Spotify que já está tocando (mesmo cartão da Home).
                    // Mas tocar uma música/playlist ESCOLHIDA nunca cai no fallback: ele só retomaria
                    // o que já estava tocando, e pareceria que tocou a música errada.
                    if (allowFallback &&
                        (r.error is SpotifyError.NoActiveDevice || r.error is SpotifyError.NotLoggedIn ||
                            r.error is SpotifyError.NoClientId) &&
                        nowPlaying.packageName == SpotifyConfig.PACKAGE
                    ) {
                        fallback()
                        status = null
                    } else {
                        showError(r.error)
                    }
                }
            }
        }
    }

    fun openSpotifyApp(trackUri: String?) {
        val intent = if (trackUri != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse(trackUri)).setPackage(SpotifyConfig.PACKAGE)
        } else {
            context.packageManager.getLaunchIntentForPackage(SpotifyConfig.PACKAGE)
        }
        if (intent == null) {
            status = "O app do Spotify não está instalado neste tablet."
        } else {
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { status = "Não deu para abrir o Spotify." }
        }
    }

    BuiltinScreen("SPOTIFY", onBack) {
        // Tocando agora: capa grande + controles (vale mesmo antes do login, pela sessão de mídia).
        val session = nowPlaying.state.value
        val apiTrack = now?.track
        val title = apiTrack?.name ?: session.title
        val artist = apiTrack?.artists?.takeIf { it.isNotBlank() } ?: session.artist
        val isPlaying = now?.isPlaying ?: session.isPlaying
        BuiltinCard {
            BuiltinCaption("TOCANDO AGORA")
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArt(imageUrl = apiTrack?.imageUrl, fallbackPng = session.art, playing = isPlaying)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BuiltinBody(title ?: "Nada tocando", strong = true)
                    if (!artist.isNullOrBlank()) BuiltinBody(artist)
                    BuiltinBody(
                        when {
                            title == null -> "Escolha uma playlist abaixo ou abra o Spotify e dê play uma vez."
                            isPlaying -> "Tocando"
                            else -> "Pausado"
                        }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton("Anterior", onClick = { command({ api.previous() }, nowPlaying::previous) })
                BuiltinButton(
                    if (isPlaying) "Pausar" else "Tocar",
                    accent = true,
                    onClick = {
                        if (isPlaying) command({ api.pause() }, nowPlaying::pause)
                        else command({ api.resume() }, nowPlaying::play)
                    },
                )
                BuiltinButton("Próxima", onClick = { command({ api.next() }, nowPlaying::next) })
                BuiltinButton("Abrir o Spotify", onClick = { openSpotifyApp(apiTrack?.uri) })
            }
            BuiltinBody("O vídeo da música o Spotify só mostra no app dele — aqui fica a capa grande. Toque em \"Abrir o Spotify\" para ver o vídeo lá.")
        }

        status?.let { BuiltinCard { BuiltinBody(it, strong = true) } }

        when {
            auth.clientId.isEmpty() -> BuiltinCard {
                BuiltinCaption("FALTA UM PASSO PARA LIGAR")
                BuiltinBody(
                    "Para o Mya Car mostrar suas playlists, o Spotify pede um código gratuito (Client ID) " +
                        "criado na sua conta. É uma vez só:"
                )
                BuiltinBody("1. No celular ou PC, abra developer.spotify.com/dashboard e entre com seu Spotify.")
                BuiltinBody("2. Toque em \"Create app\", nome \"Mya Car\", e em Redirect URI cole: ${SpotifyConfig.REDIRECT_URI}")
                BuiltinBody("3. Salve, abra o app criado e copie o Client ID.")
                BuiltinBody("4. Cole o Client ID aqui embaixo e toque em Salvar. Depois é só entrar com seu Spotify.")
                BuiltinTextField(clientIdInput, { clientIdInput = it }, "Cole o Client ID aqui")
                BuiltinButton("Salvar o Client ID", accent = true, enabled = clientIdInput.isNotBlank(), onClick = {
                    auth.saveClientId(clientIdInput)
                    status = "Código salvo. Agora toque em \"Entrar no Spotify\"."
                })
            }
            !loggedIn -> BuiltinCard {
                BuiltinCaption("SUAS PLAYLISTS")
                BuiltinBody("Entre com seu Spotify Premium para ver suas playlists aqui dentro, sem sair do Mya Car. A senha é digitada só na página oficial do Spotify.")
                BuiltinButton("Entrar no Spotify", accent = true, enabled = !busy, onClick = {
                    val url = auth.beginLogin()
                    if (url == null) {
                        status = SpotifyError.NoClientId().message
                    } else {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure { status = "Não deu para abrir o navegador para o login." }
                    }
                })
            }
            openPlaylist == null -> BuiltinCard {
                BuiltinCaption("SUAS PLAYLISTS (${playlists.size})")
                if (busy && playlists.isEmpty()) BuiltinBody("Carregando suas playlists…")
                if (!busy && playlists.isEmpty()) {
                    BuiltinBody("Nenhuma playlist encontrada na sua conta.")
                    BuiltinButton("Tentar de novo", onClick = ::loadPlaylists)
                }
                playlists.forEach { playlist ->
                    BuiltinRow(
                        title = playlist.name,
                        subtitle = "${playlist.trackCount} músicas",
                        onClick = {
                            openPlaylist = playlist
                            tracks = emptyList()
                            scope.launch {
                                busy = true
                                when (val r = api.playlistTracks(playlist.id)) {
                                    is SpotifyResult.Ok -> { tracks = r.value; status = null }
                                    is SpotifyResult.Err -> showError(r.error)
                                }
                                busy = false
                            }
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuiltinButton("Atualizar playlists", enabled = !busy, onClick = ::loadPlaylists)
                    BuiltinButton("Trocar o Client ID", onClick = {
                        auth.logout()
                        auth.saveClientId("")
                        clientIdInput = ""
                        loggedIn = false
                        playlists = emptyList()
                        status = "Cole o Client ID novo abaixo."
                    })
                    BuiltinButton("Sair do Spotify", onClick = {
                        auth.logout()
                        loggedIn = false
                        playlists = emptyList()
                        now = null
                        status = "Você saiu do Spotify neste tablet."
                    })
                }
            }
            else -> {
                val playlist = openPlaylist!!
                BuiltinCard {
                    BuiltinCaption(playlist.name.uppercase())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuiltinButton("Voltar às playlists", onClick = { openPlaylist = null; tracks = emptyList() })
                        BuiltinButton("Tocar a playlist", accent = true, onClick = {
                            val first = tracks.firstOrNull()
                            if (first != null) command({ api.play(first, playlist) }, nowPlaying::play, allowFallback = false)
                        })
                    }
                    if (tracks.size >= 50) BuiltinBody("Mostrando as 50 primeiras músicas desta playlist.")
                    if (busy && tracks.isEmpty()) BuiltinBody("Carregando as músicas…")
                    if (!busy && tracks.isEmpty()) BuiltinBody("Nenhuma música nesta playlist.")
                    tracks.forEach { track ->
                        BuiltinRow(
                            title = track.name,
                            subtitle = track.artists.takeIf { it.isNotBlank() },
                            selected = apiTrack?.uri == track.uri,
                            onClick = { command({ api.play(track, playlist) }, nowPlaying::play, allowFallback = false) },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Capa grande; tocando, um brilho verde pulsa atrás (o vídeo/Canvas não é liberado para outros apps). */
@Composable
private fun CoverArt(imageUrl: String?, fallbackPng: ByteArray?, playing: Boolean) {
    var bitmap by remember(imageUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(imageUrl) {
        bitmap = imageUrl?.let { url ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val c = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 12_000
                    }
                    try {
                        if (c.responseCode in 200..299) BitmapFactory.decodeStream(c.inputStream) else null
                    } finally {
                        c.disconnect()
                    }
                }.getOrNull()
            }
        }
    }
    val fallback = remember(fallbackPng) {
        fallbackPng?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
    }
    val shown = bitmap ?: fallback
    val pulse by rememberInfiniteTransition(label = "spotifyPulse").animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "spotifyPulseAlpha",
    )
    Box(
        Modifier.size(150.dp).clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    listOf(SpotifyGreen.copy(alpha = if (playing) pulse else 0.25f), Color.Transparent)
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (shown != null) {
            Image(
                bitmap = shown.asImageBitmap(),
                contentDescription = "Capa da música",
                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.size(132.dp).clip(RoundedCornerShape(12.dp)).background(SpotifyGreen.copy(alpha = 0.35f)))
        }
    }
}
