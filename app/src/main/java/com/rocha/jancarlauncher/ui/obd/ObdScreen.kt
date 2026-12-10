package com.rocha.jancarlauncher.ui.obd

import com.rocha.jancarlauncher.ui.components.focusRing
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.rocha.jancarlauncher.obd.ScanGate
import com.rocha.jancarlauncher.obd.ScanResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.OnPhotoSurfaces
import com.rocha.jancarlauncher.ui.components.PhotoBackdrop
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Abas da tela OBD (uma tela só desde a 1.17.0: antes eram OBD, OBD Cliente e Sensores ao vivo). */
enum class ObdTab(val label: String) { Conexao("CONEXÃO"), Sensores("SENSORES"), Viagens("VIAGENS"), Falhas("FALHAS") }

/**
 * Tudo do OBD numa tela (aberta pela chave inglesa da Home e por Ajustes › Carro › OBD): conexão do adaptador, sensores
 * ao vivo, viagens anteriores e scanner de falhas. Estilo do Painel: foto escurecida, cartões translúcidos.
 * Cada aba é um composable à parte: só a aberta fica composta (a leitura dos sensores para ao trocar de aba).
 */
@Composable
fun ObdScreen(
    onBack: () -> Unit,
    connectionTab: @Composable () -> Unit,
    sensorsTab: @Composable () -> Unit,
    tripsTab: @Composable () -> Unit,
    faultsTab: @Composable () -> Unit,
    initialTab: ObdTab = ObdTab.Conexao,
) {
    val c = JTheme.colors
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        PhotoBackdrop(dim = 0.86f)
        OnPhotoSurfaces {
            Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
                    Spacer(Modifier.width(16.dp))
                    BasicText("OBD", style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ObdTab.entries.forEach { t -> TabChip(t.label, t == tab) { tab = t } }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 18.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (tab) {
                        ObdTab.Conexao -> connectionTab()
                        ObdTab.Sensores -> sensorsTab()
                        ObdTab.Viagens -> tripsTab()
                        ObdTab.Falhas -> faultsTab()
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = JTheme.colors
    Box(
        Modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(if (selected) c.accent.copy(alpha = 0.25f) else c.surface)
            .focusRing().clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = if (selected) c.fg else c.muted, letterSpacing = 1.sp))
    }
}

/** Rota da tela OBD: lê do `JancarApp` (OBD, histórico, tabela de códigos). */
@Composable
fun ObdRoute(onBack: () -> Unit) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp
    val live by app.obd.live.collectAsState()
    var scanning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ScanResult?>(null) }
    var history by remember { mutableStateOf(emptyList<ScanResult>()) }
    val scope = rememberCoroutineScope()
    val currentTrip by app.obd.currentTrip.collectAsState()
    val gasCents by app.settings.gasPriceCents.collectAsState(initial = null)
    val ethCents by app.settings.ethanolPriceCents.collectAsState(initial = null)
    var trips by remember { mutableStateOf(emptyList<com.rocha.jancarlauncher.obd.TripRecord>()) }
    // Recarrega a lista quando a viagem atual some (acabou de ser fechada e gravada).
    LaunchedEffect(currentTrip == null) { trips = withContext(Dispatchers.IO) { app.tripStore.list() } }
    LaunchedEffect(Unit) { history = withContext(Dispatchers.IO) { app.scanHistory.list() } }
    // "Relatório para a Muse": gera o texto e abre o compartilhamento; falha = aviso, sem travar a tela.
    val context = androidx.compose.ui.platform.LocalContext.current
    val shareReport: () -> Unit = {
        scope.launch {
            if (!com.rocha.jancarlauncher.obd.MuseShare.shareReport(context, app)) {
                android.widget.Toast.makeText(context, "Não consegui gerar o relatório.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    ObdScreen(
        onBack = onBack,
        connectionTab = { com.rocha.jancarlauncher.ui.obdclient.ObdConnectionTab() },
        sensorsTab = { com.rocha.jancarlauncher.ui.obdclient.ObdSensorsTab() },
        tripsTab = { TripsTab(currentTrip, trips, gasCents, ethCents, onShareReport = shareReport) },
        faultsTab = {
            FaultsTab(
                canScan = ScanGate.allowed(live.speedKmh),
                scanning = scanning,
                result = result,
                history = history,
                catalog = app.dtcCatalog,
                onScan = {
                    scope.launch {
                        scanning = true
                        val r = app.obd.scan()
                        history = withContext(Dispatchers.IO) { app.scanHistory.add(r); app.scanHistory.list() }
                        result = r
                        scanning = false
                    }
                },
                vin = live.vin,
                freezeFrame = live.freezeFrame,
                extra = live.extra,
                onShareReport = shareReport,
            )
        },
    )
}
