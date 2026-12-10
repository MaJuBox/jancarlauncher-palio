package com.rocha.jancarlauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.rocha.jancarlauncher.R
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.isLight
import com.rocha.jancarlauncher.ui.theme.LocalJancarColors

/**
 * Fundos das telas do Mya Car (pedido da Mayra, 2026-12-10): a foto do carro fica SÓ na tela do carro em 3D.
 * Todas as outras telas usam o fundo de circuito azul ([CircuitBackdrop]). A foto (`home_wallpaper`) continua
 * nos assets para a biblioteca de carros — só não é mais fundo de tela.
 */

/**
 * Fundo de circuito azul (bg_circuito.png) para todas as telas exceto o 3D. O azul escuro por tras (#020633,
 * canto da imagem) evita que as bordas aparecam ao esticar para a tela toda. O veu padrao (0.55) e mais leve
 * que o da foto do carro antiga (0.86): com aquele veu, o circuito quase sumia.
 */
@Composable
fun CircuitBackdrop(dim: Float = 0.55f, modifier: Modifier = Modifier) {
    val c = JTheme.colors
    val light = c.isLight
    Box(modifier.fillMaxSize().background(Color(0xFF020633))) {
        Image(painterResource(R.drawable.bg_circuito), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = if (light) (0.40f + dim * 0.55f).coerceAtMost(0.95f) else dim)))
    }
}

/** Botões e cartões levemente translúcidos sobre o fundo (o circuito aparece por trás), como na Home. */
@Composable
fun OnPhotoSurfaces(content: @Composable () -> Unit) {
    val c = JTheme.colors
    CompositionLocalProvider(
        LocalJancarColors provides c.copy(surface = c.surface.copy(alpha = 0.84f), surfaceHover = c.surfaceHover.copy(alpha = 0.92f)),
        content = content,
    )
}
