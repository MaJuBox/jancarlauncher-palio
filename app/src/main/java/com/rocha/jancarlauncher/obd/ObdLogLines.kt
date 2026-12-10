package com.rocha.jancarlauncher.obd

/** Últimas linhas do registro do app com a tag `obd` (formato do `RingLog`: "HH:mm:ss tag: msg"). */
object ObdLogLines {
    fun recent(lines: List<String>, max: Int = 8): List<String> =
        lines.filter { it.contains(" obd: ") }.takeLast(max)
}
