package com.rocha.jancarlauncher.obd

/**
 * Prontidão dos monitores de emissões — resposta do modo 01 PID 01 (SAE J1979 / ISO 15031-5), 4 bytes A B C D.
 *
 * Layout de bits assumido (o resumo público atual da J1979; o documento pago da SAE não foi consultado):
 * - Byte A: bit 7 = luz de injeção (MIL) acesa; bits 0–6 = nº de códigos confirmados guardados.
 * - Byte B (monitores comuns, valem para gasolina e diesel):
 *   - bits 0, 1, 2 = suportado: Falha de combustão, Sistema de combustível, Componentes;
 *   - bit 3 = tipo de motor: 0 = ignição por centelha (gasolina), 1 = ignição por compressão (diesel);
 *   - bits 4, 5, 6 = INCOMPLETO (sentido invertido: 1 = o monitor ainda não completou o teste, 0 = completo),
 *     na mesma ordem dos bits 0, 1, 2.
 * - Byte C (só ignição por centelha): bits 0–7 = suportado, nesta ordem: Catalisador, Catalisador aquecido,
 *   Evaporativo, Ar secundário, Ar-condicionado, Sensor de oxigênio, Aquecedor do sensor de oxigênio, EGR.
 * - Byte D: bits 0–7 = INCOMPLETO (1 = incompleto, 0 = completo) dos mesmos monitores do byte C, posição por posição.
 *
 * Atenção: nas revisões mais novas da J1979 o bit C4/D4 passou a ser o filtro de partículas da gasolina, e não mais o
 * ar-condicionado — aqui segue a lista do projeto (ar-condicionado), porque o catálogo é de carros a gasolina.
 * Diesel (bit B3 = 1): os bytes C e D passam a significar os monitores de diesel (catalisador NMHC, NOx/SCR etc.),
 * que não estão na lista do projeto — nesse caso só devolvemos os 3 monitores comuns, para não mostrar nomes errados.
 *
 * Exemplo (do datasheet do ELM327): `41 01 81 07 65 04` → luz acesa, 1 código; B=07: os 3 comuns suportados e
 * completos, gasolina; C=65: catalisador, evaporativo, sensor de oxigênio e aquecedor suportados; D=04: só o
 * evaporativo incompleto.
 */
object ReadinessParser {
    /** Nomes dos 8 monitores de ignição por centelha, na ordem dos bits 0–7 dos bytes C e D. */
    private val SPARK_MONITORS = listOf(
        "Catalisador",
        "Catalisador aquecido",
        "Evaporativo",
        "Ar secundário",
        "Ar-condicionado",
        "Sensor de oxigênio",
        "Aquecedor do sensor de oxigênio",
        "EGR",
    )

    /** A partir dos 4 bytes de dados do 0101; `null` = menos de 4 bytes. */
    fun parse(bytes: IntArray): Readiness? {
        if (bytes.size < 4) return null
        val a = bytes[0]
        val b = bytes[1]
        val c = bytes[2]
        val d = bytes[3]
        val milOn = a and 0x80 != 0
        val count = a and 0x7F
        val monitors = mutableListOf<Monitor>()
        // Monitores comuns: suportado nos bits 0–2, incompleto nos bits 4–6 (1 = incompleto).
        val common = listOf("Falha de combustão" to 0, "Sistema de combustível" to 1, "Componentes" to 2)
        for ((name, bit) in common) {
            monitors += Monitor(
                name = name,
                supported = b and (1 shl bit) != 0,
                complete = b and (1 shl (bit + 4)) == 0,
            )
        }
        // Ignição por centelha: byte C = suportado, byte D = incompleto (posição por posição).
        if (b and 0x08 == 0) {
            for (i in SPARK_MONITORS.indices) {
                monitors += Monitor(
                    name = SPARK_MONITORS[i],
                    supported = c and (1 shl i) != 0,
                    complete = d and (1 shl i) == 0,
                )
            }
        }
        return Readiness(milOn = milOn, dtcCount = count, monitors = monitors)
    }

    /** A partir da resposta crua do ELM ao `0101` ("41 01 ..."); `null` = sem resposta útil. */
    fun parseRaw(raw: String): Readiness? = ElmProtocol.parse(raw, 0x01, 4)?.let(::parse)
}
