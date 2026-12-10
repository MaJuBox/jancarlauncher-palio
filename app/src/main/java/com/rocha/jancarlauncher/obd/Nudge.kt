package com.rocha.jancarlauncher.obd

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** Espera que pode ser acordada antes da hora (o "reconectar agora" do OBD). */
class Nudge {
    private val pokes = Channel<Unit>(Channel.CONFLATED)

    /** Volta ao fim de [ms] ou quando [poke] é chamado (um `poke` antes do `wait` acorda só a próxima espera). */
    suspend fun wait(ms: Long) {
        withTimeoutOrNull(ms) { pokes.receive() }
    }

    fun poke() { pokes.trySend(Unit) }
}
