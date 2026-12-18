package com.rocha.jancarlauncher.ui.spotify

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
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
import com.rocha.jancarlauncher.media.NotificationAccess
import com.rocha.jancarlauncher.media.NowPlayingHandle
import com.rocha.jancarlauncher.spotify.SpotifyConfig
import com.rocha.jancarlauncher.spotify.SpotifyPlaylistLink
import com.rocha.jancarlauncher.ui.builtin.BuiltinBody
import com.rocha.jancarlauncher.ui.builtin.BuiltinButton
import com.rocha.jancarlauncher.ui.builtin.BuiltinCaption
import com.rocha.jancarlauncher.ui.builtin.BuiltinCard
import com.rocha.jancarlauncher.ui.builtin.BuiltinScreen
import com.rocha.jancarlauncher.ui.builtin.BuiltinTextField
import kotlinx.coroutines.delay

private val SpotifyGreen = Color(0xFF1DB954)
private const val PREFS = "spotify_link"
private const val KEY_PLAYLIST_ID = "playlist_id"

/**
 * Spotify no Mya Car SEM Client ID/cadastro de desenvolvedor (decisão da Mayra, 2026-12-17:
 * "quero sem esse sistema de id do spotify").
 *
 * Fluxo: ela cola uma vez o link da playlist dela (compartilhar no app do Spotify → copiar link);
 * o botão tocar abre esse link no app do Spotify e a música toca em segundo plano. Aqui dentro
 * ficam capa/nome/artista do que está tocando e play/pause/próxima/anterior pela sessão de mídia
 * do Android ([nowPlaying], o mesmo cartão da Home). Para escolher outra playlist, botão de abrir
 * o Spotify. O código OAuth/Web API continua no projeto, dormente, sem tela pedindo ID.
 * Vídeo/Canvas o Spotify não libera para outros apps: capa grande aqui, vídeo no app dele.
 */
@Composable
fun SpotifyRoute(nowPlaying: NowPlayingHandle, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var playlistId by remember { mutableStateOf(prefs.getString(KEY_PLAYLIST_ID, null)) }
    var linkInput by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(playlistId == null) }
    var status by remember { mutableStateOf<String?>(null) }
    var notificationAccess by remember { mutableStateOf(NotificationAccess.isGranted(context)) }

    // Se ela conceder o acesso nas configurações e voltar, a tela percebe sozinha.
    LaunchedEffect(Unit) {
        while (true) {
            notificationAccess = NotificationAccess.isGranted(context)
            delay(2_000)
        }
    }

    fun openIntent(intent: Intent?, failure: String): Boolean {
        if (intent == null) {
            status = "O app do Spotify não está instalado neste tablet."
            return false
        }
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrElse {
            status = failure
            false
        }
    }

    fun playPlaylist() {
        val id = playlistId ?: return
        if (context.packageManager.getLaunchIntentForPackage(SpotifyConfig.PACKAGE) == null) {
            status = "O app do Spotify não está instalado neste tablet."
            return
        }
        val deepLink = Intent(Intent.ACTION_VIEW, Uri.parse(SpotifyPlaylistLink.spotifyUri(id)))
            .setPackage(SpotifyConfig.PACKAGE)
        val opened = openIntent(deepLink, "") || openIntent(
            Intent(Intent.ACTION_VIEW, Uri.parse(SpotifyPlaylistLink.webUrl(id)))
                .setPackage(SpotifyConfig.PACKAGE),
            "Não deu para abrir sua playlist no Spotify.",
        )
        if (opened) {
            status = "Abri sua playlist no Spotify. Se não começar sozinha, toque no play verde lá " +
                "e volte para cá — capa e controles ficam nesta tela."
        }
    }

    fun openSpotifyApp() {
        openIntent(
            context.packageManager.getLaunchIntentForPackage(SpotifyConfig.PACKAGE),
            "Não deu para abrir o Spotify.",
        )
    }

    BuiltinScreen("SPOTIFY", onBack) {
        val session = nowPlaying.state.value
        val fromSpotify = nowPlaying.packageName == SpotifyConfig.PACKAGE
        BuiltinCard {
            BuiltinCaption("TOCANDO AGORA")
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArt(artPng = session.art, playing = session.isPlaying)
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BuiltinBody(session.title ?: "Nada tocando", strong = true)
                    if (!session.artist.isNullOrBlank()) BuiltinBody(session.artist)
                    BuiltinBody(
                        when {
                            session.title == null ->
                                "Toque em \"Tocar minha playlist\" aqui embaixo, ou abra o Spotify e dê play uma vez."
                            session.isPlaying -> if (fromSpotify) "Tocando no Spotify" else "Tocando"
                            else -> "Pausado"
                        }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton("Anterior", onClick = nowPlaying::previous)
                BuiltinButton(
                    if (session.isPlaying) "Pausar" else "Tocar",
                    accent = true,
                    onClick = { if (session.isPlaying) nowPlaying.pause() else nowPlaying.play() },
                )
                BuiltinButton("Próxima", onClick = nowPlaying::next)
                BuiltinButton("Abrir o Spotify", onClick = ::openSpotifyApp)
            }
            BuiltinBody("O vídeo da música o Spotify só mostra no app dele — aqui fica a capa grande. Toque em \"Abrir o Spotify\" para ver o vídeo lá.")
        }

        if (!notificationAccess) {
            BuiltinCard {
                BuiltinCaption("FALTA UMA PERMISSÃO")
                BuiltinBody(
                    "Para o Mya Car mostrar a música que está tocando e controlar play, pausa, próxima " +
                        "e anterior, o Android pede o acesso a notificações (é ele que libera ver o " +
                        "que o Spotify está tocando). É uma vez só:"
                )
                BuiltinBody("Toque no botão abaixo, ache o Mya Car na lista e ligue o acesso. Depois volte para cá.")
                BuiltinButton("Liberar acesso a notificações", accent = true, onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { status = "Não deu para abrir as configurações do Android." }
                })
            }
        }

        status?.let { BuiltinCard { BuiltinBody(it, strong = true) } }

        BuiltinCard {
            BuiltinCaption("MINHA PLAYLIST")
            if (!editing && playlistId != null) {
                BuiltinBody("Sua playlist já está guardada aqui. É só tocar:")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuiltinButton("Tocar minha playlist", accent = true, onClick = ::playPlaylist)
                    BuiltinButton("Trocar o link", onClick = {
                        linkInput = SpotifyPlaylistLink.webUrl(playlistId!!)
                        editing = true
                    })
                    BuiltinButton("Escolher outra no Spotify", onClick = ::openSpotifyApp)
                }
            } else {
                BuiltinBody("Cole o link da sua playlist uma vez. Depois é só tocar aqui, sem cadastro nenhum.")
                BuiltinBody("Como pegar o link: no app do Spotify, abra sua playlist, toque nos três pontinhos, depois em Compartilhar e em Copiar link. Volte aqui e cole:")
                BuiltinTextField(linkInput, { linkInput = it }, "Cole o link da playlist aqui")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuiltinButton("Salvar e tocar", accent = true, enabled = linkInput.isNotBlank(), onClick = {
                        val id = SpotifyPlaylistLink.playlistId(linkInput)
                        if (id == null) {
                            status = "Esse link não parece ser de uma playlist do Spotify. " +
                                "Confira se copiou o link da playlist (começa com open.spotify.com/playlist/)."
                        } else {
                            playlistId = id
                            prefs.edit().putString(KEY_PLAYLIST_ID, id).apply()
                            editing = false
                            status = null
                            playPlaylist()
                        }
                    })
                    if (playlistId != null) {
                        BuiltinButton("Cancelar", onClick = { editing = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Capa grande; tocando, um brilho verde pulsa atrás (o vídeo/Canvas não é liberado para outros apps). */
@Composable
private fun CoverArt(artPng: ByteArray?, playing: Boolean) {
    val bitmap = remember(artPng) {
        artPng?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
    }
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
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Capa da música",
                modifier = Modifier.size(132.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(Modifier.size(132.dp).clip(RoundedCornerShape(12.dp)).background(SpotifyGreen.copy(alpha = 0.35f)))
        }
    }
}
