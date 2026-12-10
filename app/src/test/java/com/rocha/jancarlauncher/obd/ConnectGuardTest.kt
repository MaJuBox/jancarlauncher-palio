package com.rocha.jancarlauncher.obd

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ConnectGuardTest {
    @Test fun fastConnect_returnsValue_andNeverClosesTheSocket() = runBlocking {
        val closed = AtomicBoolean(false)
        val r = ConnectGuard.run(timeoutMs = 2_000, onTimeout = { closed.set(true) }) { 42 }
        assertEquals(42, r)
        assertFalse(closed.get())
    }

    @Test fun hungConnect_isClosedAfterTimeout_andThrowsConnectTimeout() = runBlocking {
        val latch = CountDownLatch(1)
        val t0 = System.nanoTime()
        try {
            // Simula BluetoothSocket.connect(): bloqueia até alguém fechar o socket, então lança IOException.
            ConnectGuard.run<Unit>(timeoutMs = 150, onTimeout = { latch.countDown() }) {
                latch.await(5, TimeUnit.SECONDS)
                throw IOException("socket closed")
            }
            fail("devia estourar o tempo")
        } catch (e: ConnectTimeoutException) {
            assertTrue(e.message!!.contains("tempo esgotado"))
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("levou $ms ms", ms in 100..2_500)
    }

    @Test fun ioErrorBeforeTimeout_isRethrownAsIs() = runBlocking {
        val closed = AtomicBoolean(false)
        try {
            ConnectGuard.run<Unit>(timeoutMs = 2_000, onTimeout = { closed.set(true) }) { throw IOException("Device or resource busy") }
            fail("devia lançar")
        } catch (e: IOException) {
            assertFalse(e is ConnectTimeoutException)
            assertEquals("Device or resource busy", e.message)
        }
        assertFalse(closed.get())
    }
}
