package com.rocha.jancarlauncher.ui.dash

/** Acelerador do Painel: o pedal do VW não zera em repouso (~15%), então o repouso aprendido vira 0%. */
object ThrottleModel {
    /** 0..100% já sem o repouso; `null` = sem dado. [rest] nulo = sem repouso aprendido (usa o valor cru). */
    fun normalize(raw: Float?, rest: Float?): Float? {
        if (raw == null) return null
        val r = rest ?: 0f
        return ((raw - r) / (100f - r) * 100f).coerceIn(0f, 100f)
    }
}

/** Repouso do pedal: o menor valor visto que seja ≤ [MAX_REST]; acima disso (pé pisando) não conta. */
class RestLearner {
    private var rest: Float? = null

    fun update(raw: Float?): Float? {
        if (raw != null && raw <= MAX_REST && (rest == null || raw < rest!!)) rest = raw
        return rest
    }

    companion object { const val MAX_REST = 25f }
}

/** Últimos [windowMs] do acelerador, no máximo [maxPoints] amostras; amostra `null` abre um vão no gráfico. */
class ThrottleHistory(private val windowMs: Long = 30_000, private val maxPoints: Int = 120) {
    private val times = ArrayDeque<Long>()
    private val values = ArrayDeque<Float?>()

    fun add(nowMs: Long, pct: Float?) {
        times.addLast(nowMs); values.addLast(pct)
        while (times.size > maxPoints) { times.removeFirst(); values.removeFirst() }
    }

    /** (x de 0 = mais antigo a 1 = agora, % ou `null`) das amostras ainda dentro da janela. */
    fun points(nowMs: Long): List<Pair<Float, Float?>> {
        val cutoff = nowMs - windowMs
        return times.indices.filter { times[it] >= cutoff }
            .map { (times[it] - cutoff).toFloat() / windowMs to values[it] }
    }
}
