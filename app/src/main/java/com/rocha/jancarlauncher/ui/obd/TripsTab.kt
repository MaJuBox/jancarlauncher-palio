package com.rocha.jancarlauncher.ui.obd

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.obd.TripPeriod
import com.rocha.jancarlauncher.obd.TripRecord
import com.rocha.jancarlauncher.obd.TripSummary
import com.rocha.jancarlauncher.obd.TripText
import com.rocha.jancarlauncher.ui.components.focusRing
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.delay

/**
 * Aba Viagens: resumo do período (Hoje/Semana/Tudo), a viagem de agora (ao vivo, com o relógio andando) e as
 * anteriores, uma por ligada do carro; toque num cartão antigo abre os detalhes. Sem gráfico.
 */
@Composable
fun TripsTab(current: TripRecord?, trips: List<TripRecord>, gasCents: Int?, ethCents: Int?, onShareReport: () -> Unit = {}) {
    val c = JTheme.colors
    // O "há N min" da viagem atual anda sozinho, mesmo sem dado novo do OBD.
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(30_000); value = System.currentTimeMillis() }
    }
    ReportButtonRow(onShareReport)
    val all = listOfNotNull(current) + trips
    if (all.isEmpty()) {
        BasicText(
            "Nenhuma viagem ainda. Cada vez que o carro liga e anda com o OBD conectado, começa uma viagem nova.",
            style = JancarType.body.copy(color = c.muted),
        )
        return
    }
    SummaryCard(all, gasCents, ethCents, now)
    current?.let {
        TripCard("VIAGEM ATUAL", it, trips, gasCents, ethCents, now, live = true)
    }
    if (trips.isNotEmpty()) {
        BasicText("ANTERIORES", style = JancarType.caption.copy(color = c.muted), modifier = Modifier.padding(top = 4.dp))
        trips.forEach { TripCard(null, it, all.filter { o -> o !== it }, gasCents, ethCents, now) }
    }
}

@Composable
private fun ReportButtonRow(onShareReport: () -> Unit) {
    val c = JTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BasicText("RELATÓRIO PARA A MUSE", style = JancarType.caption.copy(color = c.muted))
            BasicText(
                "Gera um texto com os dados do carro e abre o compartilhamento: mande para a Muse e ela explica tudo.",
                style = JancarType.body.copy(color = c.fg),
            )
        }
        Box(
            Modifier
                .heightIn(min = 60.dp)
                .clip(RoundedCornerShape(Dimens.RadiusButton))
                .background(c.accent.copy(alpha = 0.28f))
                .focusRing().clickable(role = Role.Button, onClickLabel = "Relatório para a Muse", onClick = onShareReport)
                .padding(horizontal = 26.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText("RELATÓRIO PARA A MUSE", style = JancarType.chip.copy(color = c.fg, letterSpacing = 1.sp))
        }
    }
}

@Composable
private fun SummaryCard(all: List<TripRecord>, gasCents: Int?, ethCents: Int?, now: Long) {
    val c = JTheme.colors
    var period by rememberSaveable { mutableStateOf(TripPeriod.Hoje) }
    val summary = TripSummary.of(all, period, now)
    val baseline = TripSummary.of(all, TripPeriod.Tudo, now)
    CardBox(highlight = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TripPeriod.entries.forEach { p -> PeriodChip(p.label, p == period) { period = p } }
        }
        BasicText(TripText.summaryTitle(period, summary), style = JancarType.appTag.copy(color = c.muted), modifier = Modifier.padding(top = 4.dp))
        if (summary.count > 0) {
            BasicText(
                TripText.summaryMain(summary, gasCents, ethCents),
                style = JancarType.panelTitle.copy(color = c.fg, fontWeight = FontWeight.W500, fontSize = 20.sp),
            )
            BasicText(TripText.summaryEfficiency(summary, baseline, period), style = JancarType.body.copy(color = c.muted, fontSize = 15.sp))
        }
    }
}

@Composable
private fun PeriodChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = JTheme.colors
    Box(
        Modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(if (selected) c.accent.copy(alpha = 0.25f) else c.surfaceHover)
            .focusRing().clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = if (selected) c.fg else c.muted, letterSpacing = 1.sp))
    }
}

@Composable
private fun CardBox(highlight: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(Dimens.RadiusCard)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, if (highlight) c.accent.copy(alpha = 0.6f) else c.surfaceBorder, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

/** A atual ([live]) mostra tudo e fica aberta; as anteriores abrem os detalhes ao toque. */
@Composable
private fun TripCard(
    label: String?, r: TripRecord, others: List<TripRecord>, gasCents: Int?, ethCents: Int?, now: Long, live: Boolean = false,
) {
    val c = JTheme.colors
    var open by rememberSaveable(r.startWallMs) { mutableStateOf(false) }
    val details = live || open
    val extra = listOfNotNull(
        if (live) TripText.recent(r) else null,
        TripText.stopsAndEngine(r),
        TripText.segments(r),
    )
    val hints = TripText.hints(r, others)
    val canOpen = !live && (extra.isNotEmpty() || hints.isNotEmpty())
    val modifier = if (canOpen) Modifier.focusRing().clickable(role = Role.Button) { open = !open } else Modifier
    CardBox(highlight = live, modifier = modifier) {
        BasicText(
            listOfNotNull(label, TripText.whenText(r, now), if (live) TripText.elapsed(r, now) else null).joinToString(" · "),
            style = JancarType.appTag.copy(color = if (live) c.accent else c.muted),
        )
        BasicText(TripText.main(r, gasCents, ethCents), style = JancarType.panelTitle.copy(color = c.fg, fontWeight = FontWeight.W500, fontSize = 20.sp))
        BasicText(TripText.speeds(r), style = JancarType.body.copy(color = c.muted, fontSize = 15.sp))
        if (details) {
            extra.forEach { BasicText(it, style = JancarType.body.copy(color = c.muted, fontSize = 15.sp)) }
            if (hints.isNotEmpty()) BasicText(hints.joinToString(" · "), style = JancarType.body.copy(color = c.accent, fontSize = 15.sp))
        } else if (canOpen) {
            BasicText("toque para ver detalhes", style = JancarType.appTag.copy(color = c.faint))
        }
    }
}
