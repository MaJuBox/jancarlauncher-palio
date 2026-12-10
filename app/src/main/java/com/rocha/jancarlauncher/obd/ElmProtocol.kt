package com.rocha.jancarlauncher.obd

/**
 * Conversa com o adaptador ELM327 (OBD-II) só com comandos padrão: inicialização AT do ELM e PIDs do modo 01 da
 * SAE J1979. Nenhum PID de fabricante. Funções puras (testáveis); o socket fica em [ObdClient].
 */
object ElmProtocol {
    /** Reinicia o ELM, sem eco, sem quebra de linha extra, sem espaços, sem cabeçalho, protocolo automático. */
    val INIT = listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")

    // PIDs do modo 01 usados (SAE J1979).
    const val PIDS_01_20 = 0x00
    const val PIDS_21_40 = 0x20
    const val PIDS_41_60 = 0x40
    const val COOLANT = 0x05 // temperatura do líquido de arrefecimento (água do motor), °C
    const val MAP = 0x0B // pressão absoluta do coletor, kPa
    const val RPM = 0x0C
    const val SPEED = 0x0D // km/h
    const val IAT = 0x0F // temperatura do ar admitido, °C
    const val MAF = 0x10 // fluxo de massa de ar, g/s
    const val ETHANOL = 0x52 // % de etanol no combustível
    const val THROTTLE = 0x11 // posição da borboleta, %
    const val PEDAL = 0x49 // posição do pedal do acelerador D, %

    fun request(pid: Int): String = "01%02X".format(pid)

    /**
     * Bytes de dados da resposta do modo 01 para [pid] ("41 0C 1A F8" → [0x1A, 0xF8]). `null` = sem resposta
     * útil ("NO DATA", "?", "UNABLE TO CONNECT", resposta curta).
     */
    fun parse(raw: String, pid: Int, bytes: Int): IntArray? = parseMode(raw, mode = 1, pid, bytes)

    /**
     * O mesmo, para outro modo: o marcador é `0x40 + modo` + PID (`42 05 ...` no modo 02 = freeze frame). Usado
     * pelo freeze frame (modo 02) e por qualquer leitura fora do modo 01.
     */
    fun parseMode(raw: String, mode: Int, pid: Int, bytes: Int): IntArray? {
        val hex = raw.uppercase().replace("SEARCHING...", "").filter { it in '0'..'9' || it in 'A'..'F' }
        val tag = "%02X%02X".format(0x40 + mode, pid)
        val i = hex.indexOf(tag)
        if (i < 0) return null
        val start = i + tag.length
        if (hex.length < start + 2 * bytes) return null
        return try {
            IntArray(bytes) { k -> hex.substring(start + 2 * k, start + 2 * k + 2).toInt(16) }
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** VIN pelo modo 09 PID 02 (`0902` → `49 02 01` + 17 bytes ASCII). `null` = a ECU não informou. */
    fun parseVin(raw: String): String? {
        val lines = raw.uppercase().split('\r', '\n')
            .map { it.replace(" ", "").replace(">", "").replace("SEARCHING...", "") }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty() || lines.any { it.contains("NODATA") || it.contains("?") }) return null
        // CAN multiquadro (`0:...`, `1:...`): junta em ordem; KWP/ISO 9141 vem numa linha só.
        val frames = lines.mapNotNull { FRAME.matchEntire(it) }
        val hex = if (frames.isNotEmpty()) {
            frames.sortedBy { it.groupValues[1].toIntOrNull(16) ?: 0 }.joinToString("") { it.groupValues[2] }
        } else {
            lines.joinToString("")
        }
        val i = hex.indexOf("490201")
        if (i < 0) return null
        val start = i + "490201".length
        if (hex.length < start + 34) return null
        val vin = hex.substring(start, start + 34).chunked(2)
            .mapNotNull { it.toIntOrNull(16)?.toChar() }.joinToString("")
        // VIN tem 17 caracteres; I, O e Q não existem em VIN (não confundir com 1 e 0).
        return vin.takeIf { it.length == 17 && it.all { c -> c in 'A'..'Z' || c in '0'..'9' } && it.none { c -> c == 'I' || c == 'O' || c == 'Q' } }
    }

    /** Texto do freeze frame (momento da falha): o código que disparou + os valores lidos, com nomes em português. */
    fun freezeFrameText(dtc: String?, values: Map<Int, Float>): String = buildString {
        append("Falha registrada: ${dtc ?: "—"}")
        if (values.isEmpty()) {
            append(" (sem valores guardados)")
        } else {
            values.entries.sortedBy { it.key }.forEach { (pid, value) ->
                val info = PidCatalog.find(pid)
                appendLine()
                append("${info?.name ?: "PID 0x${pid.toString(16).uppercase()}"}: ${info?.format(value) ?: value.toString()} ${info?.unit ?: ""}")
            }
        }
    }

    private val FRAME = Regex("^([0-9A-F]):([0-9A-F]+)$")

    /** PIDs suportados a partir da resposta de 0100/0120/0140 (4 bytes, bit mais alto = [base] + 1). */
    fun supported(bitmap: IntArray, base: Int): Set<Int> = buildSet {
        for (i in 0 until 32) {
            val byte = bitmap.getOrNull(i / 8) ?: continue
            if (byte and (0x80 shr (i % 8)) != 0) add(base + i + 1)
        }
    }

    fun rpm(d: IntArray) = (256 * d[0] + d[1]) / 4f
    fun speed(d: IntArray) = d[0].toFloat()
    fun intakeTemp(d: IntArray) = d[0] - 40f
    fun coolantTemp(d: IntArray) = d[0] - 40f
    fun manifoldPressure(d: IntArray) = d[0].toFloat()
    fun mafGramsPerSecond(d: IntArray) = (256 * d[0] + d[1]) / 100f
    fun ethanolPercent(d: IntArray) = d[0] * 100f / 255f
    fun percent(d: IntArray) = d[0] * 100f / 255f

    /** Lê a tensão no pino 16 do conector OBD (bateria do carro). */
    const val VOLTAGE = "ATRV"

    /** Correção da tensão do `ATRV` para este adaptador (clones erram ±0,3 V); calibrar com um multímetro. */
    const val ATRV_OFFSET_V = 0f

    /** Resposta do `ATRV` ("12.6V", "14.1 V") → volts; fora de 5..20 V é leitura ruim (`null`). */
    fun parseVoltage(raw: String): Float? {
        val v = Regex("""(\d{1,2}(?:\.\d+)?)\s*V""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1)?.toFloatOrNull()
            ?: return null
        return v.takeIf { it in 5f..20f }
    }
}
