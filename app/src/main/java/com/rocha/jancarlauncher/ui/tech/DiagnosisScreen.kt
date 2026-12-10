package com.rocha.jancarlauncher.ui.tech

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.obd.DtcCatalog
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.PidCatalog
import com.rocha.jancarlauncher.obd.ScanResult
import com.rocha.jancarlauncher.obd.TechnicalScan
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Diagnóstico OBD do Modo Técnico: lê tudo do carro de uma vez ([ObdClient.technicalScan]) e mostra só o que a ECU
 * respondeu — sem conexão, mensagem clara e nenhum dado inventado. Os campos de sintomas e reparos vão junto no
 * [onSave], para o histórico (a persistência é do coordenador).
 *
 * Sem [onOpenClear], o botão de apagar não aparece: a limpeza vive na [ClearCodesRoute], que precisa da leitura
 * atual ([ScanResult]) — o coordenador liga as duas rotas.
 */
@Composable
fun DiagnosisRoute(
    obd: ObdClient,
    vehicleLabel: String,
    onSave: (TechnicalScan, String, String) -> Unit,
    onBack: () -> Unit,
    onOpenClear: ((ScanResult) -> Unit)? = null,
) {
    val c = JTheme.colors
    val live by obd.live.collectAsState()
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var scan by remember { mutableStateOf<TechnicalScan?>(null) }
    var noConnection by remember { mutableStateOf(false) }
    var sintomas by remember { mutableStateOf("") }
    var reparos by remember { mutableStateOf("") }
    var openCode by remember { mutableStateOf<String?>(null) }
    // Tabela de códigos do app (a mesma da aba Falhas); fora do app, descrições genéricas.
    val app = LocalContext.current.applicationContext as? JancarApp
    val catalog = remember(app) { app?.dtcCatalog ?: DtcCatalog("{}") }

    TechScreen(title = "DIAGNÓSTICO OBD", onBack = onBack) {
        TechCard {
            TechCaption("VEÍCULO")
            TechBody(vehicleLabel, strong = true)
            TechBody(
                when (live.status) {
                    ObdClient.Status.Connected -> "Conectado — ${live.adapter ?: "adaptador"}"
                    ObdClient.Status.NoFuelData -> "Conectado — ${live.adapter ?: "adaptador"} (sem dados de consumo)"
                    ObdClient.Status.Connecting -> "Conectando ao adaptador…"
                    ObdClient.Status.NoAdapter -> "Adaptador OBD não encontrado"
                    ObdClient.Status.Off -> "OBD desligado"
                },
            )
            scan?.protocol?.let { TechBody("Protocolo: $it") }
                ?: TechBody("Protocolo: ainda não identificado")
            TechButton(
                "LER DIAGNÓSTICO",
                onClick = {
                    scope.launch {
                        scanning = true
                        noConnection = false
                        val r = obd.technicalScan()
                        scan = r
                        noConnection = r == null
                        scanning = false
                    }
                },
                accent = true,
                enabled = !scanning,
            )
            if (scanning) TechBody("Lendo a central do motor…")
            if (noConnection) {
                TechBody(
                    "OBD não conectado. Confira o adaptador ELM327 e a ignição do carro — nenhum dado foi lido.",
                    strong = true,
                )
            }
        }

        val s = scan
        if (s != null) {
            if (s.error != null) {
                TechCard { TechBody("A leitura parou no meio: ${s.error}", strong = true) }
            }
            TechCard {
                TechCaption("LUZ DE INJEÇÃO")
                val mil = s.mil
                TechBody(
                    when {
                        mil == null -> "Não lida — a central não respondeu ao 0101"
                        mil.milOn -> "ACESA (${mil.count} código(s) confirmado(s))"
                        else -> "Apagada"
                    },
                    strong = true,
                )
                val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
                TechBody("Leitura de ${fmt.format(Date(s.wallMs))}")
            }
            TechCard {
                TechCaption("CÓDIGOS DE FALHA")
                val all = s.confirmed.map { it to "CONFIRMADO" } + s.pending.map { it to "PENDENTE" } +
                    s.permanent.orEmpty().map { it to "PERMANENTE" }
                if (all.isEmpty()) {
                    TechBody("Nenhum código de falha.", strong = true)
                }
                all.forEach { (code, kind) ->
                    val info = catalog.describe(code)
                    TechMenuRow("$code · $kind", info.title) { openCode = if (openCode == code) null else code }
                    if (openCode == code) {
                        Column(Modifier.padding(start = 16.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (kind == "PENDENTE") {
                                TechBody("Pendente: a central notou a condição, mas ainda não confirmou. Pode sumir sozinho se não se repetir.")
                            }
                            TechBody("Possíveis causas", strong = true)
                            info.causes.forEach { TechBody("• $it") }
                            TechBody("O que conferir", strong = true)
                            info.checks.forEach { TechBody("• $it") }
                        }
                    }
                }
                TechBody("Um código indica a condição que a central detectou; não confirma que uma peça está com defeito.")
            }
            s.freezeFrame?.let { ff ->
                TechCard {
                    TechCaption("FREEZE FRAME (MOMENTO DA FALHA)")
                    TechBody(ff)
                }
            }
            s.readiness?.let { r ->
                TechCard {
                    TechCaption("PRONTIDÃO DOS MONITORES")
                    TechBody("Luz de injeção: ${if (r.milOn) "acesa" else "apagada"} · ${r.dtcCount} código(s)")
                    r.monitors.forEach { m ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            BasicText(m.name, style = JancarType.body.copy(color = c.fg), modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            BasicText(
                                when {
                                    !m.supported -> "não suportado"
                                    m.complete -> "pronto"
                                    else -> "incompleto"
                                },
                                style = JancarType.body.copy(color = c.muted),
                            )
                        }
                    }
                    TechBody("Monitores incompletos ainda não terminaram o teste desde a última limpeza de códigos.")
                }
            }
            if (s.sensors.isNotEmpty()) {
                TechCard {
                    TechCaption("SENSORES (SÓ OS QUE A ECU RESPONDEU)")
                    s.sensors.entries.sortedBy { it.key }.forEach { (pid, value) ->
                        val info = PidCatalog.find(pid)
                        TechBody("${info?.name ?: "PID 0x${pid.toString(16).uppercase()}"}: ${info?.format(value) ?: value.toString()} ${info?.unit ?: ""}")
                    }
                }
            }
            TechCard {
                TechCaption("SINTOMAS (O QUE O DONO RELATOU)")
                TechTextField(sintomas, { sintomas = it }, "Ex.: falha em marcha lenta com o motor frio", minLines = 3)
                TechCaption("REPAROS REALIZADOS")
                TechTextField(reparos, { reparos = it }, "Ex.: vela do cilindro 1 trocada", minLines = 3)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TechButton(
                        "SALVAR DIAGNÓSTICO",
                        { onSave(s, sintomas, reparos) },
                        Modifier.weight(1f),
                        accent = true,
                    )
                    if (onOpenClear != null) {
                        TechButton(
                            "APAGAR ERROS",
                            {
                                onOpenClear(
                                    ScanResult(s.wallMs, s.mil, s.confirmed, s.pending, s.permanent, s.error),
                                )
                            },
                            Modifier.weight(1f),
                            danger = true,
                        )
                    }
                }
            }
        }
    }
}
