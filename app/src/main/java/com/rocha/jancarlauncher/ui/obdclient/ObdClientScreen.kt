package com.rocha.jancarlauncher.ui.obdclient

import com.rocha.jancarlauncher.ui.components.focusRing
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.obd.AdapterChoice
import com.rocha.jancarlauncher.obd.AdapterFinder
import com.rocha.jancarlauncher.obd.Found
import com.rocha.jancarlauncher.obd.Mark
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.ObdProblem
import com.rocha.jancarlauncher.obd.ObdLogLines
import com.rocha.jancarlauncher.obd.SensorChecklist
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.OnPhotoSurfaces
import com.rocha.jancarlauncher.ui.components.PhotoBackdrop
import com.rocha.jancarlauncher.ui.dash.dash
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/**
 * Aba Conexão da tela OBD: liga o [ObdClient] e o [AdapterFinder] ao desenho ([ObdConnectionBody]).
 * Só lê o estado do OBD; o socket é do [ObdClient] (o ELM327 aceita uma conexão só).
 */
@Composable
fun ObdConnectionTab() {
    val context = LocalContext.current
    val app = context.applicationContext as JancarApp
    val live by app.obd.live.collectAsState()
    val chosen by app.settings.obdAdapter.collectAsState(initial = null)
    val finder = remember { AdapterFinder(context) }
    DisposableEffect(Unit) { onDispose { finder.release() } }
    val finderState by finder.state.collectAsState()
    var pending by remember { mutableStateOf<Found?>(null) }
    // Pareou o aparelho que o dono tocou: escolhe e conecta.
    LaunchedEffect(finderState.found, pending) {
        val p = pending ?: return@LaunchedEffect
        if (finderState.found.any { it.address == p.address && it.bonded }) {
            app.obd.choose(p.address, p.name)
            pending = null
        }
    }
    // Voltar das Configurações de Bluetooth do Android: relê os pareados (a lista não avisa sozinha).
    var resumes by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { resumes++ }
    // Pedir as permissões de Bluetooth em tempo de execução (no tablet, Android 12+,
    // o app nasce sem elas e a tela fica em "Sem permissão de Bluetooth" sem botão para resolver).
    var permissionTick by remember { mutableIntStateOf(0) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionTick++
    }
    val bonded = remember(finderState.found, chosen, resumes, permissionTick) { AdapterChoice.order(finder.bonded(), chosen?.first) }
    // Linhas do registro: relidas quando o estado do OBD muda (conectou, caiu, escolheu...).
    val logLines = remember(live.status, live.problem, chosen, finderState.message) { ObdLogLines.recent(app.log.lines()) }

    ObdConnectionBody(
        live = live,
        chosenAddress = chosen?.first,
        bonded = bonded,
        finder = finderState,
        canSearch = AdapterChoice.canSearch(live.speedKmh),
        logLines = logLines,
        onReconnect = { app.obd.reconnectNow() },
        onForget = { app.obd.forget() },
        onChoose = { app.obd.choose(it.address, it.name) },
        onSearch = { finder.startSearch() },
        onPair = { f -> if (f.bonded) app.obd.choose(f.address, f.name) else { pending = f; finder.pair(f.address) } },
        onBluetoothSettings = {
            try { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            catch (_: ActivityNotFoundException) { }
        },
        showPermissionButton = live.problem == ObdProblem.NoPermission || !hasObdPermissions(context),
        onRequestPermission = { permissionLauncher.launch(obdPermissions(context)) },
    )
}

/** Permissões que o OBD precisa: no Android 12+ são as de Bluetooth (runtime); antes, a localização. */
private fun obdPermissions(context: android.content.Context): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

/** `true` quando todas as permissões do OBD já foram concedidas. */
private fun hasObdPermissions(context: android.content.Context): Boolean =
    obdPermissions(context).all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

/** O desenho da aba, sem dependência do app (a prévia de debug o usa com estados falsos). */
@Composable
fun ObdConnectionBody(
    live: ObdClient.Live,
    chosenAddress: String?,
    bonded: List<Found>,
    finder: AdapterFinder.State,
    canSearch: Boolean,
    logLines: List<String>,
    onReconnect: () -> Unit,
    onForget: () -> Unit,
    onChoose: (Found) -> Unit,
    onSearch: () -> Unit,
    onPair: (Found) -> Unit,
    onBluetoothSettings: () -> Unit,
    showPermissionButton: Boolean = false,
    onRequestPermission: () -> Unit = {},
) {
    ConnectionCard(live, chosenAddress, bonded, finder, canSearch, onReconnect, onForget, onChoose, onSearch, onPair, onBluetoothSettings, showPermissionButton, onRequestPermission)
    EventsCard(logLines)
}

@Composable
internal fun Card(title: String, content: @Composable () -> Unit) {
    val c = JTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.RadiusButton)).background(c.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText(title, style = JancarType.caption.copy(color = c.faint, fontSize = 13.sp))
        content()
    }
}

@Composable
private fun ConnectionCard(
    live: ObdClient.Live, chosenAddress: String?, bonded: List<Found>, finder: AdapterFinder.State, canSearch: Boolean,
    onReconnect: () -> Unit, onForget: () -> Unit, onChoose: (Found) -> Unit, onSearch: () -> Unit,
    onPair: (Found) -> Unit, onBluetoothSettings: () -> Unit,
    showPermissionButton: Boolean = false, onRequestPermission: () -> Unit = {},
) {
    val c = JTheme.colors
    val (dot, text) = stateLine(live)
    Card("CONEXÃO") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("●", style = JancarType.tileLabel.copy(color = dot))
            Spacer(Modifier.width(10.dp))
            BasicText(text, style = JancarType.tileLabel.copy(color = c.fg))
            live.batteryV?.takeIf { live.status == ObdClient.Status.Connected }?.let {
                Spacer(Modifier.width(14.dp))
                BasicText("%.1f V".format(it), style = JancarType.body.copy(color = c.muted))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showPermissionButton) Btn("Permitir Bluetooth", true, onRequestPermission)
            Btn("Reconectar", true, onReconnect)
            Btn("Trocar adaptador", chosenAddress != null, onForget)
            Btn("Configurações de Bluetooth", true, onBluetoothSettings)
        }
        BasicText("APARELHOS PAREADOS", style = JancarType.caption.copy(color = c.faint, fontSize = 12.sp))
        if (bonded.isEmpty()) BasicText("Nenhum aparelho pareado", style = JancarType.body.copy(color = c.muted))
        bonded.forEach { DeviceRow(it, chosen = it.address == chosenAddress, label = null) { onChoose(it) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn(if (finder.searching) "Procurando…" else "Procurar adaptadores", canSearch && !finder.searching, onSearch)
            if (!canSearch) BasicText("Pare o carro para procurar", style = JancarType.body.copy(color = dash.warn))
        }
        finder.message?.let { BasicText(it, style = JancarType.body.copy(color = dash.warn)) }
        finder.found.filter { f -> bonded.none { it.address == f.address } }.forEach {
            DeviceRow(it, chosen = false, label = if (finder.pairing == it.address) "pareando…" else "parear") { onPair(it) }
        }
    }
}

private fun stateLine(live: ObdClient.Live): Pair<Color, String> = when (live.status) {
    ObdClient.Status.Connected -> Color(0xFF22C55E) to "Conectado · ${live.adapter ?: "adaptador"}"
    ObdClient.Status.NoFuelData -> Color(0xFFFFB43A) to "Conectado · ${live.adapter ?: "adaptador"} (o carro não informa o ar do motor)"
    ObdClient.Status.Connecting -> Color(0xFFFFB43A) to ("Conectando…" + (live.problem?.let { " — ${it.text()}" } ?: ""))
    ObdClient.Status.NoAdapter -> Color(0xFFE5484D) to (live.problem?.text() ?: "Nenhum adaptador OBD pareado")
    ObdClient.Status.Off -> Color(0xFF888D94) to "OBD desligado"
}

@Composable
private fun DeviceRow(f: Found, chosen: Boolean, label: String?, onClick: () -> Unit) {
    val c = JTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(if (chosen) c.accent.copy(alpha = 0.22f) else c.surfaceHover)
            .focusRing().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(f.title, style = JancarType.chip.copy(color = c.fg))
            if (f.name != null) BasicText(f.address, style = JancarType.appTag.copy(color = c.faint))
        }
        val tag = label ?: if (chosen) "escolhido" else if (f.looksObd) "parece OBD" else ""
        if (tag.isNotEmpty()) BasicText(tag, style = JancarType.appTag.copy(color = if (chosen) c.accent else c.muted))
    }
}

@Composable
internal fun SensorsCard(live: ObdClient.Live, connected: Boolean) {
    val c = JTheme.colors
    Card("SENSORES (o que o app usa)") {
        SensorChecklist.rows(live.supported, connected, live.batteryV).forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (sym, col) = when (row.mark) {
                    Mark.Yes -> "✓" to Color(0xFF22C55E)
                    Mark.No -> "✗" to Color(0xFFE5484D)
                    Mark.Unknown -> "—" to c.faint
                }
                BasicText(sym, style = JancarType.tileLabel.copy(color = col), modifier = Modifier.width(34.dp))
                BasicText(row.label, style = JancarType.body.copy(color = c.fg))
            }
        }
        BasicText(SensorChecklist.consumptionSummary(live.supported, connected), style = JancarType.body.copy(color = c.muted))
    }
}

@Composable
private fun EventsCard(logLines: List<String>) {
    val c = JTheme.colors
    Card("ÚLTIMOS EVENTOS DO OBD") {
        if (logLines.isEmpty()) BasicText("Sem eventos", style = JancarType.body.copy(color = c.muted))
        logLines.forEach { BasicText(it, style = JancarType.appTag.copy(color = c.muted, fontSize = 14.sp)) }
    }
}

@Composable
private fun Btn(label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = JTheme.colors
    Box(
        Modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(if (enabled) c.surfaceHover else c.surface)
            .focusRing().clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = if (enabled) c.fg else c.faint))
    }
}
