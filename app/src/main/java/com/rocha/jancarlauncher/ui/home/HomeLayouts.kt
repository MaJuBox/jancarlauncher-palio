package com.rocha.jancarlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.launch.AppTargets
import com.rocha.jancarlauncher.launch.SettingsActions
import com.rocha.jancarlauncher.media.NowPlayingState
import com.rocha.jancarlauncher.system.AdbStatus
import com.rocha.jancarlauncher.system.WifiStatus
import com.rocha.jancarlauncher.ui.UiActions
import com.rocha.jancarlauncher.ui.components.focusRing
import com.rocha.jancarlauncher.ui.components.JIcon
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.MainTile
import com.rocha.jancarlauncher.ui.components.Pressable
import com.rocha.jancarlauncher.ui.components.QuickChip
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Um botão da Home: ícone, nome e ação (apps grandes e atalhos). */
data class HomeItem(val key: String, val icon: ImageVector, val label: String, val onClick: () -> Unit)

/**
 * Tudo que a Home mostra e faz, para cada tema ([HomeLayout]) só arrumar as peças do seu jeito: os mesmos dados e as
 * mesmas ações em todos os temas.
 */
class HomeParts(
    val clock: ClockInfo,
    val wifi: WifiStatus,
    val adbStatus: AdbStatus,
    val actions: UiActions,
    val nowPlaying: NowPlayingState,
    val onPlay: () -> Unit,
    val onPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onToggleTheme: () -> Unit,
    /** Toque longo no botão de tema (ou o atalho do painel de brilho): abre a galeria de temas. */
    val onOpenThemes: () -> Unit,
    val onOpenObd: () -> Unit,
    /** O chip "Ajustes" (e a engrenagem do tema Central): os ajustes do launcher. */
    val onOpenSettings: () -> Unit,
    val onToggleBrightness: () -> Unit,
    val onOpenDrawer: () -> Unit,
    val onOpenDash: () -> Unit,
    val onScreenOff: () -> Unit,
    val onOpenAdbSettings: () -> Unit,
    /** Abre o app da fonte do que toca (toque no texto do player); `null` = fonte desconhecida. */
    val onOpenSource: (() -> Unit)? = null,
    /** Atalhos escondidos nos Ajustes › Atalhos (não aparecem na Home). */
    val hiddenApps: Set<String> = emptySet(),
) {
    val apps = listOf(
        HomeItem("auto", JIcons.Auto, "Auto") { actions.openAuto() },
        HomeItem("music", JIcons.Music, "Música") { actions.open(AppTargets.MUSIC) },
        HomeItem("radio", JIcons.Radio, "Rádio") { actions.open(AppTargets.RADIO) },
        // Chamadas no lugar do Vídeo (pedido do usuário, 2026-11-15); o Vídeo foi para a gaveta.
        HomeItem("calls", JIcons.Phone, "Chamadas") { actions.open(AppTargets.CALLS) },
        // Falar com a Muse por voz: abre https://muse.ai no navegador do tablet (a voz é pelo microfone do
        // tablet, no navegador; não há assistente de voz nativo dentro do launcher). Pedido da Mayra, 2026-12-09.
        HomeItem("muse", JIcons.Mic, "Muse") { actions.openMuse() },
    ).filter { it.key !in hiddenApps }
    val shortcuts = listOf(
        HomeItem("wifi", JIcons.Wifi, "Wi-Fi") { actions.openSettings(SettingsActions.WIFI) },
        HomeItem("bt", JIcons.Bluetooth, "Bluetooth") { actions.openSettings(SettingsActions.BLUETOOTH) },
        HomeItem("gps", JIcons.Gps, "GPS") { actions.openSettings(SettingsActions.LOCATION) },
        HomeItem("settings", JIcons.Settings, "Ajustes") { onOpenSettings() },
    )
}

// ---------- Peças ----------

@Composable
fun HomeParts.Clock(timeSize: Int = 92, horizontal: Alignment.Horizontal = Alignment.Start, dateExtra: String? = null) {
    val c = JTheme.colors
    Column(horizontalAlignment = horizontal, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(clock.time, style = JancarType.clockLarge.copy(color = c.fg, fontSize = timeSize.sp, lineHeight = timeSize.sp))
        BasicText(
            if (dateExtra != null) "${clock.date} · $dateExtra" else clock.date,
            // Cor principal a 75% + sombra na cor do fundo: a data cinza (muted) sumia sobre as partes claras da foto (Dock, Tocando, Central).
            style = JancarType.date.copy(color = c.fg.copy(alpha = 0.75f), shadow = Shadow(color = c.bg.copy(alpha = 0.9f), blurRadius = 8f)),
        )
    }
}

/** Linha de status: Wi-Fi (ícone + nome, toque abre o Wi-Fi), ADB e "MULTIMÍDIA". */
@Composable
fun HomeParts.StatusLine(showLabel: Boolean = true) {
    val c = JTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (wifi.connected) {
            Row(
                modifier = Modifier.focusRing().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = "Configurações de Wi-Fi",
                    onClick = { actions.openSettings(SettingsActions.WIFI) },
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                JIcon(JIcons.Wifi, c.muted, 14.dp)
                BasicText(
                    wifi.ssid ?: "Wi-Fi conectado",
                    style = JancarType.appTag.copy(color = c.muted),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        if (adbStatus != AdbStatus.Disabled) {
            Row(
                modifier = Modifier.focusRing().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenAdbSettings,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                JIcon(JIcons.Usb, c.muted, 13.dp)
                BasicText(
                    if (adbStatus is AdbStatus.EnabledConnected) "ADB conectado" else "ADB ativo",
                    style = JancarType.appTag.copy(color = c.muted),
                )
            }
        }
        if (showLabel) BasicText("MULTIMÍDIA", style = JancarType.caption.copy(color = c.faint))
    }
}

/**
 * Os botões do topo em grupos (1.17.0): [OBD] · [claro/escuro (segurar abre a galeria) + brilho] · [apps + Painel] ·
 * [apagar tela]. 5 dp dentro do grupo e 13 dp entre grupos (a soma é a mesma de antes: 6 botões a 10 dp); o "Apagar tela" fica por último, isolado.
 */
@Composable
fun HomeParts.TopButtons(size: Dp = Dimens.TopButton, iconSize: Dp = Dimens.TopButtonIcon, vertical: Boolean = false) {
    val groups: List<@Composable () -> Unit> = listOf(
        { JIconButton(JIcons.Wrench, "OBD: conexão do adaptador", onOpenObd, size = size, iconSize = iconSize) },
        {
            JIconButton(
                JIcons.ThemeToggle, "Alternar tema claro/escuro (segure para escolher o tema da Home)", onToggleTheme,
                size = size, iconSize = iconSize, onLongClick = onOpenThemes,
            )
            JIconButton(JIcons.Brightness, "Ajustar brilho", onToggleBrightness, size = size, iconSize = iconSize)
        },
        {
            JIconButton(JIcons.Grid, "Ver todos os apps", onOpenDrawer, size = size, iconSize = iconSize)
            JIconButton(JIcons.Gauge, "Painel de velocidade", onOpenDash, size = size, iconSize = iconSize)
        },
        { JIconButton(JIcons.Power, "Apagar tela", onScreenOff, size = size, iconSize = iconSize) },
    )
    if (vertical) Column(verticalArrangement = Arrangement.spacedBy(TOP_GROUP_GAP)) {
        groups.forEach { g -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { g() } }
    } else Row(horizontalArrangement = Arrangement.spacedBy(TOP_GROUP_GAP)) {
        groups.forEach { g -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { g() } }
    }
}

private val TOP_GROUP_GAP = 13.dp

@Composable
fun HomeParts.Chips() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        shortcuts.forEach { QuickChip(it.icon, it.label, it.onClick) }
    }
}

/** Os 4 blocos grandes (o tocado fica meio apagado 0,8 s, como antes, para mostrar que abriu). */
@Composable
fun HomeParts.Tiles(modifier: Modifier = Modifier, spacing: Dp = 18.dp, compact: Boolean = false) {
    var opening by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(opening) {
        if (opening != null) { kotlinx.coroutines.delay(800); opening = null }
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
        apps.forEach { app ->
            MainTile(
                app.icon, app.label, { opening = app.key; app.onClick() },
                Modifier.weight(1f).alpha(if (opening == app.key) 0.6f else 1f),
                compact = compact,
            )
        }
    }
}

/** Player da Home (todos os temas): [card] = Cartão; senão Barra. Sempre visível; ocioso = Música · Rádio. */
@Composable
fun HomeParts.Player(card: Boolean, modifier: Modifier = Modifier) {
    // Por chave, não por índice: com atalhos escondidos os índices mudam (ver HomeParts.hiddenApps).
    val a = PlayerActions(
        onPlay, onPause, onNext, onPrevious,
        onOpenMusic = apps.firstOrNull { it.key == "music" }?.onClick ?: {},
        onOpenRadio = apps.firstOrNull { it.key == "radio" }?.onClick ?: {},
        onOpenSource = onOpenSource,
    )
    if (card) PlayerCard(nowPlaying, a, modifier) else PlayerBar(nowPlaying, a, modifier)
}

/** Botão do dock: ícone + nome lado a lado, altura de toque folgada (68dp). */
@Composable
fun DockButton(item: HomeItem, modifier: Modifier = Modifier, height: Dp = 68.dp) {
    val c = JTheme.colors
    Pressable(onClick = item.onClick, shape = RoundedCornerShape(16.dp), modifier = modifier.height(height), description = item.label) { pressed, focused ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JIcon(item.icon, if (pressed || focused) c.accent else c.icon, 24.dp)
            BasicText(item.label, style = JancarType.tileLabel.copy(color = c.fg, fontSize = 18.sp), maxLines = 1, softWrap = false)
        }
    }
}

/** Botão redondo só com ícone (atalhos), com o nome para leitor de tela. */
@Composable
fun RoundIcon(item: HomeItem, size: Dp = 56.dp, iconSize: Dp = 22.dp, onLongClick: (() -> Unit)? = null) {
    val c = JTheme.colors
    Pressable(onClick = item.onClick, shape = CircleShape, modifier = Modifier.size(size), description = item.label, onLongClick = onLongClick) { pressed, _ ->
        JIcon(item.icon, if (pressed) c.fg else c.icon, iconSize)
    }
}

@Composable
private fun Divider(vertical: Boolean = true, length: Dp = 44.dp) {
    val c = JTheme.colors
    Box(
        (if (vertical) Modifier.width(1.dp).height(length) else Modifier.height(1.dp).width(length))
            .background(c.fg.copy(alpha = 0.12f)),
    )
}

/** Faixa de fundo arredondada (dock, barras). */
@Composable
private fun Bar(modifier: Modifier = Modifier, radius: Dp = 26.dp, content: @Composable () -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(radius)
    Box(modifier.background(c.bg.copy(alpha = 0.86f), shape).border(1.dp, c.fg.copy(alpha = 0.07f), shape)) { content() }
}

// ---------- Temas (arranjos) ----------

/** Véu de cada tema por cima da foto (alfas de cima para baixo), para o texto ficar legível onde ele está. */
fun HomeLayout.veil(): List<Pair<Float, Float>> = when (this) {
    HomeLayout.Dock -> listOf(0f to .78f, .30f to .15f, .50f to 0f, .72f to .15f, 1f to .80f)
    HomeLayout.Tocando -> listOf(0f to .80f, .35f to .45f, .60f to .35f, 1f to .80f)
    HomeLayout.Central -> listOf(0f to .80f, .34f to .30f, .55f to .10f, 1f to .78f)
    HomeLayout.Carro -> listOf(0f to .82f, .34f to .50f, .55f to .30f, 1f to .80f)
    HomeLayout.Grade -> listOf(0f to .55f, .30f to .10f, .65f to .25f, 1f to .88f)
    HomeLayout.Atual -> listOf(0f to .82f, .32f to .66f, .55f to .40f, 1f to .75f)
}

/** Desenha o tema escolhido. */
@Composable
fun BoxScope.HomeArrangement(layout: HomeLayout, p: HomeParts) {
    when (layout) {
        HomeLayout.Atual -> LayoutAtual(p)
        HomeLayout.Dock -> LayoutDock(p)
        HomeLayout.Tocando -> LayoutTocando(p)
        HomeLayout.Central -> LayoutCentral(p)
        HomeLayout.Carro -> LayoutCarro(p)
        HomeLayout.Grade -> LayoutGrade(p)
    }
}


/** A · o arranjo de sempre: relógio e botões em cima, "Tocando agora", atalhos e os 4 blocos embaixo. */
@Composable
private fun LayoutAtual(p: HomeParts) = BoxWithConstraints(Modifier.fillMaxSize()) {
    // Altura útil abaixo de 450dp (Tamanho da interface Extra): relógio menor, blocos mais baixos, margens menores;
    // sem isso os blocos perdiam o nome (2026-12-06).
    val tight = maxHeight < TIGHT_HEIGHT
    Column(Modifier.fillMaxSize().padding(start = 64.dp, end = 64.dp, top = if (tight) 12.dp else 24.dp, bottom = if (tight) 12.dp else 22.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            p.Clock(timeSize = if (tight) 64 else 80)
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                p.StatusLine()
                p.TopButtons()
            }
        }
        // Barra (64dp): com o Cartão a Home não cabe nos ~534dp da central (a barra da Jancar ocupa o topo).
        p.Player(card = false, modifier = Modifier.padding(top = 10.dp).width(560.dp))
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(bottom = if (tight) 10.dp else 22.dp)) { p.Chips() }
        p.Tiles(compact = tight)
    }
}

/** Altura útil (dp, já na escala) abaixo da qual os arranjos A e F usam a versão compacta. */
private val TIGHT_HEIGHT = 450.dp

/** B · dock embaixo: os 4 apps e os atalhos numa barra só; o meio da tela fica livre para o carro. */
@Composable
private fun LayoutDock(p: HomeParts) = BoxWithConstraints(Modifier.fillMaxSize()) {
    // Extra (altura útil < 450 dp): relógio menor e margens curtas; sem isso o cartão do player encostava no dock (2026-12-06).
    val tight = maxHeight < TIGHT_HEIGHT
    Row(
        Modifier.fillMaxWidth().align(Alignment.TopStart).padding(start = 48.dp, end = 48.dp, top = if (tight) 12.dp else 30.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.weight(1f)) {
            p.Clock(timeSize = if (tight) 56 else 72)
            p.Player(card = true, modifier = Modifier.widthIn(max = 560.dp))
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            p.StatusLine(showLabel = false)
            p.TopButtons(size = 56.dp, iconSize = 22.dp)
        }
    }
    Bar(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = if (tight) 10.dp else 22.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            p.apps.forEach { DockButton(it, Modifier.weight(1f)) }
            Divider()
            p.shortcuts.forEach { RoundIcon(it) }
        }
    }
}

// ---------- Peças dos temas ----------

/** Bloco compacto (ícone + nome), altura escolhida pelo tema; [topLeft] = ícone em cima à esquerda, nome embaixo. */
@Composable
fun CompactTile(item: HomeItem, modifier: Modifier = Modifier, height: Dp = 110.dp, iconSize: Dp = 30.dp, topLeft: Boolean = false) {
    val c = JTheme.colors
    Pressable(onClick = item.onClick, shape = RoundedCornerShape(Dimens.RadiusTile), modifier = modifier.height(height), description = item.label) { pressed, focused ->
        val tint = if (pressed || focused) c.accent else c.icon
        if (topLeft) {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                JIcon(item.icon, tint, iconSize)
                BasicText(item.label, style = JancarType.tileLabel.copy(color = c.fg, fontSize = 18.sp), maxLines = 1, softWrap = false)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                JIcon(item.icon, tint, iconSize)
                BasicText(item.label, style = JancarType.tileLabel.copy(color = c.fg, fontSize = 18.sp))
            }
        }
    }
}

/** Botão redondo grande com o nome embaixo (tema E). */
@Composable
fun BigRound(item: HomeItem, size: Dp = 92.dp) {
    val c = JTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Pressable(onClick = item.onClick, shape = CircleShape, modifier = Modifier.size(size), description = item.label) { pressed, focused ->
            JIcon(item.icon, if (pressed || focused) c.accent else c.fg, 34.dp)
        }
        BasicText(item.label, style = JancarType.chip.copy(color = c.fg))
    }
}

/** Faixa escura lateral (temas com coluna/grade/pílulas): escurece só o lado onde ficam os botões. */
@Composable
private fun BoxScope.SideScrim(left: Boolean, from: Float, to: Float) {
    val c = JTheme.colors
    val stops = if (left) arrayOf(0f to c.bg.copy(alpha = .90f), from to c.bg.copy(alpha = .84f), to to c.bg.copy(alpha = 0f))
    else arrayOf((1f - to) to c.bg.copy(alpha = 0f), (1f - from) to c.bg.copy(alpha = .84f), 1f to c.bg.copy(alpha = .90f))
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(*stops)))
}

/**
 * Resumo do carro (tema F): combustível, temperatura externa, km, portas e média da viagem, dos mesmos dados do
 * Painel (CAN contado + OBD). Toque abre o Painel. Sem dado = "—".
 */
@Composable
private fun CarSummaryCard(onOpen: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val c = JTheme.colors
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp
    val can = app.canBus
    androidx.compose.runtime.DisposableEffect(can) {
        can.connect()
        onDispose { can.disconnect() }
    }
    val car by app.carService.state.collectAsStateValue()
    val dash by can.dashboard.collectAsStateValue()
    val cabin by can.cabin.collectAsStateValue()
    val lights by can.lights.collectAsStateValue()
    val obdLive by app.obd.live.collectAsStateValue()
    val trip by app.obd.trip.collectAsStateValue()
    val r = com.rocha.jancarlauncher.ui.dash.DashModel.reading(car, dash, cabin, lights, obdLive)
    val doors = when {
        r.doors.anyOpen -> "Aberto: ${com.rocha.jancarlauncher.ui.dash.DashModel.openDoorsText(r.doors)}"
        r.doors.known -> "Portas fechadas"
        else -> null
    }
    val avg = com.rocha.jancarlauncher.ui.dash.ConsumptionText.trip(trip)
    Pressable(onClick = onOpen, shape = RoundedCornerShape(20.dp), modifier = modifier, description = "Abrir o Painel") { _, _ ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText("PALIO", style = JancarType.caption.copy(color = c.faint), modifier = Modifier.weight(1f))
                BasicText("Painel ›", style = JancarType.appTag.copy(color = c.accent))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 28.dp), verticalAlignment = Alignment.Bottom) {
                Stat(com.rocha.jancarlauncher.ui.dash.DashModel.valueText(r.fuelLiters), "L")
                if (!compact) Stat(com.rocha.jancarlauncher.ui.dash.DashModel.valueText(r.outsideTempC), "°C")
                Stat(com.rocha.jancarlauncher.ui.dash.DashModel.odoText(r.odoKm), "km")
            }
            val line = listOfNotNull(doors, if (avg != com.rocha.jancarlauncher.ui.dash.DashModel.DASH) "viagem $avg km/L" else null).joinToString(" · ")
            if (line.isNotEmpty()) BasicText(line, style = JancarType.appTag.copy(color = c.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Stat(value: String, unit: String) {
    val c = JTheme.colors
    Row(verticalAlignment = Alignment.Bottom) {
        BasicText(value, style = JancarType.tileLabel.copy(color = if (value == com.rocha.jancarlauncher.ui.dash.DashModel.DASH) c.faint else c.fg, fontSize = 26.sp))
        Spacer(Modifier.width(4.dp))
        BasicText(unit, style = JancarType.appTag.copy(color = c.muted), modifier = Modifier.padding(bottom = 3.dp))
    }
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateValue() = collectAsState()

// ---------- Temas ----------

/** D · "Tocando agora" em destaque no meio, atalhos ao lado e os 4 apps mais baixos embaixo. */
@Composable
private fun LayoutTocando(p: HomeParts) = BoxWithConstraints(Modifier.fillMaxSize()) {
    // Extra (altura útil < 450 dp): relógio menor, margens curtas e blocos mais baixos; sem isso a data encostava no cartão do player (2026-12-06).
    val tight = maxHeight < TIGHT_HEIGHT
    Row(Modifier.fillMaxWidth().align(Alignment.TopStart).padding(start = 48.dp, end = 48.dp, top = if (tight) 12.dp else 30.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.weight(1f)) { p.Clock(timeSize = if (tight) 56 else 72) }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            p.StatusLine(showLabel = false)
            p.TopButtons(size = 56.dp, iconSize = 22.dp)
        }
    }
    Row(Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(horizontal = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        p.Player(card = true, modifier = Modifier.weight(1f))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            p.shortcuts.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { RoundIcon(it) } } }
        }
    }
    Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 48.dp, end = 48.dp, bottom = if (tight) 16.dp else 30.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        p.apps.forEach { CompactTile(it, Modifier.weight(1f), height = if (tight) 96.dp else 108.dp) }
    }
}

/** E · relógio grande no centro, botões pequenos nos cantos e os apps em botões redondos embaixo. */
@Composable
private fun BoxScope.LayoutCentral(p: HomeParts) {
    Box(Modifier.align(Alignment.TopCenter).padding(top = 26.dp)) {
        p.Clock(timeSize = 96, horizontal = Alignment.CenterHorizontally)
    }
    Column(Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        JIconButton(JIcons.Wrench, "OBD: conexão do adaptador", p.onOpenObd, size = 52.dp, iconSize = 20.dp, shape = CircleShape)
        JIconButton(JIcons.ThemeToggle, "Alternar tema claro/escuro (segure para escolher o tema da Home)", p.onToggleTheme, size = 52.dp, iconSize = 20.dp, onLongClick = p.onOpenThemes, shape = CircleShape)
        JIconButton(JIcons.Brightness, "Ajustar brilho", p.onToggleBrightness, size = 52.dp, iconSize = 20.dp, shape = CircleShape)
        Spacer(Modifier.height(14.dp))
        JIconButton(JIcons.Power, "Apagar tela", p.onScreenOff, size = 52.dp, iconSize = 20.dp, shape = CircleShape)
    }
    Column(Modifier.align(Alignment.TopEnd).padding(end = 24.dp, top = 24.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        JIconButton(JIcons.Grid, "Ver todos os apps", p.onOpenDrawer, size = 52.dp, iconSize = 20.dp, shape = CircleShape)
        JIconButton(JIcons.Gauge, "Painel de velocidade", p.onOpenDash, size = 52.dp, iconSize = 20.dp, shape = CircleShape)
        JIconButton(JIcons.Settings, "Ajustes", p.shortcuts[3].onClick, size = 52.dp, iconSize = 20.dp, shape = CircleShape)
    }
    // Player logo acima da fileira de botões redondos.
    p.Player(card = false, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 162.dp).width(480.dp))
    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        p.apps.forEach { BigRound(it) }
        BigRound(p.shortcuts[0].copy(label = "Wi-Fi"))
        BigRound(p.shortcuts[1].copy(label = "Bluetooth"))
    }
}

/** F · o arranjo de sempre com o resumo do carro no lugar do "Tocando agora". */
@Composable
private fun LayoutCarro(p: HomeParts) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val tight = maxHeight < TIGHT_HEIGHT // Extra: relógio e blocos menores, margens curtas (2026-12-06)
    Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = if (tight) 10.dp else 20.dp, bottom = if (tight) 10.dp else 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            // end = 14: sem folga o cartão do player encostava no cartão do carro no Extra (2026-12-06).
            Column(Modifier.weight(1f).padding(end = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                p.Clock(timeSize = if (tight) 56 else 72)
                // 500dp: o Cartão fica numa linha só (abaixo de 480 ele empilha e não cabe nos ~534dp da central).
                p.Player(card = true, modifier = Modifier.widthIn(max = 500.dp))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                p.StatusLine(showLabel = false)
                p.TopButtons(size = 56.dp, iconSize = 22.dp)
                CarSummaryCard(p.onOpenDash, Modifier.width(380.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(bottom = if (tight) 6.dp else 12.dp)) { p.Chips() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            p.apps.forEach { CompactTile(it, Modifier.weight(1f), height = if (tight) 84.dp else 104.dp, iconSize = 32.dp) }
        }
    }
}

/** G · os 4 apps em quadrado à direita, relógio grande embaixo à esquerda: o carro fica livre à esquerda. */
@Composable
private fun BoxScope.LayoutGrade(p: HomeParts) {
    SideScrim(left = false, from = .38f, to = .55f)
    Row(Modifier.align(Alignment.TopStart).padding(start = 32.dp, top = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        p.shortcuts.forEach { RoundIcon(it, size = 52.dp, iconSize = 20.dp) }
    }
    // Player no canto de cima à esquerda, embaixo dos atalhos (espaço livre sobre o para-brisa).
    // Largura = o que sobra ao lado da coluna de blocos (380 dp + 32 de margem + 16 de folga), no máximo 420: com largura fixa o
    // cartão encostava no bloco "Auto" no Grande e entrava nele no Extra (2026-12-06).
    p.Player(card = true, modifier = Modifier.align(Alignment.TopStart).padding(start = 32.dp, top = 96.dp, end = 32.dp + 380.dp + 16.dp).widthIn(max = 420.dp).fillMaxWidth())
    Box(Modifier.align(Alignment.BottomStart).padding(start = 40.dp, bottom = 34.dp)) {
        p.Clock(timeSize = 96, dateExtra = p.wifi.takeIf { it.connected }?.ssid)
    }
    Column(Modifier.align(Alignment.TopEnd).width(380.dp).padding(end = 32.dp, top = 28.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        p.TopButtons(size = 52.dp, iconSize = 20.dp)
        p.apps.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { row.forEach { CompactTile(it, Modifier.weight(1f), height = 150.dp, iconSize = 34.dp, topLeft = true) } }
        }
    }
}
