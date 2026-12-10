package com.rocha.jancarlauncher.obd

enum class TripPeriod(val label: String) { Hoje("HOJE"), Semana("SEMANA"), Tudo("TUDO") }

/** Totais de um período (Hoje, Semana ou Tudo) sobre as viagens guardadas (mais a atual, se entrar na lista). */
data class TripSummary(val count: Int, val km: Double, val driveS: Double, val liters: Double, val ethanolLiters: Double) {
    val kmPerLiter: Double? get() = if (liters >= Trip.MIN_LITERS && km >= Trip.MIN_KM) km / liters else null

    companion object {
        fun of(records: List<TripRecord>, period: TripPeriod, nowWallMs: Long): TripSummary {
            val inPeriod = records.filter {
                val d = TripText.dayDiff(it.startWallMs, nowWallMs)
                when (period) {
                    TripPeriod.Hoje -> d == 0
                    TripPeriod.Semana -> d in 0..6
                    TripPeriod.Tudo -> true
                }
            }
            return TripSummary(
                count = inPeriod.size,
                km = inPeriod.sumOf { it.km },
                driveS = inPeriod.sumOf { it.driveS },
                liters = inPeriod.sumOf { it.liters },
                ethanolLiters = inPeriod.sumOf { it.ethanolLiters },
            )
        }
    }
}
