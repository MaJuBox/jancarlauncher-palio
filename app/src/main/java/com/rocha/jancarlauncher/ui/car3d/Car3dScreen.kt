package com.rocha.jancarlauncher.ui.car3d

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import io.github.sceneview.math.Position

/**
 * Camera inicial: vista 3/4 da frente (a frente do carro e +X nos GLBs),
 * calculada por carroceria ([orbitCameraForBodyType]) — a distancia e a
 * menor em que o modelo inteiro cabe no visor com margem.
 */
private const val TARGET_Y = 0.6f

/**
 * Visualizador 3D generico de veiculo (frente B, etapa 3 do PROJETO Mya Car).
 *
 * [bodyType] e um de "hatch", "sedan", "suv" ou "pickup" (minusculo);
 * [colorArgb] e a cor inicial da lataria (ARGB, ex. [CarPaint.swatch]);
 * [title] e o nome exibido no cabecalho. O modelo e GENERICO por tipo de
 * carroceria — nunca o modelo exato do veiculo — e a tela sempre avisa isso.
 *
 * O visor em si ([Car3dModel]) e compartilhado com o Painel; aqui ele fica
 * com orbita por toque e com a fileira de cores embaixo.
 */
@Composable
fun Car3dRoute(bodyType: String, colorArgb: Long, title: String, onBack: () -> Unit) {
    var paint by remember(colorArgb) { mutableStateOf(paintForArgb(colorArgb)) }
    var colorApplied by remember { mutableStateOf(true) }

    JancarTheme(dark = true) {
        val c = JTheme.colors
        Column(
            Modifier.fillMaxSize().background(Color(0xFF060709))
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                JIconButton(JIcons.Back, "Voltar", onBack)
                Spacer(Modifier.width(16.dp))
                BasicText(title.uppercase(), style = JancarType.caption.copy(color = c.faint))
            }
            // Aviso obrigatorio: o modelo 3D e generico, nao e o carro exato.
            BasicText(
                "Representação genérica — não é o modelo exato do veículo.",
                style = JancarType.appTag.copy(color = c.muted),
                modifier = Modifier.padding(top = 10.dp),
            )
            Box(
                Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Car3dModel(
                    bodyType = bodyType,
                    paint = paint,
                    modifier = Modifier.fillMaxSize(),
                    orbitEnabled = true,
                    cameraPosition = orbitCameraForBodyType(bodyType),
                    targetPosition = Position(0f, TARGET_Y, 0f),
                    onColorApplied = { colorApplied = it },
                )
            }
            if (!colorApplied) {
                BasicText(
                    "Não consegui trocar a cor deste modelo.",
                    style = JancarType.appTag.copy(color = c.muted),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            PaintPicker(
                current = paint,
                onPick = { paint = it },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
            )
        }
    }
}
