package com.rocha.jancarlauncher.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.obd.ClearOutcome
import com.rocha.jancarlauncher.obd.DiagnosisHistory
import com.rocha.jancarlauncher.obd.DiagnosisRecord
import com.rocha.jancarlauncher.obd.PidCatalog
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.focusRing
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Resultado da limpeza em linguagem do mecânico; `null` = não houve limpeza neste diagnóstico. */
fun clearOutcomeLabel(outcome: String?): String? = when (runCatching { ClearOutcome.valueOf(outcome ?: "") }.getOrNull()) {
    ClearOutcome.CLEARED -> "Códigos apagados — nenhum voltou na nova leitura"
    ClearOutcome.STILL_PRESENT -> "Pelo menos um código continuou depois da limpeza"
    ClearOutcome.RETURNED -> "O código sumiu e voltou depois da limpeza"
    ClearOutcome.ECU_REFUSED -> "A ECU não aceitou a limpeza"
    ClearOutcome.ADAPTER_FAILED -> "O adaptador não conseguiu executar a limpeza"
    ClearOutcome.PERMANENT -> "Código permanente — não sai pela limpeza comum"
    null -> null
}

/**
 * Histórico de diagnósticos do Modo Técnico (etapas 7–8 do PROJETO-MYA-CAR.md): lista dos diagnósticos salvos
 * (data, veículo, nº de códigos, resultado da limpeza); o toque abre o detalhe, de onde o mecânico envia o
 * relatório para a Muse ou exclui o registro (com confirmação). O [history] vem de fora — a tela só lê e apaga.
 */
@Composable
fun DiagnosisHistoryRoute(
    history: DiagnosisHistory,
    onOpenReport: (DiagnosisRecord) -> Unit,
    onBack: () -> Unit,
) {
    val c = JTheme.colors
    var records by remember { mutableStateOf(history.list()) }
    var selected by remember { mutableStateOf<DiagnosisRecord?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().background(c.bg).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
            Spacer(Modifier.width(12.dp))
            BasicText(
                if (selected == null) "HISTÓRICO DE DIAGNÓSTICOS" else "DIAGNÓSTICO",
                style = JancarType.h1.copy(color = c.fg),
            )
        }

        val record = selected
        if (record == null) {
            if (records.isEmpty()) {
                Card {
                    BasicText("Nenhum diagnóstico salvo ainda.", style = JancarType.body.copy(color = c.fg))
                    Small("O diagnóstico é salvo no Modo Técnico, depois da leitura completa — antes de qualquer limpeza.")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(records, key = { it.id }) { r ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clip(RoundedCornerShape(Dimens.RadiusCard))
                                .background(c.surface)
                                .border(1.dp, c.surfaceBorder, RoundedCornerShape(Dimens.RadiusCard))
                                .focusRing().clickable(role = Role.Button, onClickLabel = "Ver diagnóstico") { selected = r; confirmDelete = false }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BasicText(fmt.format(Date(r.wallMs)), style = JancarType.panelTitle.copy(color = c.fg))
                                BasicText(
                                    r.vehicleLabel + " · " + when {
                                        r.codesBefore.isEmpty() -> "nenhum código"
                                        r.codesBefore.size == 1 -> "1 código"
                                        else -> "${r.codesBefore.size} códigos"
                                    },
                                    style = JancarType.body.copy(color = c.muted, fontSize = 16.sp),
                                )
                                clearOutcomeLabel(r.clearOutcome)?.let {
                                    BasicText(it, style = JancarType.body.copy(color = c.muted, fontSize = 15.sp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card {
                        BasicText(fmt.format(Date(record.wallMs)), style = JancarType.caption.copy(color = c.muted))
                        BasicText(record.vehicleLabel, style = JancarType.panelTitle.copy(color = c.fg))
                        clearOutcomeLabel(record.clearOutcome)?.let {
                            BasicText("Limpeza: $it", style = JancarType.body.copy(color = c.fg))
                        }
                    }
                }
                item {
                    Card {
                        BasicText("CÓDIGOS ANTES DO REPARO", style = JancarType.caption.copy(color = c.muted))
                        if (record.codesBefore.isEmpty()) {
                            BasicText("Nenhum código.", style = JancarType.body.copy(color = c.fg))
                        } else {
                            record.codesBefore.forEach { BasicText("• $it", style = JancarType.body.copy(color = c.fg)) }
                        }
                        record.codesAfter?.let { after ->
                            BasicText("CÓDIGOS DEPOIS DO REPARO", style = JancarType.caption.copy(color = c.muted))
                            if (after.isEmpty()) {
                                BasicText("Nenhum código.", style = JancarType.body.copy(color = c.fg))
                            } else {
                                after.forEach { BasicText("• $it", style = JancarType.body.copy(color = c.fg)) }
                            }
                        }
                    }
                }
                if (record.sensors.isNotEmpty()) {
                    item {
                        Card {
                            BasicText("SENSORES", style = JancarType.caption.copy(color = c.muted))
                            record.sensors.entries.sortedBy { it.key }.forEach { (pid, value) ->
                                val info = PidCatalog.find(pid)
                                Small("${info?.name ?: "PID 0x${pid.toString(16).uppercase()}"}: ${info?.format(value) ?: value.toString()} ${info?.unit ?: ""}")
                            }
                        }
                    }
                }
                record.freezeFrame?.let {
                    item {
                        Card {
                            BasicText("FREEZE FRAME", style = JancarType.caption.copy(color = c.muted))
                            BasicText(it, style = JancarType.body.copy(color = c.fg))
                        }
                    }
                }
                record.readinessText?.let {
                    item {
                        Card {
                            BasicText("PRONTIDÃO", style = JancarType.caption.copy(color = c.muted))
                            BasicText(it, style = JancarType.body.copy(color = c.fg))
                        }
                    }
                }
                if (record.symptoms.isNotBlank() || record.repairs.isNotBlank() || record.notes.isNotBlank()) {
                    item {
                        Card {
                            if (record.symptoms.isNotBlank()) {
                                BasicText("SINTOMAS", style = JancarType.caption.copy(color = c.muted))
                                BasicText(record.symptoms, style = JancarType.body.copy(color = c.fg))
                            }
                            if (record.repairs.isNotBlank()) {
                                BasicText("REPAROS", style = JancarType.caption.copy(color = c.muted))
                                BasicText(record.repairs, style = JancarType.body.copy(color = c.fg))
                            }
                            if (record.notes.isNotBlank()) {
                                BasicText("NOTAS", style = JancarType.caption.copy(color = c.muted))
                                BasicText(record.notes, style = JancarType.body.copy(color = c.fg))
                            }
                        }
                    }
                }
                item {
                    if (confirmDelete) {
                        Card {
                            BasicText("Excluir este diagnóstico?", style = JancarType.panelTitle.copy(color = c.fg))
                            BasicText(
                                "O registro some do histórico. O relatório que já foi enviado para a Muse não muda.",
                                style = JancarType.body.copy(color = c.muted),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ActionButton("EXCLUIR", danger = true) {
                                    history.delete(record.id)
                                    records = history.list()
                                    selected = null
                                    confirmDelete = false
                                }
                                ActionButton("CANCELAR") { confirmDelete = false }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ActionButton("ENVIAR PARA A MUSE", accent = true) { onOpenReport(record) }
                            ActionButton("EXCLUIR") { confirmDelete = true }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(Dimens.RadiusCard)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.surfaceBorder, shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun Small(text: String) {
    val c = JTheme.colors
    BasicText(text, style = JancarType.body.copy(color = c.muted, fontSize = 15.sp))
}

@Composable
private fun ActionButton(label: String, accent: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    val c = JTheme.colors
    val dangerColor = Color(0xFFEF4444)
    Box(
        Modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(
                when {
                    danger -> dangerColor.copy(alpha = 0.28f)
                    accent -> c.accent.copy(alpha = 0.28f)
                    else -> c.surfaceHover
                },
            )
            .focusRing().clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 26.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = JancarType.chip.copy(color = if (danger) dangerColor else c.fg, letterSpacing = 1.sp),
        )
    }
}
