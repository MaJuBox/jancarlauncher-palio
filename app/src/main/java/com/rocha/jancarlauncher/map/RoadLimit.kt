package com.rocha.jancarlauncher.map

/**
 * Limite da via (pedido da Mayra, 2026-12-09): de onde vem o limite que vale na tela e no aviso falado.
 *
 * Prioridade: 1) placa / dado `maxspeed` do mapa; 2) tipo da via no mapa → limite padrão do CTB; 3) limite
 * configurado pela usuária. O CTB (art. 61, § 1º) vale quando NÃO há placa — havendo placa, vale a placa. O limite
 * do CTB é um fallback por tipo de via, nunca uma garantia para uma via específica.
 */
enum class LimitSource { Sign, RoadType, Configured }

data class EffectiveLimit(val limit: Int, val source: LimitSource)

object RoadLimit {
    /** CTB art. 61, § 1º (automóvel como o Palio), por tipo de via do OpenStreetMap. */
    fun ctbForHighway(highway: String?): Int? = when (highway) {
        "motorway" -> 110 // rodovia de pista dupla (via urbana de trânsito rápido também é 80 — ver nota no README)
        "trunk" -> 100 // rodovia de pista simples
        "primary" -> 60 // via arterial
        "secondary", "tertiary" -> 40 // via coletora
        "residential", "unclassified", "living_street", "service" -> 30 // via local
        "track" -> 60 // estrada
        else -> null
    }

    /** "80", "80 km/h", "50 mph" → km/h; "RO:urban" e afins (limite por zona, sem número) → null. */
    fun parseMaxspeed(raw: String?): Int? {
        val s = raw?.trim() ?: return null
        if (s.startsWith("RO:", ignoreCase = true)) return null
        val m = Regex("""^(\d+(?:[.,]\d+)?)\s*(mph|km/h|kmh)?$""", RegexOption.IGNORE_CASE).matchEntire(s) ?: return null
        val value = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val kmh = if (m.groupValues[2].equals("mph", ignoreCase = true)) value * 1.60934 else value
        return kmh.toInt().takeIf { it in 5..350 }
    }

    /** Limite que vale: placa/mapa, senão tipo da via (CTB), senão o configurado; `null` = sem limite conhecido. */
    fun effective(maxspeed: Int?, highway: String?, userLimit: Int?): EffectiveLimit? {
        maxspeed?.let { return EffectiveLimit(it, LimitSource.Sign) }
        ctbForHighway(highway)?.let { return EffectiveLimit(it, LimitSource.RoadType) }
        userLimit?.let { return EffectiveLimit(it, LimitSource.Configured) }
        return null
    }

    /** De onde veio o limite, para mostrar na tela. */
    fun sourceLabel(source: LimitSource): String = when (source) {
        LimitSource.Sign -> "placa/mapa"
        LimitSource.RoadType -> "tipo da via (CTB)"
        LimitSource.Configured -> "configurado"
    }
}
