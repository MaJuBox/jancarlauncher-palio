package com.rocha.jancarlauncher.obd

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** A conexão com o adaptador passou do tempo e foi fechada (o `connect()` do Bluetooth não tem limite próprio no API 27). */
class ConnectTimeoutException(val timeoutMs: Long) : IOException("tempo esgotado ao conectar (${timeoutMs / 1000} s)")

/**
 * Dá um limite de tempo a uma chamada bloqueante de conexão: passado [timeoutMs], chama [onTimeout] (fechar o socket,
 * o que faz o `connect()` lançar `IOException`) e a falha vira [ConnectTimeoutException]. Pura, testável na JVM.
 */
object ConnectGuard {
    const val CONNECT_TIMEOUT_MS = 15_000L

    suspend fun <T> run(timeoutMs: Long = CONNECT_TIMEOUT_MS, onTimeout: () -> Unit, block: () -> T): T = coroutineScope {
        val timedOut = AtomicBoolean(false)
        // Dispatchers.Default: o `block` ocupa a thread de quem chamou, o vigia precisa de outra.
        val watchdog = launch(Dispatchers.Default) {
            delay(timeoutMs)
            timedOut.set(true)
            onTimeout()
        }
        try {
            block()
        } catch (e: IOException) {
            if (timedOut.get()) throw ConnectTimeoutException(timeoutMs) else throw e
        } finally {
            watchdog.cancel()
        }
    }
}
