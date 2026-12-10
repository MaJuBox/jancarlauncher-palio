package com.rocha.jancarlauncher.ui.car3d

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Biblioteca de carros (pedido da Mayra, 2026-12-09): modelos prontos embutidos no app + importar foto da galeria.
 * Tocar num carro = usar ele na tela do Carro (e no fundo do Painel), já na cor padrão dele. Outro modelo, cor ou
 * ano: pede para a Muse na conversa — a Muse gera a imagem — e importa pela galeria aqui. A criação acontece na
 * conversa com a Muse; o app não gera imagem sozinho offline.
 */
@Composable
fun LibraryRoute(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val context = LocalContext.current
    val c = JTheme.colors
    val carId by app.settings.carId.collectAsState(initial = null)
    val currentId = carId ?: CarLibrary.DEFAULT_ID
    val scope = rememberCoroutineScope()
    val customHasMask = File(app.filesDir, "${CarPhotoStore.DIR}/${CarPhotoStore.MASK}").exists()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) { CarPhotoStore.importFromGallery(context, uri) }
            when (result) {
                is CarPhotoStore.Import.Ok -> {
                    app.settings.setCarId(CarLibrary.CUSTOM_ID)
                    Toast.makeText(
                        context,
                        if (result.mask) "Foto da galeria importada."
                        else "Foto importada, mas a troca de cor fica desligada (não consegui separar a lataria).",
                        Toast.LENGTH_LONG,
                    ).show()
                }
                CarPhotoStore.Import.NoImage -> Toast.makeText(context, "Não consegui ler essa imagem.", Toast.LENGTH_SHORT).show()
                CarPhotoStore.Import.Failed -> Toast.makeText(context, "Falha ao importar a foto.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun select(car: LibraryCar) {
        scope.launch {
            app.settings.setCarId(car.id)
            app.settings.setCarPaint(car.defaultPaint.name)
            Toast.makeText(context, "${car.name} ${car.year} selecionado.", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())
            .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
            Spacer(Modifier.width(16.dp))
            BasicText("BIBLIOTECA DE CARROS", style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
        }
        BasicText(
            "Toque num carro para usar ele na tela do Carro. Quer outro modelo, cor ou ano? Peça para a Muse na " +
                "conversa e importe a imagem pela galeria abaixo.",
            style = JancarType.body.copy(color = c.muted),
        )
        // Grade 2 colunas de carros prontos.
        CarLibrary.cars.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { car -> LibraryCard(car, selected = car.id == currentId, modifier = Modifier.weight(1f)) { select(car) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        // Foto da galeria (carro importado) + importar.
        LibraryCardCustom(
            selected = currentId == CarLibrary.CUSTOM_ID,
            hasMask = customHasMask,
            onSelect = { scope.launch { app.settings.setCarId(CarLibrary.CUSTOM_ID) } },
            onImport = { picker.launch("image/*") },
        )
    }
}

@Composable
private fun LibraryCard(car: LibraryCar, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val bitmap = rememberCarAsset(car.photoAsset)
    Column(
        modifier.clip(shape).background(c.surface).border(2.dp, if (selected) c.accent else c.surfaceBorder, shape)
            .clickable(onClickLabel = "Usar ${car.name}") { onClick() }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1228f / 690f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF101216)), contentAlignment = Alignment.Center) {
            bitmap?.let { Image(it, contentDescription = car.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("${car.name} · ${car.year}", style = JancarType.panelTitle.copy(color = c.fg), modifier = Modifier.weight(1f))
            if (selected) BasicText("EM USO", style = JancarType.chip.copy(color = c.accent, fontWeight = FontWeight.W700))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(Color(car.defaultPaint.swatch ?: 0xFFC0C0C0)).border(1.dp, c.surfaceBorder, CircleShape))
            BasicText("Cor padrão: ${car.defaultPaint.label}", style = JancarType.appTag.copy(color = c.muted))
        }
    }
}

@Composable
private fun LibraryCardCustom(selected: Boolean, hasMask: Boolean, onSelect: () -> Unit, onImport: () -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val context = LocalContext.current
    val bitmap = rememberCustomPhoto(context)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface)
            .border(2.dp, if (selected) c.accent else c.surfaceBorder, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("Foto da galeria", style = JancarType.panelTitle.copy(color = c.fg), modifier = Modifier.weight(1f))
            if (selected) BasicText("EM USO", style = JancarType.chip.copy(color = c.accent, fontWeight = FontWeight.W700))
        }
        if (bitmap != null) {
            Box(Modifier.fillMaxWidth().aspectRatio(1228f / 690f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF101216)), contentAlignment = Alignment.Center) {
                Image(bitmap, contentDescription = "Foto importada da galeria", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
            if (!hasMask) BasicText(
                "Troca de cor desligada para esta foto (não consegui separar a lataria).",
                style = JancarType.appTag.copy(color = c.muted),
            )
        } else {
            BasicText(
                "Nenhuma foto importada ainda. A imagem que a Muse gerar na conversa entra aqui.",
                style = JancarType.body.copy(color = c.muted),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (bitmap != null) SettingsButtonSmall("Usar esta foto", onClick = onSelect)
            SettingsButtonSmall("Importar da galeria", accent = bitmap == null, onClick = onImport)
        }
    }
}

@Composable
private fun SettingsButtonSmall(label: String, onClick: () -> Unit, accent: Boolean = false) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.clip(shape).background(if (accent) c.accent.copy(alpha = 0.22f) else c.surfaceHover)
            .clickable(onClickLabel = label) { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = c.fg))
    }
}

/** Foto de um carro da biblioteca (asset), carregada fora da thread da tela. */
@Composable
private fun rememberCarAsset(asset: String): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current.applicationContext
    return produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, asset) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(asset).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap()
        }
    }.value
}

/** Foto importada da galeria (arquivo interno), se existir. */
@Composable
private fun rememberCustomPhoto(context: android.content.Context) = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null) {
    value = withContext(Dispatchers.IO) {
        val f = File(context.filesDir, "${CarPhotoStore.DIR}/${CarPhotoStore.PHOTO}")
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
    }
}.value
