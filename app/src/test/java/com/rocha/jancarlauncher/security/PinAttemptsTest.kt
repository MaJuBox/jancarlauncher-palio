package com.rocha.jancarlauncher.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAttemptsTest {
    @Test fun fresh_fiveAttemptsLeft() {
        val a = PinAttempts()
        assertEquals(5, a.remainingAttempts())
        assertFalse(a.isLockedOut(1_000L))
        assertEquals(0L, a.remainingLockoutSeconds(1_000L))
    }

    @Test fun fourFailures_stillOpen() {
        val a = PinAttempts()
        repeat(4) { assertFalse(a.recordFailure(1_000L)) }
        assertEquals(1, a.remainingAttempts())
        assertFalse(a.isLockedOut(1_000L))
    }

    @Test fun fifthFailure_locksForFiveMinutes() {
        val a = PinAttempts()
        repeat(4) { a.recordFailure(1_000L) }
        assertTrue(a.recordFailure(1_000L)) // esta travou
        assertTrue(a.isLockedOut(1_000L))
        assertEquals(0, a.remainingAttempts())
        val remaining = a.remainingLockoutSeconds(1_000L)
        assertTrue(remaining in 1..300)
        assertEquals(300L, a.remainingLockoutSeconds(1_000L))
        // No fim dos 5 minutos, destrava.
        assertFalse(a.isLockedOut(1_000L + PinAttempts.LOCKOUT_MS))
        assertEquals(0L, a.remainingLockoutSeconds(1_000L + PinAttempts.LOCKOUT_MS))
    }

    @Test fun failureAfterExpiredLockout_restartsCount() {
        val a = PinAttempts()
        repeat(5) { a.recordFailure(1_000L) }
        assertTrue(a.isLockedOut(1_000L))
        // Bloqueio expirado: o próximo erro é a 1ª tentativa de novo, não trava.
        val after = 1_000L + PinAttempts.LOCKOUT_MS + 1
        assertFalse(a.isLockedOut(after))
        assertFalse(a.recordFailure(after))
        assertEquals(4, a.remainingAttempts())
    }

    @Test fun success_resetsCount() {
        val a = PinAttempts()
        repeat(3) { a.recordFailure(1_000L) }
        a.recordSuccess()
        assertEquals(0, a.failures)
        assertEquals(5, a.remainingAttempts())
        assertFalse(a.isLockedOut(1_000L))
    }

    @Test fun success_afterLockout_clearsLock() {
        val a = PinAttempts()
        repeat(5) { a.recordFailure(1_000L) }
        assertTrue(a.isLockedOut(1_000L))
        a.recordSuccess()
        assertFalse(a.isLockedOut(1_000L))
        assertEquals(5, a.remainingAttempts())
    }
}
