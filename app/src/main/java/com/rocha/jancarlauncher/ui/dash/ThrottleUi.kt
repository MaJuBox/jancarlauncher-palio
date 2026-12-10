package com.rocha.jancarlauncher.ui.dash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Barra vertical do acelerador (estilo Gran Turismo): trilho apagado e enchimento verde de baixo para cima. */
@Composable
fun ThrottleBar(pct: Float?, modifier: Modifier = Modifier) {
    val p = dash
    val c = JTheme.colors
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Canvas(Modifier.width(26.dp).fillMaxHeight()) {
            val r = CornerRadius(6.dp.toPx())
            drawRoundRect(p.off, size = size, cornerRadius = r)
            val h = size.height * ((pct ?: 0f) / 100f)
            if (h > 0f) drawRoundRect(p.throttle, topLeft = Offset(0f, size.height - h), size = Size(size.width, h), cornerRadius = r)
        }
        Spacer(Modifier.width(8.dp))
        BasicText(
            pct?.let { "${it.toInt()}%" } ?: DashModel.DASH,
            style = JancarType.tileLabel.copy(color = if (pct == null) c.faint else p.throttle, fontSize = 20.sp, fontWeight = FontWeight.W600),
        )
    }
}

/** Gráfico dos últimos 30 s do acelerador: linha verde com área translúcida; amostra sem dado abre um vão. */
@Composable
fun ThrottleTrace(points: List<Pair<Float, Float?>>, modifier: Modifier = Modifier) {
    val p = dash
    Canvas(modifier) {
        // Fundo: linhas de 0, 50 e 100%.
        for (f in listOf(0f, 0.5f, 1f)) {
            val y = size.height * (1f - f)
            drawLine(p.off, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        var run = mutableListOf<Offset>()
        fun flush() {
            if (run.size >= 2) {
                val line = Path().apply { moveTo(run[0].x, run[0].y); run.drop(1).forEach { lineTo(it.x, it.y) } }
                val area = Path().apply {
                    moveTo(run[0].x, size.height); run.forEach { lineTo(it.x, it.y) }; lineTo(run.last().x, size.height); close()
                }
                drawPath(area, p.throttle.copy(alpha = 0.18f))
                drawPath(line, p.throttle, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            run = mutableListOf()
        }
        for ((x, y) in points) {
            if (y == null) flush() else run.add(Offset(x * size.width, size.height * (1f - y.coerceIn(0f, 100f) / 100f)))
        }
        flush()
    }
}
