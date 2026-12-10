package com.rocha.jancarlauncher.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.rocha.jancarlauncher.R
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.isLight

/**
 * Fundo da Home (pedido da Mayra, 2026-12-10): o fundo de circuito azul (`bg_circuito`), com o azul escuro
 * da imagem (#020633) por tras para as bordas nao aparecerem ao esticar para a tela toda. A foto real do
 * Palio saiu daqui (o carro fica so na tela 3D) e continua nos assets para a biblioteca de carros.
 *
 * Por cima, um véu na cor de fundo do tema só para o relógio e os botões continuarem legíveis: no escuro,
 * escurece mais em cima (relógio) e embaixo (blocos); no claro, véu claro.
 */
@Composable
fun HomeWallpaper(modifier: Modifier = Modifier, layout: HomeLayout = HomeLayout.Atual) {
    val c = JTheme.colors
    val light = c.isLight
    Box(modifier.fillMaxSize().background(Color(0xFF020633))) {
        Image(
            painter = painterResource(R.drawable.bg_circuito),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
        // Véu do tema (cada arranjo escurece onde tem texto); no claro, sempre um pouco mais forte (texto escuro).
        val stops = layout.veil().map { (pos, a) -> pos to c.bg.copy(alpha = if (light) (0.40f + a * 0.55f) else a) }
        val veil = Brush.verticalGradient(*stops.toTypedArray())
        Box(Modifier.fillMaxSize().background(veil))
    }
}
