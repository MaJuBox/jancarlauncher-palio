package com.rocha.jancarlauncher.obd

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Um diagnóstico salvo do Modo Técnico (etapas 7–8 do PROJETO-MYA-CAR.md): veículo, data, códigos antes e depois do
 * reparo, sensores, freeze frame, prontidão, sintomas e reparos informados pelo mecânico e o resultado da limpeza.
 * O PIN nunca entra aqui — nem em relatório, nem em registro.
 */
data class DiagnosisRecord(
    val id: String,
    val wallMs: Long,
    val vehicleLabel: String,
    val codesBefore: List<String>,
    val codesAfter: List<String>?,
    val sensors: Map<Int, Float>,
    val freezeFrame: String?,
    val readinessText: String?,
    val symptoms: String,
    val repairs: String,
    /** Nome de [ClearOutcome]; `null` = não houve limpeza neste diagnóstico. */
    val clearOutcome: String?,
    val notes: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("t", wallMs)
        put("v", vehicleLabel)
        put("cb", JSONArray(codesBefore))
        codesAfter?.let { put("ca", JSONArray(it)) }
        put("s", JSONObject().apply { sensors.forEach { (pid, value) -> put(pid.toString(), value.toDouble()) } })
        freezeFrame?.let { put("ff", it) }
        readinessText?.let { put("r", it) }
        put("sy", symptoms)
        put("rp", repairs)
        clearOutcome?.let { put("co", it) }
        put("n", notes)
    }

    companion object {
        fun fromJson(o: JSONObject): DiagnosisRecord {
            val sensors = o.optJSONObject("s")?.let { s ->
                s.keys().asSequence().mapNotNull { key ->
                    key.toIntOrNull()?.let { it to s.getDouble(key).toFloat() }
                }.toMap()
            } ?: emptyMap()
            return DiagnosisRecord(
                id = o.getString("id"),
                wallMs = o.getLong("t"),
                vehicleLabel = o.getString("v"),
                codesBefore = strings(o.getJSONArray("cb")),
                codesAfter = o.optJSONArray("ca")?.let(::strings),
                sensors = sensors,
                freezeFrame = if (o.has("ff")) o.getString("ff") else null,
                readinessText = if (o.has("r")) o.getString("r") else null,
                symptoms = o.optString("sy", ""),
                repairs = o.optString("rp", ""),
                clearOutcome = if (o.has("co")) o.getString("co") else null,
                notes = o.optString("n", ""),
            )
        }

        private fun strings(a: JSONArray) = List(a.length()) { a.getString(it) }
    }
}

/** Todos os códigos de uma leitura, sem repetir: confirmados, pendentes e permanentes. */
fun TechnicalScan.allCodes(): List<String> =
    (confirmed + pending + permanent.orEmpty()).distinct()

/** Resumo curto da prontidão para guardar no registro e mostrar no relatório. */
fun readinessSummary(readiness: Readiness?): String? {
    if (readiness == null) return null
    val done = readiness.monitors.count { it.complete }
    val missing = readiness.monitors.filter { it.supported && !it.complete }.map { it.name }
    return buildString {
        append(if (readiness.milOn) "Luz de injeção acesa (${readiness.dtcCount} código(s))" else "Luz de injeção apagada")
        append("; $done/${readiness.monitors.size} monitores completos")
        if (missing.isNotEmpty()) append("; incompletos: ${missing.joinToString(", ")}")
    }
}

/**
 * Monta um [DiagnosisRecord] a partir de uma leitura técnica. [after] = leitura feita depois do reparo e da
 * limpeza (se houver); [clearOutcome] = resultado da limpeza controlada, quando ela aconteceu.
 */
fun fromTechnicalScan(
    vehicleLabel: String,
    scan: TechnicalScan,
    symptoms: String,
    repairs: String,
    clearOutcome: ClearOutcome? = null,
    after: TechnicalScan? = null,
    notes: String = "",
): DiagnosisRecord = DiagnosisRecord(
    id = "${scan.wallMs}-${Random.nextInt(1000, 10000)}",
    wallMs = scan.wallMs,
    vehicleLabel = vehicleLabel,
    codesBefore = scan.allCodes(),
    codesAfter = after?.allCodes(),
    sensors = scan.sensors,
    freezeFrame = scan.freezeFrame,
    readinessText = readinessSummary(scan.readiness),
    symptoms = symptoms,
    repairs = repairs,
    clearOutcome = clearOutcome?.name,
    notes = notes,
)
