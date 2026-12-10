package com.rocha.jancarlauncher.ui.obdclient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.PidCatalog
import com.rocha.jancarlauncher.obd.PidInfo
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.OnPhotoSurfaces
import com.rocha.jancarlauncher.ui.components.PhotoBackdrop
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Aba Sensores da tela OBD (pedido do dono, 2026-12-05: "traga todos os sensores que consegue ler"): o que o app usa
 * (✓/✗) e todos os PIDs padrão do modo 01 que o carro disse suportar e que a norma permite mostrar em número
 * ([PidCatalog]), lidos um de cada vez pela porta do [ObdClient] (o Painel continua atualizando entre uma leitura e
 * outra). A leitura só roda enquanto a aba está aberta. Só leitura.
 */
@Composable
fun ObdSensorsTab() {
    val app = LocalContext.current.applicationContext as JancarApp
    val live by app.obd.live.collectAsState()
    val connected = live.status == ObdClient.Status.Connected || live.status == ObdClient.Status.NoFuelData
    val (known, other) = remember(live.supported) { PidCatalog.split(live.supported) }
    val values = remember { mutableStateMapOf<Int, Float?>() }
    LaunchedEffect(known, connected) {
        if (!connected) return@LaunchedEffect
        while (isActive) {
            for (p in known) values[p.pid] = app.obd.readPid(p)
            delay(200)
        }
    }
    ObdSensorsBody(live, connected, known, other, values)
}

/** O desenho da aba, sem dependência do app. */
@Composable
fun ObdSensorsBody(
    live: ObdClient.Live,
    connected: Boolean,
    known: List<PidInfo>,
    other: List<Int>,
    values: Map<Int, Float?>,
) {
    val c = JTheme.colors
    val answering = known.count { values[it.pid] != null }
    SensorsCard(live, connected)
    BasicText(
        when {
            !connected -> "Adaptador desconectado. Conecte na aba Conexão."
            known.isEmpty() -> "O carro não informou nenhum sensor com leitura numérica."
            else -> "$answering respondendo de ${known.size} que o carro informa"
        },
        style = JancarType.appTag.copy(color = c.muted, fontSize = 14.sp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        known.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { SensorCell(it, values[it.pid], Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (other.isNotEmpty()) {
            BasicText(
                "Também informados, sem leitura numérica aqui: " + other.joinToString(", ") { "%02X".format(it) },
                style = JancarType.appTag.copy(color = c.faint, fontSize = 13.sp),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun SensorCell(info: PidInfo, value: Float?, modifier: Modifier) {
    val c = JTheme.colors
    Row(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(Dimens.RadiusButton)).background(c.surface).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(info.name, style = JancarType.body.copy(color = c.fg, fontSize = 17.sp), maxLines = 2)
            BasicText("PID %02X".format(info.pid), style = JancarType.appTag.copy(color = c.faint, fontSize = 12.sp))
        }
        Spacer(Modifier.width(10.dp))
        BasicText(
            info.format(value),
            style = JancarType.clockLarge.copy(
                color = if (value == null) c.faint else c.fg, fontSize = 30.sp, lineHeight = 32.sp,
                fontWeight = FontWeight.W500, letterSpacing = 0.sp, fontFeatureSettings = "tnum",
            ),
        )
        if (info.unit.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            BasicText(info.unit, style = JancarType.tileLabel.copy(color = c.muted))
        }
    }
}
