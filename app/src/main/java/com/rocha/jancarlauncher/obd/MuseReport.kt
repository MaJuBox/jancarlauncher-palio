package com.rocha.jancarlauncher.obd

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Relatório para a Muse" (pedido da Mayra, 2026-12-09): um texto com tudo do app — dados do OBD ao vivo, viagens,
 * consumo, custo e falhas com explicação — para ela enviar para a Muse (o app não tem conexão ao vivo com a nuvem da
 * Muse; a Muse lê este arquivo quando a Mayra manda, ver README). Puro, testável: [MuseReport.build] não toca em
 * arquivo nem em rede; [MuseShare] grava e abre o compartilhamento do Android.
 */
data class MuseReportInput(
    val live: ObdClient.Live,
    val trip: Trip,
    val currentTrip: TripRecord?,
    val trips: List<TripRecord>,
    val lastScan: ScanResult?,
    val gasCents: Int?,
    val ethCents: Int?,
    /** Sensores extras da leitura expandida (PID → valor); vazio = ainda não lidos. */
    val extra: Map<Int, Float> = emptyMap(),
    val vin: String? = null,
    val freezeFrame: String? = null,
    val carName: String = "Fiat Palio Fire 1.0 16V 2001",
    /** Veículo do Modo Técnico (pode diferir do [carName] quando há vários veículos salvos). */
    val vehicleLabel: String = "Fiat Palio Fire 1.0 16V 2001",
    /** Leitura técnica completa do Modo Técnico; `null` = relatório comum, sem diagnóstico. */
    val technicalScan: TechnicalScan? = null,
    /** Diagnósticos anteriores salvos, para a Muse comparar com o atual. */
    val previousDiagnoses: List<DiagnosisRecord> = emptyList(),
    /** Leitura antes e depois do reparo; `null` = sem comparação. */
    val beforeAfter: Pair<TechnicalScan, TechnicalScan>? = null,
    /**
     * Descrições prontas dos códigos (código → título em português). O relatório é puro e não carrega o
     * [DtcCatalog] (que lê `assets/obd/dtc_pt.json`); quem monta o relatório passa as descrições aqui.
     */
    val codeDescriptions: Map<String, String> = emptyMap(),
    /** Sintomas relatados (mecânico/motorista), para a análise da Muse. */
    val symptoms: String = "",
    /** Testes já feitos no carro, para a Muse não sugerir o que já foi conferido. */
    val tests: String = "",
)

object MuseReport {
    private val br = Locale("pt", "BR")
    private fun String.fmt(vararg args: Any?): String = String.format(br, this, *args)
    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))
    private val shortFmt = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))

    fun build(input: MuseReportInput, nowMs: Long = System.currentTimeMillis()): String = buildString {
        val live = input.live
        appendLine("RELATÓRIO PARA A MUSE — ${input.carName}")
        appendLine("Gerado em ${dateFmt.format(Date(nowMs))} pelo JancarLauncher (variante Palio)")
        appendLine()
        appendLine("ADAPTADOR OBD")
        appendLine("Status: ${live.status}")
        appendLine("Adaptador: ${live.adapter ?: "não conectado"}")
        live.problem?.let { appendLine("Problema: ${it}") }
        appendLine("PIDs suportados pela ECU: ${if (live.supported.isEmpty()) "ainda não lidos" else live.supported.size.toString()}")
        input.vin?.let { appendLine("VIN: $it") } ?: appendLine("VIN: não lido (a ECU pode não informar)")
        appendLine()
        appendLine("AGORA (leitura ao vivo)")
        appendLine("Giro: ${live.rpm?.let { "%.0f rpm".fmt(it) } ?: "—"}")
        appendLine("Velocidade: ${live.speedKmh?.let { "%.0f km/h".fmt(it) } ?: "—"}")
        appendLine("Temperatura da água: ${live.coolantC?.let { "%.0f °C".fmt(it) } ?: "—"}")
        appendLine("Acelerador: ${live.throttlePct?.let { "%.0f%%".fmt(it) } ?: "—"}")
        appendLine("Bateria: ${live.batteryV?.let { "%.1f V".fmt(it) } ?: "—"}")
        appendLine("Consumo instantâneo: ${live.litersPerHour?.let { "%.1f L/h".fmt(it) } ?: "—"}")
        appendLine("Média instantânea: ${live.kmPerLiter?.let { "%.1f km/L".fmt(it) } ?: "—"}")
        appendLine("Etanol no combustível: ${live.ethanolPercent?.let { "%.0f%%".fmt(it) } ?: "não informado pela ECU"}")
        if (input.extra.isNotEmpty()) {
            appendLine()
            appendLine("SENSORES EXTRAS")
            input.extra.entries.sortedBy { it.key }.forEach { (pid, value) ->
                val info = PidCatalog.find(pid)
                appendLine("${info?.name ?: "PID 0x${pid.toString(16).uppercase()}"}: ${info?.format(value) ?: value.toString()} ${info?.unit ?: ""}")
            }
        }
        appendLine()
        appendLine("VIAGEM ATUAL (desde o último zerar)")
        val t = input.trip
        appendLine("Distância: ${"%.1f km".fmt(t.km)}")
        appendLine("Combustível: ${"%.2f L".fmt(t.liters)}")
        appendLine("Média: ${t.kmPerLiter?.let { "%.1f km/L".fmt(it) } ?: "—"}")
        appendLine("Custo: ${TripCost.text(TripCost.reais(t.liters, t.ethanolLiters, input.gasCents, input.ethCents))}")
        input.currentTrip?.let { ct ->
            appendLine("Viagem em andamento: ${"%.1f km".fmt(ct.km)}, máx. ${"%.0f km/h".fmt(ct.maxKmh)}, giro médio ${ct.avgRpm?.let { "%.0f rpm".fmt(it) } ?: "—"}")
        }
        appendLine()
        appendLine("ÚLTIMAS VIAGENS")
        if (input.trips.isEmpty()) {
            appendLine("Nenhuma viagem registrada ainda.")
        } else {
            input.trips.take(5).forEach { r ->
                appendLine(
                    "${shortFmt.format(Date(r.startWallMs))}: ${"%.1f km".fmt(r.km)}, ${"%.2f L".fmt(r.liters)}, " +
                        "${r.kmPerLiter?.let { "%.1f km/L".fmt(it) } ?: "—"}, máx. ${"%.0f km/h".fmt(r.maxKmh)}, " +
                        "temp. máx. ${r.maxCoolantC?.let { "%.0f °C".fmt(it) } ?: "—"}",
                )
            }
        }
        appendLine()
        appendLine("FALHAS (última leitura)")
        val scan = input.lastScan
        if (scan == null) {
            appendLine("Nenhuma leitura de falhas ainda.")
        } else {
            appendLine("Leitura de ${shortFmt.format(Date(scan.wallMs))}")
            scan.mil?.let { appendLine("Luz de injeção: ${if (it.milOn) "ACESA (${it.count} código(s))" else "apagada"}") }
            scan.error?.let { appendLine("A leitura parou no meio: $it") }
            val all = scan.confirmed.map { it to "confirmado" } + scan.pending.map { it to "pendente" } +
                scan.permanent.orEmpty().map { it to "permanente" }
            if (all.isEmpty()) {
                appendLine("Nenhum código de falha.")
            } else {
                appendLine("Códigos (a limpeza só acontece no Modo Técnico, com confirmação do mecânico, depois do reparo e com o diagnóstico anterior salvo):")
                all.forEach { (code, kind) ->
                    appendLine("- $code ($kind)")
                }
            }
        }
        input.freezeFrame?.let {
            appendLine()
            appendLine("FREEZE FRAME (momento da falha)")
            appendLine(it)
        }
        input.technicalScan?.let { scan -> technicalSection(input, scan) }
        input.beforeAfter?.let { (before, after) -> beforeAfterSection(before, after) }
        appendLine()
        appendLine("— Fim do relatório. Este arquivo foi gerado no tablet e enviado pela Mayra; o app não envia nada sozinho.")
    }

    /** Seção do Modo Técnico: só dados recebidos do veículo, com o histórico separado para a Muse comparar. */
    private fun StringBuilder.technicalSection(input: MuseReportInput, scan: TechnicalScan) {
        appendLine()
        appendLine("MODO TÉCNICO (DIAGNÓSTICO)")
        appendLine("Veículo: ${input.vehicleLabel}")
        appendLine("Leitura de ${shortFmt.format(Date(scan.wallMs))}")
        appendLine("Protocolo: ${scan.protocol ?: "não identificado"}")
        appendLine()
        appendLine("DADOS CONFIRMADOS (recebidos do veículo)")
        scan.mil?.let { appendLine("Luz de injeção: ${if (it.milOn) "ACESA (${it.count} código(s))" else "apagada"}") }
        scan.error?.let { appendLine("A leitura parou no meio: $it") }
        val all = scan.confirmed.map { it to "confirmado" } + scan.pending.map { it to "pendente" } +
            scan.permanent.orEmpty().map { it to "permanente" }
        if (all.isEmpty()) {
            appendLine("Nenhum código de falha.")
        } else {
            all.forEach { (code, kind) ->
                val desc = input.codeDescriptions[code]
                appendLine("- $code ($kind)${if (desc.isNullOrBlank()) "" else ": $desc"}")
            }
            appendLine("Um código indica a condição que a central detectou; não confirma, sozinho, que uma peça está com defeito.")
        }
        scan.freezeFrame?.let {
            appendLine()
            appendLine("FREEZE FRAME (momento da falha)")
            appendLine(it)
        }
        readinessSummary(scan.readiness)?.let {
            appendLine()
            appendLine("PRONTIDÃO")
            appendLine(it)
        }
        if (scan.sensors.isNotEmpty()) {
            appendLine()
            appendLine("SENSORES (leitura técnica)")
            scan.sensors.entries.sortedBy { it.key }.forEach { (pid, value) ->
                val info = PidCatalog.find(pid)
                appendLine("${info?.name ?: "PID 0x${pid.toString(16).uppercase()}"}: ${info?.format(value) ?: value.toString()} ${info?.unit ?: ""}")
            }
        }
        if (input.symptoms.isNotBlank()) {
            appendLine()
            appendLine("SINTOMAS RELATADOS")
            appendLine(input.symptoms)
        }
        if (input.tests.isNotBlank()) {
            appendLine()
            appendLine("TESTES JÁ FEITOS")
            appendLine(input.tests)
        }
        appendLine()
        appendLine("PARA A ANÁLISE DA MUSE: distinga dados confirmados (acima, recebidos do veículo), hipóteses (possíveis causas, cada uma com o teste que confirma ou descarta) e testes recomendados. Nunca afirme que uma peça está defeituosa só porque apareceu um código. A Muse não tem acesso ao vivo ao app e não executa comandos no veículo; a decisão final é sempre do mecânico.")
        if (input.previousDiagnoses.isNotEmpty()) {
            appendLine()
            appendLine("HISTÓRICO (diagnósticos anteriores)")
            input.previousDiagnoses.forEach { d ->
                appendLine(
                    "${shortFmt.format(Date(d.wallMs))} · ${d.vehicleLabel} · antes: " +
                        (if (d.codesBefore.isEmpty()) "nenhum código" else d.codesBefore.joinToString(", ")) +
                        (d.codesAfter?.let { " · depois: " + (if (it.isEmpty()) "nenhum código" else it.joinToString(", ")) } ?: "") +
                        (d.clearOutcome?.let { " · limpeza: $it" } ?: "") +
                        (if (d.repairs.isNotBlank()) " · reparos: ${d.repairs}" else ""),
                )
            }
        }
    }

    /** Comparação antes/depois do reparo: o que sumiu, o que continuou — sem afirmar que o defeito sumiu. */
    private fun StringBuilder.beforeAfterSection(before: TechnicalScan, after: TechnicalScan) {
        val beforeCodes = before.allCodes().toSet()
        val afterCodes = after.allCodes().toSet()
        val gone = (beforeCodes - afterCodes).sorted()
        val stayed = (beforeCodes intersect afterCodes).sorted()
        val fresh = (afterCodes - beforeCodes).sorted()
        appendLine()
        appendLine("ANTES / DEPOIS DO REPARO")
        appendLine("Antes (${shortFmt.format(Date(before.wallMs))}): ${if (beforeCodes.isEmpty()) "nenhum código" else beforeCodes.sorted().joinToString(", ")}")
        appendLine("Depois (${shortFmt.format(Date(after.wallMs))}): ${if (afterCodes.isEmpty()) "nenhum código" else afterCodes.sorted().joinToString(", ")}")
        if (gone.isNotEmpty()) appendLine("Sumiram na nova leitura: ${gone.joinToString(", ")}")
        if (stayed.isNotEmpty()) appendLine("Continuam: ${stayed.joinToString(", ")}")
        if (fresh.isNotEmpty()) appendLine("Apareceram só depois: ${fresh.joinToString(", ")}")
        appendLine("Código não detectado na nova leitura é um resultado positivo, mas é preciso verificar o funcionamento do motor e acompanhar se a falha retorna.")
    }
}
