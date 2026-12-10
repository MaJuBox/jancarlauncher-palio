package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ObdProblemTest {
    @Test fun fromError_securityException_isNoPermission() {
        assertEquals(ObdProblem.NoPermission, ObdProblem.fromError(SecurityException("x")))
    }

    @Test fun fromError_ioExceptionOnConnect_isUnreachable() {
        assertEquals(
            ObdProblem.Unreachable,
            ObdProblem.fromError(IOException("read failed, socket might closed or timeout")),
        )
    }

    @Test fun fromError_connectTimeout_isUnreachable() {
        assertEquals(ObdProblem.Unreachable, ObdProblem.fromError(ConnectTimeoutException(15_000)))
    }

    @Test fun fromError_busy_isBusy() {
        assertEquals(ObdProblem.Busy, ObdProblem.fromError(IOException("Device or resource busy")))
    }

    @Test fun fromError_noAnswer_isNoAnswer() {
        assertEquals(ObdProblem.NoAnswer, ObdProblem.fromError(IllegalStateException("sem resposta do carro")))
    }

    @Test fun text_isNeverBlank() {
        assertTrue(ObdProblem.entries.all { it.text().isNotBlank() })
        assertTrue(ObdProblem.NotPaired.text().contains("pareado"))
        assertTrue(ObdProblem.BluetoothOff.text().contains("Bluetooth"))
    }

    @Test fun afterFailure_userRequestedReconnect_isNotAProblem() {
        assertEquals(null, ObdProblem.afterFailure(IOException("socket closed"), userRequested = true))
    }

    @Test fun afterFailure_otherwise_isFromError() {
        assertEquals(ObdProblem.Busy, ObdProblem.afterFailure(IOException("Device or resource busy"), userRequested = false))
    }
}
