package com.rocha.jancarlauncher.overlay

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Modo "Falar com a Muse" no navegador (caminho de reserva, "Abrir no navegador" da janela
 * interna): ativo enquanto a conversa está aberta no navegador do tablet. A conversa normal agora
 * é na janela interna do app (ui/muse), onde o avatar aparece na barra superior; esta bolha só
 * entra quando ela abre no navegador. A Muse não tem app nativo nem escuta o carro: a conversa
 * acontece em https://muse.ai, e o avatar aparece numa bolha por cima do navegador só durante a
 * conversa (ver [MuseOverlay]). No resto do tempo a Muse fica em segundo plano, sem aparecer —
 * como a Mayra pediu (2026-12-09).
 */
class MuseMode {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()
    fun activate() { _active.value = true }
    fun deactivate() { _active.value = false }
}

/**
 * Bolha com o avatar da Muse (husky) por cima do navegador, só enquanto o modo "Falar com a Muse" está ativo.
 * Mesma técnica do cartão sobre o Android Auto ([AutoOverlay]): janela `TYPE_APPLICATION_OVERLAY` sem foco, que não
 * rouba toques do navegador fora da bolha. Toque na bolha = fim da conversa: some e volta para o launcher.
 *
 * A animação é um pulso/balanço suave e contínuo (só decorativa: o app não sabe quando a Muse está falando de
 * verdade, porque a conversa acontece no navegador). Sem a permissão de sobreposição (concedida por adb, ver
 * docs/INSTALL.md) a bolha não aparece — mas o botão "Muse" continua abrindo o navegador normalmente.
 */
class MuseOverlay(private val app: JancarApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var view: ComposeView? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                val active = app.museMode.active.value
                val foreground = app.autoOverlay.foregroundPackage
                // Voltou ao launcher = conversa encerrada: desliga o modo (a bolha some e não volta sozinha).
                if (active && foreground == app.packageName) app.museMode.deactivate()
                val show = app.museMode.active.value && Settings.canDrawOverlays(app) && foreground != app.packageName
                if (show) showView() else hideView()
                delay(if (view != null) 500 else 1_000)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        hideView()
    }

    private fun showView() {
        view?.let { return }
        val v = ComposeView(app).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent { MuseBubble(onClose = { close() }) }
        }
        val d = app.resources.displayMetrics.density
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (16 * d).toInt()
            y = (16 * d).toInt()
            title = "Muse"
        }
        try {
            app.getSystemService(WindowManager::class.java).addView(v, lp)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Bolha da Muse: sem permissão de sobreposição? ${e.message}")
            return
        }
        view = v
    }

    private fun hideView() {
        val v = view ?: return
        view = null
        runCatching { app.getSystemService(WindowManager::class.java).removeView(v) }
    }

    /** Fim da conversa: some a bolha e traz o launcher de volta (Home). */
    private fun close() {
        app.museMode.deactivate()
        hideView()
        runCatching {
            app.startActivity(
                Intent(app, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        }
    }

    private companion object {
        const val TAG = "MuseOverlay"
    }
}

/** A bolha: avatar em círculo com pulso e balanço suaves + "Muse · toque para voltar". */
@Composable
private fun MuseBubble(onClose: () -> Unit) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as JancarApp
    val bitmap = remember {
        runCatching {
            app.assets.open("muse/avatar_muse.webp").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.asImageBitmap()
    }
    val pulse = rememberInfiniteTransition(label = "muse-pulso")
    val scale by pulse.animateFloat(1f, 1.06f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "escala")
    val sway by pulse.animateFloat(-2.5f, 2.5f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "balanco")
    Column(
        Modifier.clickable(onClickLabel = "Voltar ao launcher") { onClose() }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(88.dp).scale(scale).rotate(sway)
                .clip(CircleShape)
                .background(Color(0xFF14161A))
                .border(3.dp, Color(0xFF6FA3D8), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            bitmap?.let { Image(it, contentDescription = "Muse", modifier = Modifier.size(88.dp).clip(CircleShape)) }
        }
        BasicText(
            "Muse · toque para voltar",
            style = androidx.compose.ui.text.TextStyle(
                color = Color.White, fontSize = 12.sp,
            ),
            modifier = Modifier.padding(top = 6.dp).background(Color(0xCC0A0B0F), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
