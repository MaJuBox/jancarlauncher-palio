package com.rocha.jancarlauncher.ui.builtin

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.media.PhotoItem
import com.rocha.jancarlauncher.media.loadBitmap
import com.rocha.jancarlauncher.media.queryPhotos
import com.rocha.jancarlauncher.ui.components.CircuitBackdrop
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.OnPhotoSurfaces
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Galeria: grade de fotos do aparelho via MediaStore; toque abre a foto em tela cheia. */
@Composable
fun GalleryRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    val permission = rememberMediaPermission(MediaKind.Images)
    var photos by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var fullscreen by remember { mutableStateOf<PhotoItem?>(null) }

    LaunchedEffect(permission.hasPermission) {
        photos = if (permission.hasPermission) queryPhotos(context.contentResolver) else emptyList()
    }

    val c = JTheme.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        CircuitBackdrop()
        OnPhotoSurfaces {
            Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
                    Spacer(Modifier.width(16.dp))
                    BasicText("GALERIA", style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
                }
                if (!permission.hasPermission) {
                    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        BuiltinCard {
                            BuiltinCaption("PERMISSÃO")
                            BuiltinBody("Para ver as fotos do aparelho, permita o acesso às imagens.")
                            BuiltinButton("Permitir acesso às fotos", onClick = permission.request, accent = true)
                        }
                    }
                } else if (photos.isEmpty()) {
                    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        BuiltinCard { BuiltinBody("Nenhuma foto encontrada no aparelho.") }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(top = 18.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(photos, key = { it.uri.toString() }) { photo ->
                            PhotoCell(photo) { fullscreen = photo }
                        }
                    }
                }
            }
        }
        val item = fullscreen
        if (item != null) {
            FullscreenPhoto(item) { fullscreen = null }
        }
    }
}

@Composable
private fun PhotoCell(item: PhotoItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, item.uri) {
        value = withContext(Dispatchers.IO) { loadBitmap(context.contentResolver, item.uri, 240) }
    }
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(JTheme.colors.surfaceHover)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Abrir foto", onClick = onClick),
    ) {
        bitmap?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun FullscreenPhoto(item: PhotoItem, onClose: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, item.uri) {
        value = withContext(Dispatchers.IO) { loadBitmap(context.contentResolver, item.uri, 1080) }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Fechar foto", onClick = onClose),
    ) {
        bitmap?.let {
            Image(
                it.asImageBitmap(),
                null,
                Modifier.fillMaxSize().padding(8.dp),
                contentScale = ContentScale.Fit,
            )
        }
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.TopStart) {
            JIconButton(JIcons.Back, "Voltar", onClose, size = 52.dp, iconSize = 22.dp)
        }
    }
}
