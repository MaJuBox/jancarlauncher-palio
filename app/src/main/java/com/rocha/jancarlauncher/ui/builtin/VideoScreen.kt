package com.rocha.jancarlauncher.ui.builtin

import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.media.VideoItem
import com.rocha.jancarlauncher.media.queryVideos

/** Duração em mm:ss. */
private fun formatDuration(ms: Long): String = "%d:%02d".format(ms / 60_000, (ms / 1_000) % 60)

/**
 * Vídeo local: vídeos do aparelho via MediaStore, com player próprio (ExoPlayer + PlayerView).
 * Ao abrir, para o áudio embutido (rádio/música) para não tocar junto.
 */
@Composable
fun VideoRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as JancarApp
    val permission = rememberMediaPermission(MediaKind.Video)
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var selected by remember { mutableStateOf<VideoItem?>(null) }

    val player = remember { ExoPlayer.Builder(context.applicationContext).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    LaunchedEffect(permission.hasPermission) {
        videos = if (permission.hasPermission) queryVideos(context.contentResolver) else emptyList()
    }
    LaunchedEffect(Unit) { app.builtinAudio.stop() }

    BuiltinScreen("VÍDEO", onBack) {
        if (!permission.hasPermission) {
            BuiltinCard {
                BuiltinCaption("PERMISSÃO")
                BuiltinBody("Para listar os vídeos do aparelho, permita o acesso aos arquivos de vídeo.")
                BuiltinButton("Permitir acesso aos vídeos", onClick = permission.request, accent = true)
            }
            return@BuiltinScreen
        }
        val video = selected
        if (video == null) {
            BuiltinCard {
                BuiltinCaption("VÍDEOS (${videos.size})")
                if (videos.isEmpty()) {
                    BuiltinBody("Nenhum vídeo encontrado no aparelho.")
                }
                videos.forEach { item ->
                    BuiltinRow(
                        title = item.title,
                        subtitle = formatDuration(item.durationMs),
                        onClick = { selected = item },
                    )
                }
            }
            return@BuiltinScreen
        }
        LaunchedEffect(video) {
            player.setMediaItem(MediaItem.fromUri(video.uri))
            player.prepare()
            player.play()
        }
        BuiltinCard {
            BuiltinCaption("ASSISTINDO")
            BuiltinBody(video.title, strong = true)
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { view -> view.player = player },
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton("Voltar à lista", onClick = { player.stop(); selected = null })
            }
        }
    }
}
