package com.rocha.jancarlauncher.ui.car3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.catalog.SavedVehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Foto do carro no Painel, uma por cor (pedido da Mayra, 2026-12-10): em vez do modelo 3D
 * genérico, o Painel mostra a foto do modelo na cor escolhida — uma imagem por cor, gerada
 * como o ChatGPT fez (mesmo ângulo 3/4 dianteira, só a lataria muda de cor). O seletor de
 * cor embaixo da tela continua igual: ao trocar a cor, a imagem troca para a daquela cor e
 * na tela aparece sempre UM carro só.
 *
 * Ordem de busca da foto (pedido da Mayra, 2026-12-10): primeiro a foto ADICIONADA PELA
 * USUÁRIA no armazenamento interno (`filesDir/car_photos/<model-id>-<cor>.jpg`, uma por
 * modelo+cor, adicionada pelo botão "Adicionar foto"/"Trocar foto" do Painel); depois a foto
 * dos assets em `assets/car_images/` (as que já vêm no app); sem nenhuma das duas, o modelo
 * 3D genérico ([Car3dModel]). A foto da usuária tem prioridade sobre a do assets. Arquivo
 * ausente ou corrompido também cai para o próximo da ordem, sem travar a tela.
 */

/** Pasta privada das fotos adicionadas pela usuária (nunca some ao atualizar o app). */
const val USER_PHOTOS_DIR = "car_photos"

/** Fotos da usuária seguem o mesmo padrão das do assets: no máximo 900 px de largura, JPEG ~80. */
const val USER_PHOTO_MAX_W = 900
const val USER_PHOTO_JPEG_QUALITY = 80

/** De onde veio a foto que o Painel está mostrando (ou nenhuma). */
enum class CarPhotoSource { USER, ASSET, NONE }

/** Sufixo do arquivo da foto para cada cor do app; null = ainda sem foto (usa o 3D). */
fun carPhotoFileSuffix(paint: CarPaint): String? = when (paint) {
    CarPaint.Original -> "prata"
    CarPaint.Vermelho -> "vermelho"
    CarPaint.Preto -> "preto"
    CarPaint.Branco -> "branco"
    CarPaint.Grafite -> "cinza"
    CarPaint.AzulMarinho -> "azul"
    CarPaint.VerdeEscuro -> "verde"
    // Azul-claro, Amarelo, Verde-limão, Laranja, Rosa, Roxo: sem foto ainda.
    else -> null
}

/** Caminho do asset da foto do veículo na cor, ou null quando não há foto para essa cor. */
fun carPhotoAssetPath(modelId: String, paint: CarPaint): String? =
    carPhotoFileSuffix(paint)?.let { "car_images/$modelId-$it.jpg" }

/** Arquivo da foto adicionada pela usuária para esse modelo+cor, ou null quando a cor não tem foto. */
fun userPhotoFile(context: Context, modelId: String, paint: CarPaint): File? =
    carPhotoFileSuffix(paint)?.let { File(File(context.filesDir, USER_PHOTOS_DIR), "$modelId-$it.jpg") }

/** A usuária já adicionou uma foto para esse modelo+cor? */
fun userPhotoExists(context: Context, modelId: String, paint: CarPaint): Boolean =
    userPhotoFile(context, modelId, paint)?.exists() == true

/** O asset da foto existe para esse modelo+cor? */
fun carPhotoAssetExists(context: Context, modelId: String, paint: CarPaint): Boolean {
    val path = carPhotoAssetPath(modelId, paint) ?: return false
    return try {
        context.assets.open(path).use { true }
    } catch (_: Exception) {
        false
    }
}

/** De onde viria a foto desse modelo+cor, na ordem de busca (usuária → assets → nenhuma). */
fun carPhotoSource(context: Context, modelId: String, paint: CarPaint): CarPhotoSource = when {
    userPhotoExists(context, modelId, paint) -> CarPhotoSource.USER
    carPhotoAssetExists(context, modelId, paint) -> CarPhotoSource.ASSET
    else -> CarPhotoSource.NONE
}

/** Decodifica a foto dos assets; null se o arquivo não existe ou está corrompido. */
fun loadCarPhotoBitmap(context: Context, assetPath: String): ImageBitmap? {
    return try {
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Foto do carro na cor: primeiro a da usuária, depois a dos assets; null se não há nenhuma
 * (o Painel mostra o 3D). Roda fora da thread da tela.
 */
fun loadCarPhoto(context: Context, modelId: String, paint: CarPaint): ImageBitmap? {
    userPhotoFile(context, modelId, paint)?.takeIf { it.exists() }?.let { file ->
        runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()?.let { return it }
    }
    val assetPath = carPhotoAssetPath(modelId, paint) ?: return null
    return loadCarPhotoBitmap(context, assetPath)
}

/**
 * Salva a foto escolhida da galeria como foto da usuária desse modelo+cor: redimensiona para
 * no máximo [USER_PHOTO_MAX_W] px de largura e grava em JPEG (~80) em
 * `filesDir/car_photos/<model-id>-<cor>.jpg`, substituindo a anterior se houver. Roda fora da
 * thread da tela. Retorna false se não conseguiu ler ou salvar (sem deixar arquivo pela metade).
 */
fun saveUserCarPhoto(context: Context, uri: Uri, modelId: String, paint: CarPaint): Boolean {
    val file = userPhotoFile(context, modelId, paint) ?: return false
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return false
        var sample = 1
        while (srcW / sample > USER_PHOTO_MAX_W * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return false
        val scaled = if (decoded.width > USER_PHOTO_MAX_W) {
            val newH = (decoded.height * USER_PHOTO_MAX_W.toFloat() / decoded.width).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, USER_PHOTO_MAX_W, newH, true)
        } else {
            decoded
        }
        if (scaled !== decoded) decoded.recycle()
        file.parentFile?.mkdirs()
        var ok = false
        try {
            FileOutputStream(file).use { out ->
                ok = scaled.compress(Bitmap.CompressFormat.JPEG, USER_PHOTO_JPEG_QUALITY, out)
            }
        } finally {
            scaled.recycle()
        }
        if (!ok) file.delete()
        ok
    } catch (_: Exception) {
        false
    }
}

/**
 * Foto do carro na cor ([CarPhotoOr3d]) ou, sem foto para esse modelo/cor, o modelo 3D
 * genérico na cor. O `modifier` (tamanho + toque para abrir a fileira de cores) vale para
 * os dois — quem chama não precisa saber qual dos dois está na tela. A última foto fica
 * na tela enquanto a próxima carrega, para a troca de cor não piscar o 3D no meio.
 * [refreshKey] força recarregar a foto (usado depois que a usuária adiciona/troca uma foto).
 */
@Composable
fun CarPhotoOr3d(
    vehicle: SavedVehicle,
    paint: CarPaint,
    modifier: Modifier = Modifier,
    refreshKey: Int = 0,
) {
    val context = LocalContext.current
    val loaded by produceState<ImageBitmap?>(initialValue = null, vehicle.modelId, paint, refreshKey) {
        value = withContext(Dispatchers.IO) {
            loadCarPhoto(context.applicationContext, vehicle.modelId, paint)
        }
    }
    var shown by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(vehicle.modelId, paint, refreshKey) { shown = null }
    LaunchedEffect(loaded) { if (loaded != null) shown = loaded }
    val bitmap = shown
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Carro ${vehicle.modelName} na cor ${paint.label}",
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Car3dModel(
            bodyType = vehicle.bodyType.name.lowercase(),
            paint = paint,
            modifier = modifier,
        )
    }
}
