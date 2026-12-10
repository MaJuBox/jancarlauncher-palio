package com.rocha.jancarlauncher.ui.car3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import kotlin.math.roundToInt

/**
 * Foto de carro escolhida da galeria: recorta o fundo branco, ajusta para 1228×690 e gera a máscara da lataria para
 * a troca de cor (mesma regra da máscara do Palio: lataria clara = pintável, preto/vidro = não). Tudo em bitmap, sem
 * rede e sem biblioteca extra.
 *
 * Se a foto não tem fundo branco/claro para recortar (foto na rua, por exemplo), a foto entra mesmo assim, com o
 * fundo dela, mas sem máscara — e a troca de cor fica desligada para ela, com aviso na tela do Carro e nos Ajustes.
 * Nunca inventa máscara: máscara errada pintaria o fundo junto.
 */
object CarPhotoStore {
    const val DIR = "car"
    const val PHOTO = "custom_photo.png"
    const val MASK = "custom_body_mask.png"
    const val TARGET_W = 1228
    const val TARGET_H = 690
    private const val FIT_W = 1200
    private const val FIT_H = 660
    /** Fundo = pixel quase branco; componente ligada à borda. */
    private const val WHITE_MIN = 235

    data class Result(val photo: Bitmap, val mask: Bitmap?)

    sealed interface Import {
        /** Foto salva; [mask] = conseguiu gerar a máscara (troca de cor liberada). */
        data class Ok(val mask: Boolean) : Import
        data object NoImage : Import
        data object Failed : Import
    }

    /** Lê a imagem da galeria, processa e salva em `filesDir/car/`. Roda fora da thread da tela. */
    fun importFromGallery(context: Context, uri: Uri): Import {
        val source = runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return Import.NoImage
        val result = runCatching { process(source) }.getOrNull() ?: return Import.Failed
        runCatching {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            FileOutputStream(File(dir, PHOTO)).use { result.photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val maskFile = File(dir, MASK)
            if (result.mask != null) {
                FileOutputStream(maskFile).use { result.mask.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } else {
                maskFile.delete()
            }
        }.onFailure { return Import.Failed }
        return Import.Ok(mask = result.mask != null)
    }

    /** Foto → 1228×690 com fundo transparente (se der) + máscara da lataria (se der). */
    fun process(source: Bitmap): Result {
        // Segmentação num tamanho pequeno (rápido); a máscara final é reamostrada para o tamanho real.
        val smallW = 480
        val smallH = (480f * source.height / source.width).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val w = small.width
        val h = small.height
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val white = BooleanArray(w * h) { i ->
            val p = px[i]
            minOf((p shr 16) and 0xFF, (p shr 8) and 0xFF, p and 0xFF) >= WHITE_MIN
        }
        // Fundo = branco ligado à borda (busca em largura, 4 vizinhos).
        val bg = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()
        fun seed(x: Int, y: Int) {
            val i = y * w + x
            if (white[i] && !bg[i]) { bg[i] = true; queue.add(i) }
        }
        for (x in 0 until w) { seed(x, 0); seed(x, h - 1) }
        for (y in 0 until h) { seed(0, y); seed(w - 1, y) }
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            val x = i % w
            val y = i / w
            if (x > 0) seed(x - 1, y)
            if (x < w - 1) seed(x + 1, y)
            if (y > 0) seed(x, y - 1)
            if (y < h - 1) seed(x, y + 1)
        }
        val opaqueCount = bg.count { !it }
        val opaqueFrac = opaqueCount.toFloat() / (w * h)
        val cutOk = opaqueFrac in 0.05f..0.95f
        // Máscara de alfa no tamanho pequeno → reamostrada para o tamanho real.
        val full = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        canvas.drawBitmap(source, 0f, 0f, null)
        if (cutOk) {
            val alphaSmall = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
            val alphaPx = IntArray(w * h) { i -> if (bg[i]) 0 else 0xFF000000.toInt() }
            alphaSmall.setPixels(alphaPx, 0, w, 0, 0, w, h)
            val alphaFull = Bitmap.createScaledBitmap(alphaSmall, source.width, source.height, true)
            val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
            canvas.drawBitmap(alphaFull, 0f, 0f, paint)
            alphaSmall.recycle()
            alphaFull.recycle()
        }
        small.recycle()
        // Encaixa no quadro 1228×690 (como a foto do Palio): recorta pela caixa do carro e centraliza.
        val fitted = fitToCanvas(full)
        full.recycle()
        val mask = if (cutOk) makeBodyMask(fitted) else null
        return Result(fitted, mask)
    }

    /** Foto (com alfa) → 1228×690, carro na caixa 1200×660, centralizado. */
    private fun fitToCanvas(photo: Bitmap): Bitmap {
        val w = photo.width
        val h = photo.height
        val px = IntArray(w * h)
        photo.getPixels(px, 0, w, 0, 0, w, h)
        var x0 = w
        var x1 = -1
        var y0 = h
        var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if ((px[y * w + x] ushr 24) > 10) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        val crop = if (x1 < 0) photo else Bitmap.createBitmap(photo, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
        val s = minOf(FIT_W / crop.width.toFloat(), FIT_H / crop.height.toFloat())
        val nw = (crop.width * s).roundToInt().coerceAtLeast(1)
        val nh = (crop.height * s).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(crop, nw, nh, true)
        val out = Bitmap.createBitmap(TARGET_W, TARGET_H, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(scaled, ((TARGET_W - nw) / 2).toFloat(), ((TARGET_H - nh) / 2).toFloat(), null)
        if (crop != photo) crop.recycle()
        scaled.recycle()
        return out
    }

    /**
     * Máscara da lataria a partir da foto pronta: alfa = alfa da foto × luminância (prata claro = pintável, preto e
     * vidro escuro = não), quantizada em 10 níveis como a máscara original. `null` = a lataria não se separou o
     * bastante (a troca de cor fica desligada).
     */
    private fun makeBodyMask(photo: Bitmap): Bitmap? {
        val w = photo.width
        val h = photo.height
        val px = IntArray(w * h)
        photo.getPixels(px, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        var opaque = 0
        var masked = 0
        for (i in px.indices) {
            val p = px[i]
            val a = (p ushr 24) / 255f
            if (a <= 0.02f) { out[i] = 0; continue }
            opaque++
            val lum = 0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
            val f = ((lum - 45f) / 180f).coerceIn(0f, 1f)
            val step = (a * f * 9f).roundToInt().coerceIn(0, 9)
            val alpha = step * 255 / 9
            if (alpha > 0) masked++
            out[i] = (alpha shl 24) or 0x00FFFFFF
        }
        val frac = if (opaque == 0) 0f else masked.toFloat() / opaque
        if (frac !in 0.15f..0.95f) return null
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
