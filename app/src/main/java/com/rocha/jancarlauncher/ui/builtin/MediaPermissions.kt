package com.rocha.jancarlauncher.ui.builtin

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** Que mídia uma tela embutida precisa ler. */
enum class MediaKind { Audio, Video, Images }

/** Permissões de mídia para [kind]: no Android 13+ as READ_MEDIA_*; antes, READ_EXTERNAL_STORAGE. */
fun mediaPermissions(kind: MediaKind): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        when (kind) {
            MediaKind.Audio -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
            MediaKind.Video -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
            MediaKind.Images -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        }
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

fun hasMediaPermissions(context: Context, kind: MediaKind): Boolean =
    mediaPermissions(kind).all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

/** Estado da permissão de mídia de uma tela (mesmo padrão do botão "Permitir Bluetooth" da tela OBD). */
class MediaPermissionState(
    val hasPermission: Boolean,
    val request: () -> Unit,
)

@Composable
fun rememberMediaPermission(kind: MediaKind): MediaPermissionState {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val has = remember(tick) { hasMediaPermissions(context, kind) }
    return remember(has) { MediaPermissionState(has) { launcher.launch(mediaPermissions(kind)) } }
}
