package com.rocha.jancarlauncher.obd

import java.util.Locale

/**
 * Um PID padrão do modo 01 (SAE J1979) com leitura numérica: nome em português, unidade, quantos bytes de dados e a
 * fórmula. Só PIDs de norma, nenhum de fabricante; só leitura.
 */
class PidInfo(
    val pid: Int,
    val name: String,
    val unit: String,
    val bytes: Int,
    private val decimals: Int = 0,
    private val formula: (IntArray) -> Float,
) {
    /** `null` se a resposta veio curta (menos bytes que o PID pede). */
    fun decode(d: IntArray): Float? = if (d.size < bytes) null else formula(d)

    fun format(value: Float?): String =
        if (value == null) "—" else String.format(Locale.forLanguageTag("pt-BR"), "%.${decimals}f", value)
}

/** Tabela dos PIDs que a tela "Sensores ao vivo" sabe ler e mostrar. */
object PidCatalog {
    private fun u16(d: IntArray) = 256 * d[0] + d[1]
    private fun pct(d: IntArray) = d[0] * 100f / 255f
    private fun trim(d: IntArray) = (d[0] - 128) * 100f / 128f
    private fun temp(d: IntArray) = d[0] - 40f

    val all: List<PidInfo> = buildList {
        add(PidInfo(0x04, "Carga do motor", "%", 1, 0) { pct(it) })
        add(PidInfo(0x05, "Temperatura da água", "°C", 1, 0) { temp(it) })
        add(PidInfo(0x06, "Ajuste curto de combustível (banco 1)", "%", 1, 1) { trim(it) })
        add(PidInfo(0x07, "Ajuste longo de combustível (banco 1)", "%", 1, 1) { trim(it) })
        add(PidInfo(0x08, "Ajuste curto de combustível (banco 2)", "%", 1, 1) { trim(it) })
        add(PidInfo(0x09, "Ajuste longo de combustível (banco 2)", "%", 1, 1) { trim(it) })
        add(PidInfo(0x0A, "Pressão do combustível", "kPa", 1, 0) { it[0] * 3f })
        add(PidInfo(0x0B, "Pressão do coletor (MAP)", "kPa", 1, 0) { it[0].toFloat() })
        add(PidInfo(0x0C, "Giro do motor", "rpm", 2, 0) { u16(it) / 4f })
        add(PidInfo(0x0D, "Velocidade", "km/h", 1, 0) { it[0].toFloat() })
        add(PidInfo(0x0E, "Avanço de ignição", "°", 1, 1) { it[0] / 2f - 64f })
        add(PidInfo(0x0F, "Temperatura do ar admitido", "°C", 1, 0) { temp(it) })
        add(PidInfo(0x10, "Fluxo de ar (MAF)", "g/s", 2, 1) { u16(it) / 100f })
        add(PidInfo(0x11, "Posição da borboleta", "%", 1, 0) { pct(it) })
        val o2 = listOf("B1S1", "B1S2", "B1S3", "B1S4", "B2S1", "B2S2", "B2S3", "B2S4")
        o2.forEachIndexed { i, s -> add(PidInfo(0x14 + i, "Sonda lambda $s (tensão)", "V", 2, 2) { it[0] / 200f }) }
        add(PidInfo(0x1F, "Tempo desde a partida", "s", 2, 0) { u16(it).toFloat() })
        add(PidInfo(0x21, "Distância com luz da injeção acesa", "km", 2, 0) { u16(it).toFloat() })
        add(PidInfo(0x2C, "EGR comandado", "%", 1, 0) { pct(it) })
        add(PidInfo(0x2D, "Erro do EGR", "%", 1, 1) { it[0] * 100f / 128f - 100f })
        add(PidInfo(0x2E, "Purga do canister comandada", "%", 1, 0) { pct(it) })
        add(PidInfo(0x2F, "Nível de combustível", "%", 1, 0) { pct(it) })
        add(PidInfo(0x30, "Partidas a quente desde apagar falhas", "", 1, 0) { it[0].toFloat() })
        add(PidInfo(0x31, "Distância desde apagar falhas", "km", 2, 0) { u16(it).toFloat() })
        add(PidInfo(0x33, "Pressão barométrica", "kPa", 1, 0) { it[0].toFloat() })
        listOf("B1S1", "B2S1", "B1S2", "B2S2").forEachIndexed { i, s ->
            add(PidInfo(0x3C + i, "Temperatura do catalisador $s", "°C", 2, 0) { u16(it) / 10f - 40f })
        }
        add(PidInfo(0x42, "Tensão do módulo", "V", 2, 1) { u16(it) / 1000f })
        add(PidInfo(0x43, "Carga absoluta", "%", 2, 0) { u16(it) * 100f / 255f })
        add(PidInfo(0x44, "Razão ar/combustível comandada (lambda)", "", 2, 2) { u16(it) * 2f / 65536f })
        add(PidInfo(0x45, "Borboleta relativa", "%", 1, 0) { pct(it) })
        add(PidInfo(0x46, "Temperatura ambiente", "°C", 1, 0) { temp(it) })
        add(PidInfo(0x47, "Borboleta absoluta B", "%", 1, 0) { pct(it) })
        add(PidInfo(0x49, "Pedal do acelerador D", "%", 1, 0) { pct(it) })
        add(PidInfo(0x4A, "Pedal do acelerador E", "%", 1, 0) { pct(it) })
        add(PidInfo(0x4C, "Borboleta comandada", "%", 1, 0) { pct(it) })
        add(PidInfo(0x4D, "Tempo com a luz da injeção acesa", "min", 2, 0) { u16(it).toFloat() })
        add(PidInfo(0x4E, "Tempo desde apagar falhas", "min", 2, 0) { u16(it).toFloat() })
        add(PidInfo(0x52, "Etanol no combustível", "%", 1, 0) { pct(it) })
        add(PidInfo(0x5C, "Temperatura do óleo", "°C", 1, 0) { temp(it) })
        add(PidInfo(0x5E, "Consumo de combustível", "L/h", 2, 1) { u16(it) / 20f })
    }.sortedBy { it.pid }

    private val byPid = all.associateBy { it.pid }

    /** PIDs que só dizem quais outros existem (0x00, 0x20, 0x40...): não são sensores. */
    private fun isBitmap(pid: Int) = pid % 0x20 == 0

    fun find(pid: Int): PidInfo? = byPid[pid]

    /**
     * Do que o carro disse suportar: (os que a tela sabe ler, em ordem; os outros PIDs padrão ou desconhecidos, só para
     * listar). As listas de PIDs (0x20, 0x40...) ficam de fora dos dois.
     */
    fun split(supported: Set<Int>): Pair<List<PidInfo>, List<Int>> {
        val known = supported.sorted().mapNotNull { byPid[it] }
        val other = supported.sorted().filter { it !in byPid && !isBitmap(it) }
        return known to other
    }
}
