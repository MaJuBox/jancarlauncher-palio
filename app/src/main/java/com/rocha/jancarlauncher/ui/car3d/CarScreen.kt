package com.rocha.jancarlauncher.ui.car3d

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.Trip
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.dash.DashModel
import com.rocha.jancarlauncher.ui.dash.GearModel
import com.rocha.jancarlauncher.ui.dash.ModeButton
import com.rocha.jancarlauncher.ui.dash.shiftBlink
import com.rocha.jancarlauncher.ui.dash.rememberGear
import com.rocha.jancarlauncher.ui.dash.TURN_BLINK_HALF_MS
import com.rocha.jancarlauncher.ui.dash.dash
import com.rocha.jancarlauncher.ui.dash.latched
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tela do Palio (aberta pelo Painel). Arranjo "A": o **painel de instrumentos original** do carro redesenhado —
 * conta-giros à esquerda, velocímetro à direita — e, no meio, a **foto real** do Palio ([CarPhoto]) com faróis/setas/portas
 * por cima, setas do painel e o visor âmbar. Antes repetia o Painel (faixa de RPM e números); agora cada tela tem seu
 * papel. Mesmos dados do Painel ([DashModel.reading]) + consumo/viagem do OBD; nada aqui é simulado.
 *
 * Variante Palio no tablet: sem CAN e sem ICar, os indicadores de portas, faróis e setas não existem — eles somem
 * (sem dado = sem desenho) e o giro, a velocidade, a água e o consumo vêm do OBD-II. O aviso "Sem dados do carro" só
 * aparece quando nem o CAN nem o OBD estão conectados.
 */
@Composable
fun CarRoute(onBack: () -> Unit, onOpenLibrary: () -> Unit = {}) {
    val app = LocalContext.current.applicationContext as JancarApp
    val car by app.carService.state.collectAsState()
    // CAN: a conexão é contada (Painel e Carro podem estar na tela ao mesmo tempo durante a troca).
    val can = app.canBus
    DisposableEffect(can) {
        can.connect()
        onDispose { can.disconnect() }
    }
    val canConnected by can.connected.collectAsState()
    val canDash by can.dashboard.collectAsState()
    val canCabin by can.cabin.collectAsState()
    val canLights by can.lights.collectAsState()
    val obdLive by app.obd.live.collectAsState()
    val obdTrip by app.obd.trip.collectAsState()
    val savedMode by app.settings.driveMode.collectAsState(initial = null)
    val health by app.health.health.collectAsState()
    val savedPaint by app.settings.carPaint.collectAsState(initial = null)
    val carId by app.settings.carId.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    CarScreen(
        DashModel.reading(car, canDash, canCabin, canLights, obdLive), canConnected, onBack, obdLive, obdTrip,
        DashModel.DriveMode.fromName(savedMode),
        onModeChange = { scope.launch { app.settings.setDriveMode(it.name) } },
        health = health,
        paint = CarPaint.fromName(savedPaint),
        onPaintChange = { scope.launch { app.settings.setCarPaint(it.name) } },
        carId = carId,
        onOpenLibrary = onOpenLibrary,
    )
}

@Composable
fun CarScreen(
    reading: DashModel.Reading,
    canConnected: Boolean,
    onBack: () -> Unit,
    obdLive: ObdClient.Live = ObdClient.Live(),
    trip: Trip = Trip(),
    mode: DashModel.DriveMode = DashModel.DriveMode.Daily,
    onModeChange: (DashModel.DriveMode) -> Unit = {},
    /** Tamanho/intensidade das luzes da foto (a prévia de debug troca para testar; o app usa [CarPhoto.TUNING]). */
    lightTuning: CarPhoto.Tuning = CarPhoto.TUNING,
    /** Avisos de bateria/água pelo OBD: acende a luz da bateria no conta-giros. */
    health: DashModel.Health = DashModel.Health(),
    /** Cor do Palio (só por diversão; toque na foto abre a fileira de cores). */
    paint: CarPaint = CarPaint.Original,
    onPaintChange: (CarPaint) -> Unit = {},
    /** Carro da biblioteca em uso (id); null = Palio. */
    carId: String? = null,
    /** Abre a biblioteca de carros (trocar o carro / importar da galeria). */
    onOpenLibrary: () -> Unit = {},
) {
    // Painel de carro é escuro de verdade: esta tela fica sempre no tema escuro.
    JancarTheme(dark = true) {
        CarScreenContent(reading, canConnected, onBack, obdLive, trip, mode, onModeChange, lightTuning, health, paint, onPaintChange, carId, onOpenLibrary)
    }
}

@Composable
private fun CarScreenContent(
    reading: DashModel.Reading,
    canConnected: Boolean,
    onBack: () -> Unit,
    obdLive: ObdClient.Live,
    trip: Trip,
    mode: DashModel.DriveMode,
    onModeChange: (DashModel.DriveMode) -> Unit,
    lightTuning: CarPhoto.Tuning,
    health: DashModel.Health,
    paint: CarPaint,
    onPaintChange: (CarPaint) -> Unit,
    carId: String? = null,
    onOpenLibrary: () -> Unit = {},
) {
    val c = JTheme.colors
    val photo by rememberCarPhoto(carId)
    // Fileira de cores: abre tocando na foto e some 6 s depois do último toque.
    var picking by remember { mutableStateOf(false) }
    var touchedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(picking, touchedAt) { if (picking) { delay(6_000); picking = false } }
    val r = reading

    // Setas: mesmo pisca do Painel (o CAN manda a alavanca fixa em 1); seta do painel e da foto piscam juntas.
    val left = latched(r.turnLeft == true)
    val right = latched(r.turnRight == true)
    val blinking = left || right
    var lit by remember { mutableStateOf(true) }
    LaunchedEffect(blinking) {
        lit = true
        while (blinking) {
            delay(TURN_BLINK_HALF_MS)
            lit = !lit
        }
    }
    var graceOver by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(4_000); graceOver = true }
    // Sem CAN e sem OBD = sem dados; com OBD (tablet) o painel funciona só com o ELM327.
    val noCarData = graceOver && !canConnected && obdLive.status != ObdClient.Status.Connected
    // Marcha e sugestão de troca (mesmo modo DIA A DIA / BRAVO do Painel), no visor como nos VW mais novos.
    val gear = rememberGear(r.rpm, r.speed)
    val gearHint = GearModel.hintText(GearModel.suggest(gear, r.rpm, r.speed, mode))

    // O painel é uma composição fixa (relógios + foto + visor, desenhada para 1024×534 dp). Com "Tamanho da interface"
    // Grande/Extra a área útil encolhe em dp e a foto passava por cima dos relógios; aqui a tela se ajusta sozinha
    // à área (nunca cresce além do desenho): o fator cancela o aumento do tamanho da interface só nesta tela.
    BoxWithConstraints(Modifier.fillMaxSize().background(ClusterBg)) {
        val fit = minOf(1f, maxWidth.value / DESIGN_W, maxHeight.value / DESIGN_H)
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * fit, base.fontScale)) {
        Box(Modifier.fillMaxSize()) {
        // Área útil da central ~534dp de altura (a barra da Jancar ocupa o topo).
        Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                JIconButton(JIcons.Back, "Voltar", onBack)
                Spacer(Modifier.width(16.dp))
                BasicText(if (carId == CarLibrary.CUSTOM_ID) "GALERIA" else (carId ?: "palio").uppercase(), style = JancarType.caption.copy(color = c.faint))
                Spacer(Modifier.weight(1f))
                if (noCarData) BasicText("Sem dados do carro", style = JancarType.appTag.copy(color = dash.warn))
                Spacer(Modifier.width(20.dp))
                JIconButton(JIcons.Gallery, "Trocar carro (biblioteca)", onOpenLibrary)
                Spacer(Modifier.width(12.dp))
                // Modo do shift light (o mesmo do Painel: trocado aqui, vale lá).
                ModeButton(mode) { onModeChange(mode.next()) }
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                val atShift = DashModel.shiftStage(r.rpm, mode) == DashModel.ShiftStage.Shift
                AnalogGauge(
                    GaugeKind.Tach, r.rpm, PalioCluster.coolantFraction(obdLive), lamp = r.anyHeadlight, lampHigh = r.highBeamOn == true,
                    size = GAUGE, modifier = Modifier.align(Alignment.CenterStart),
                    shiftMode = mode,
                    shiftBlink = if (atShift) shiftBlink() else null,
                    battery = health.batteryV?.let { health.battery != null },
                )
                AnalogGauge(
                    GaugeKind.Speed, r.speed, PalioCluster.fuelFraction(r.fuelLiters), lamp = null,
                    size = GAUGE, modifier = Modifier.align(Alignment.CenterEnd),
                )
                // Foto maior (pedido do dono, 2026-11-15: "aumentar o tamanho do carro"): a coluna sobe para o topo,
                // onde os relógios redondos se afastam do meio, e a foto passa por cima do espaço entre eles.
                Column(
                    Modifier.align(Alignment.TopCenter).padding(top = PHOTO_TOP).width(PHOTO_W),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.size(width = PHOTO_W, height = PHOTO_H), contentAlignment = Alignment.Center) {
                        when (val ph = photo) {
                            is PhotoLoad.Ready -> CarPhotoView(
                                ph.image, CarPhoto.specFor(carId),
                                headlights = r.anyHeadlight,
                                highBeam = r.highBeamOn == true,
                                turnLeftLit = left && lit,
                                turnRightLit = right && lit,
                                doors = r.doors,
                                modifier = Modifier.fillMaxSize().clickable(
                                    enabled = paintAvailable(ph.body),
                                    onClickLabel = "Trocar a cor do carro",
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { picking = !picking; touchedAt = System.currentTimeMillis() },
                                fogLights = r.fogOn == true,
                                tuning = lightTuning,
                                body = ph.body,
                                paint = paint,
                            )
                            PhotoLoad.Missing -> BasicText("Foto do carro não encontrada", style = JancarType.body.copy(color = c.faint))
                            PhotoLoad.Loading -> {}
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClusterArrow(left = true, on = left && lit)
                        ClusterLcd(r.outsideTempC, r.odoKm, trip, gear = gear, hint = gearHint)
                        ClusterArrow(left = false, on = right && lit)
                    }
                    // Foto da galeria sem máscara: a troca de cor fica desligada (e a tela avisa).
                    if (carId == CarLibrary.CUSTOM_ID && photo is PhotoLoad.Ready && (photo as PhotoLoad.Ready).body == null) {
                        BasicText(
                            "Troca de cor indisponível para esta foto (não consegui separar a lataria).",
                            style = JancarType.appTag.copy(color = c.muted),
                        )
                    }
                    // Portas abertas: balão com o nome em cima de cada uma, na própria foto (CarPhotoView).
                }
            }
        }
        if (picking) {
            PaintPicker(
                current = paint,
                onPick = { onPaintChange(it); touchedAt = System.currentTimeMillis() },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
            )
        }
        }
        }
    }
}

/** Área para a qual o painel foi desenhado (a central 1024×600 menos a barra da Jancar). */
private const val DESIGN_W = 1024f
private const val DESIGN_H = 534f
private val GAUGE = 330.dp
/** Caixa da foto do carro (a foto tem proporção ~1,78:1). Antes 290×156; maior que isso encosta nos relógios. */
private val PHOTO_W = 372.dp
private val PHOTO_H = 210.dp
private val PHOTO_TOP = 4.dp
private val ClusterBg = Color(0xFF060709)
