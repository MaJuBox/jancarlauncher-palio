package com.rocha.jancarlauncher.obd

/**
 * Resposta do modo 04 (limpeza de códigos, SAE J1979): a ECU responde só `44` quando aceita apagar. Qualquer outra
 * coisa — `?`, `NO DATA`, `ERROR`, vazio, ou uma resposta de outro modo — é recusa ou falha, nunca aceitação.
 */
object DtcClear {
    private val ERRORS = listOf("?", "NODATA", "ERROR", "UNABLE", "STOPPED", "BUFFERFULL", "CANERROR", "BUSBUSY", "FBERROR")

    /** `true` = a ECU aceitou apagar os códigos. */
    fun parseClearResponse(raw: String): Boolean {
        val t = raw.uppercase().replace(" ", "").replace(">", "").replace("\r", "").replace("\n", "")
            .replace("SEARCHING...", "")
        if (t.isEmpty()) return false
        if (ERRORS.any { t.contains(it) }) return false
        return t.startsWith("44")
    }
}
