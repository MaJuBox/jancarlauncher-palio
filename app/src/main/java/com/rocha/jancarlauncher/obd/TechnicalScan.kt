package com.rocha.jancarlauncher.obd

/**
 * Leitura técnica completa do Modo Técnico (etapas 5–6 do PROJETO-MYA-CAR.md). Tipos puros, sem Android:
 * o [ObdClient] produz [TechnicalScan] e o histórico ([DiagnosisHistory]) o guarda. Só dados efetivamente
 * recebidos do veículo — nunca inventar.
 */
data class Monitor(val name: String, val supported: Boolean, val complete: Boolean)

/** Monitores de prontidão (modo 01 PID 01): luz de injeção, nº de códigos e cada monitor. */
data class Readiness(
    val milOn: Boolean,
    val dtcCount: Int,
    val monitors: List<Monitor>,
)

/** Uma leitura técnica: falhas, freeze frame, prontidão e sensores — tudo que o carro respondeu. */
data class TechnicalScan(
    val wallMs: Long,
    /** Protocolo identificado pelo ELM (ex.: "ISO 9141-2"); `null` = não identificado. */
    val protocol: String?,
    val mil: MilStatus?,
    val confirmed: List<String>,
    val pending: List<String>,
    val permanent: List<String>?,
    /** Freeze frame em texto (momento da falha); `null` = sem falha guardada ou não lido. */
    val freezeFrame: String?,
    val readiness: Readiness?,
    /** Sensores lidos na hora (PID → valor); só os que a ECU respondeu. */
    val sensors: Map<Int, Float>,
    val error: String? = null,
)

/** Resultado da limpeza controlada de códigos (modo 04), depois da nova leitura e da comparação. */
enum class ClearOutcome {
    /** Nenhum dos códigos de antes aparece na nova leitura. */
    CLEARED,
    /** Pelo menos um código de antes continua na nova leitura. */
    STILL_PRESENT,
    /** Sumiu na leitura imediata e voltou depois (comparação com histórico posterior). */
    RETURNED,
    /** A ECU não aceitou o comando de limpeza. */
    ECU_REFUSED,
    /** O adaptador não conseguiu executar (sem conexão, sem resposta). */
    ADAPTER_FAILED,
    /** Código permanente (modo 0A): não sai pelo procedimento comum. */
    PERMANENT,
}

data class ClearResult(
    val outcome: ClearOutcome,
    val before: ScanResult,
    val after: ScanResult?,
    val message: String,
)
