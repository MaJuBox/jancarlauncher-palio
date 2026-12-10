package com.rocha.jancarlauncher.ui.builtin

import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.media.Track
import com.rocha.jancarlauncher.media.queryAudioTracks
import com.rocha.jancarlauncher.ui.home.JSlider

/** Música local: áudios do aparelho via MediaStore, tocados pelo player de áudio embutido. */
@Composable
fun MusicRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as JancarApp
    val audio = app.builtinAudio
    val audioState by audio.state.collectAsState()
    val permission = rememberMediaPermission(MediaKind.Audio)
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }

    LaunchedEffect(permission.hasPermission) {
        tracks = if (permission.hasPermission) queryAudioTracks(context.contentResolver) else emptyList()
    }

    BuiltinScreen("MÚSICA", onBack) {
        if (!permission.hasPermission) {
            BuiltinCard {
                BuiltinCaption("PERMISSÃO")
                BuiltinBody("Para listar as músicas do aparelho, permita o acesso aos arquivos de áudio.")
                BuiltinButton("Permitir acesso às músicas", onClick = permission.request, accent = true)
            }
            return@BuiltinScreen
        }
        BuiltinCard {
            BuiltinCaption("TOCANDO AGORA")
            BuiltinBody(audioState.title ?: "Nada tocando", strong = true)
            val status = when {
                audioState.error != null -> audioState.error!!
                audioState.isLoading -> "Carregando…"
                audioState.isPlaying -> audioState.subtitle ?: "Tocando"
                audioState.title != null -> "Parado"
                else -> "Escolha uma música abaixo."
            }
            BuiltinBody(status)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton("Anterior", onClick = { audio.previous() }, enabled = audioState.title != null)
                BuiltinButton(
                    if (audioState.isPlaying) "Pausar" else "Tocar",
                    onClick = { audio.togglePlayPause() },
                    accent = true,
                    enabled = audioState.title != null,
                )
                BuiltinButton("Próxima", onClick = { audio.next() }, enabled = audioState.title != null)
                BuiltinButton("Parar", onClick = { audio.stop() }, enabled = audioState.title != null)
            }
            BuiltinCaption("VOLUME")
            JSlider(
                value = (audioState.volume * 100).toInt(),
                min = 0,
                max = 100,
                onChange = { audio.setVolume(it / 100f) },
                onChangeFinished = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BuiltinCard {
            BuiltinCaption("MÚSICAS (${tracks.size})")
            if (tracks.isEmpty()) {
                BuiltinBody("Nenhuma música encontrada no aparelho.")
            }
            tracks.forEachIndexed { index, track ->
                BuiltinRow(
                    title = track.title,
                    subtitle = track.artist,
                    onClick = { audio.playQueue(tracks, index) },
                    selected = audio.currentRadio == null && audioState.title == track.title,
                )
            }
        }
    }
}
