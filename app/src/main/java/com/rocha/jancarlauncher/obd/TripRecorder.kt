package com.rocha.jancarlauncher.obd

/** Uma viagem fechada (ou a atual): do 1º movimento ao último dado recebido. */
data class TripRecord(
    val startWallMs: Long,
    val endWallMs: Long,
    /** Tempo andando (velocidade > 0), s. */
    val movingS: Double,
    val km: Double,
    val liters: Double,
    /** Litros de etanol equivalentes ([TripCost.ethanolWeight]), para o custo em R$. */
    val ethanolLiters: Double,
    val maxKmh: Float,
    /** Tempo parado (velocidade 0) com a viagem aberta, s. */
    val stoppedS: Double = 0.0,
    /** Soma de rpm × segundos e os segundos com rpm lido: a média sai da divisão. */
    val rpmSum: Double = 0.0,
    val rpmS: Double = 0.0,
    val maxCoolantC: Float? = null,
    val minBatteryV: Float? = null,
    /** Melhor e pior km/L entre os trechos de 1 km. */
    val bestKml: Double? = null,
    val worstKml: Double? = null,
    /** km/L dos últimos [TripRecorder.RECENT_S] s; só da viagem ao vivo, não é gravado. */
    val recentKmPerLiter: Double? = null,
) {
    /** Tempo de viagem andando + parado. */
    val driveS: Double get() = movingS + stoppedS
    val stoppedShare: Double? get() = if (driveS > 0.0) stoppedS / driveS else null
    val avgRpm: Double? get() = if (rpmS >= 60.0) rpmSum / rpmS else null
    val avgKmh: Double? get() = if (movingS >= 60.0) km / (movingS / 3600.0) else null
    val kmPerLiter: Double? get() = if (liters >= Trip.MIN_LITERS && km >= Trip.MIN_KM) km / liters else null
}

/**
 * Viagens separadas por ligada do carro (escolha do dono, 2026-11-17): começa quando o OBD conecta e o carro anda;
 * termina quando a sessão OBD cai (ignição desligada) e não volta em [graceMs] (parada rápida, ex.: posto, não
 * divide). O fim é o último dado recebido, nunca a hora em que a central acordou. Viagens com < 0,3 km são
 * descartadas. Tempo em `elapsedRealtime` (conta durante a suspensão); horário em parede só para mostrar.
 */
class TripRecorder(private val graceMs: Long = 180_000) {
    private var cur: TripRecord? = null
    /** Último dado de verdade (velocidade lida): a espera de [graceMs] conta daqui, nunca de quando a queda foi notada. */
    private var lastElapsed = 0L
    /** Janela dos últimos [RECENT_S] s (dt, km, L) e o trecho de 1 km em andamento. */
    private val window = ArrayDeque<DoubleArray>()
    private var segKm = 0.0
    private var segL = 0.0

    val current: TripRecord? @Synchronized get() = cur

    @Synchronized
    fun sample(
        elapsedMs: Long, wallMs: Long, speedKmh: Float?, litersPerHour: Float?, ethanol: Float, dtS: Double,
        rpm: Float? = null, coolantC: Float? = null, batteryV: Float? = null,
    ): TripRecord? {
        val finished = closeIfExpired(elapsedMs)
        // Sem velocidade (ignição em ACC, ECU desligada) não é dado: não abre nem estende a viagem.
        if (speedKmh == null) return finished
        val moving = speedKmh > 0f
        var t = cur
        if (t == null) {
            if (!moving) return finished
            t = TripRecord(wallMs, wallMs, 0.0, 0.0, 0.0, 0.0, 0f)
            resetWindows()
        }
        if (dtS > 0.0 && dtS <= Trip.MAX_GAP_S) {
            val l = (litersPerHour ?: 0f) * dtS / 3600.0
            val km = speedKmh * dtS / 3600.0
            t = t.copy(
                movingS = t.movingS + if (moving) dtS else 0.0,
                stoppedS = t.stoppedS + if (moving) 0.0 else dtS,
                km = t.km + km,
                liters = t.liters + l,
                ethanolLiters = t.ethanolLiters + l * TripCost.ethanolWeight(ethanol),
                rpmSum = t.rpmSum + (rpm?.let { it * dtS } ?: 0.0),
                rpmS = t.rpmS + if (rpm != null) dtS else 0.0,
            )
            t = trackKmPerLiter(t, dtS, km, l)
        }
        cur = t.copy(
            endWallMs = wallMs,
            maxKmh = maxOf(t.maxKmh, speedKmh),
            maxCoolantC = listOfNotNull(t.maxCoolantC, coolantC).maxOrNull(),
            minBatteryV = listOfNotNull(t.minBatteryV, batteryV?.takeIf { it > 0f }).minOrNull(),
        )
        lastElapsed = elapsedMs
        return finished
    }

    /**
     * A sessão OBD caiu. Não muda nada: a espera já conta do último dado. (A queda pode ser notada só ao acordar da
     * suspensão, horas depois; contar dali juntaria a viagem de ontem com a de hoje.)
     */
    @Suppress("UNUSED_PARAMETER")
    fun disconnected(elapsedMs: Long, wallMs: Long) {}

    /** Chamado de tempos em tempos: fecha a viagem se a espera passou. */
    @Synchronized
    fun tick(elapsedMs: Long): TripRecord? = closeIfExpired(elapsedMs)

    private fun closeIfExpired(now: Long): TripRecord? {
        val t = cur ?: return null
        if (now - lastElapsed <= graceMs) return null
        cur = null
        resetWindows()
        // O km/L recente só faz sentido ao vivo.
        return t.copy(recentKmPerLiter = null).takeIf { it.km >= Trip.MIN_KM }
    }

    private fun resetWindows() { window.clear(); segKm = 0.0; segL = 0.0 }

    /** Atualiza o km/L dos últimos [RECENT_S] s e fecha trechos de 1 km (melhor/pior). */
    private fun trackKmPerLiter(t: TripRecord, dtS: Double, km: Double, l: Double): TripRecord {
        window.addLast(doubleArrayOf(dtS, km, l))
        var span = window.sumOf { it[0] }
        while (span > RECENT_S && window.size > 1) span -= window.removeFirst()[0]
        val wKm = window.sumOf { it[1] }
        val wL = window.sumOf { it[2] }
        var out = t.copy(recentKmPerLiter = if (wL >= 0.02 && wKm >= 0.2) wKm / wL else null)
        segKm += km
        segL += l
        if (segKm >= 1.0) {
            if (segL >= 0.02) {
                val kml = segKm / segL
                out = out.copy(bestKml = maxOf(out.bestKml ?: kml, kml), worstKml = minOf(out.worstKml ?: kml, kml))
            }
            segKm = 0.0
            segL = 0.0
        }
        return out
    }

    companion object {
        const val RECENT_S = 300.0
    }
}
