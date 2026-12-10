package com.rocha.jancarlauncher.obd

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Textos da aba Viagens (puros, testáveis). */
object TripText {
    private val ptBr = Locale("pt", "BR")

    /** "12,4 km · 18 min · 13,2 km/L · R$ 5,82" (o R$ só com os dois preços definidos). */
    fun main(r: TripRecord, gasCents: Int?, ethCents: Int?): String {
        val km = String.format(ptBr, "%.1f km", r.km)
        val kml = r.kmPerLiter?.let { String.format(ptBr, "%.1f km/L", it.coerceAtMost(99.9)) } ?: "— km/L"
        val cost = TripCost.reais(r.liters, r.ethanolLiters, gasCents, ethCents)?.let { TripCost.text(it) }
        return listOfNotNull(km, duration(r.movingS), kml, cost).joinToString(" · ")
    }

    /** "média 41 km/h · máx 98 km/h". */
    fun speeds(r: TripRecord): String =
        "média ${r.avgKmh?.roundToInt()?.toString() ?: "—"} km/h · máx ${r.maxKmh.roundToInt()} km/h"

    /** "hoje 08:12", "ontem 18:40" ou "14/11 07:55" (início da viagem). */
    fun whenText(r: TripRecord, nowWallMs: Long): String {
        val time = SimpleDateFormat("HH:mm", ptBr).format(Date(r.startWallMs))
        return when (dayDiff(r.startWallMs, nowWallMs)) {
            0 -> "hoje $time"
            1 -> "ontem $time"
            else -> SimpleDateFormat("dd/MM HH:mm", ptBr).format(Date(r.startWallMs))
        }
    }

    /** "HOJE · 3 viagens", "SEMANA · 1 viagem", "HOJE · nenhuma viagem". */
    fun summaryTitle(p: TripPeriod, s: TripSummary): String = "${p.label} · " + when (s.count) {
        0 -> "nenhuma viagem"
        1 -> "1 viagem"
        else -> "${s.count} viagens"
    }

    /** "48,0 km · 1 h 12 min · R$ 21,40" (o R$ só com os dois preços definidos). */
    fun summaryMain(s: TripSummary, gasCents: Int?, ethCents: Int?): String {
        val cost = TripCost.reais(s.liters, s.ethanolLiters, gasCents, ethCents)?.let { TripCost.text(it) }
        return listOfNotNull(String.format(ptBr, "%.1f km", s.km), duration(s.driveS), cost).joinToString(" · ")
    }

    /** "média 12,0 km/L (↑ 0,6 vs. sua média)"; a comparação é com todas as viagens e só em Hoje/Semana. */
    fun summaryEfficiency(s: TripSummary, baseline: TripSummary, p: TripPeriod): String {
        val kml = s.kmPerLiter ?: return "média — km/L"
        val head = String.format(ptBr, "média %.1f km/L", kml.coerceAtMost(99.9))
        val base = baseline.kmPerLiter
        if (p == TripPeriod.Tudo || base == null) return head
        val delta = kml - base
        return when {
            abs(delta) < 0.05 -> "$head (na sua média)"
            else -> head + String.format(ptBr, " (%s %.1f vs. sua média)", if (delta > 0) "↑" else "↓", abs(delta))
        }
    }

    /** "agora 14,1 km/L (últimos 5 min)"; `null` sem leitura recente. */
    fun recent(r: TripRecord): String? =
        r.recentKmPerLiter?.let { String.format(ptBr, "agora %.1f km/L (últimos 5 min)", it.coerceAtMost(99.9)) }

    /** "melhor trecho 18,2 km/L · pior 7,9 km/L" (trechos de 1 km); `null` sem os dois. */
    fun segments(r: TripRecord): String? {
        val best = r.bestKml ?: return null
        val worst = r.worstKml ?: return null
        return String.format(ptBr, "melhor trecho %.1f km/L · pior %.1f km/L", best.coerceAtMost(99.9), worst.coerceAtMost(99.9))
    }

    /** "parado 4 min (18%) · 2.350 rpm médio · água máx 92 °C · bateria mín 13,6 V"; partes sem dado saem; tudo vazio = `null`. */
    fun stopsAndEngine(r: TripRecord): String? {
        val stopped = r.stoppedShare?.takeIf { r.stoppedS > 0.0 }
            ?.let { "parado ${duration(r.stoppedS)} (${(it * 100).roundToInt()}%)" }
        val rpm = r.avgRpm?.let { String.format(ptBr, "%,d rpm médio", it.roundToInt()) }
        val water = r.maxCoolantC?.let { "água máx ${it.roundToInt()} °C" }
        val battery = r.minBatteryV?.let { String.format(ptBr, "bateria mín %.1f V", it) }
        return listOfNotNull(stopped, rpm, water, battery).takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    /** "há 23 min" desde o início da viagem. */
    fun elapsed(r: TripRecord, nowWallMs: Long): String = "há " + duration(((nowWallMs - r.startWallMs) / 1000.0).coerceAtLeast(0.0))

    /** Avisos curtos (no máximo 2) de [r] em relação às outras viagens [others]. */
    fun hints(r: TripRecord, others: List<TripRecord>): List<String> {
        val out = mutableListOf<String>()
        val mine = r.kmPerLiter
        val week = others.filter { abs(dayDiff(it.startWallMs, r.startWallMs)) <= 6 }.mapNotNull { it.kmPerLiter }
        if (mine != null && week.size >= 2 && week.all { mine > it }) out += "Mais econômica da semana"
        val share = r.stoppedShare
        if (share != null && share >= 0.30 && r.driveS >= 600.0) out += "Muito tempo parado"
        r.minBatteryV?.takeIf { it < 12.0f }?.let { out += String.format(ptBr, "Bateria chegou a %.1f V", it) }
        r.maxCoolantC?.takeIf { it >= 105f }?.let { out += "Água chegou a ${it.roundToInt()} °C" }
        return out.take(2)
    }

    internal fun duration(s: Double): String {
        val min = (s / 60.0).roundToInt()
        return if (min < 60) "$min min" else "${min / 60} h %02d min".format(min % 60)
    }

    internal fun dayDiff(a: Long, b: Long): Int {
        fun day(ms: Long) = Calendar.getInstance().apply {
            timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return ((day(b) - day(a)) / 86_400_000.0).roundToInt()
    }
}
