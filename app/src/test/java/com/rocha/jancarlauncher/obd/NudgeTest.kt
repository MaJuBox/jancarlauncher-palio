package com.rocha.jancarlauncher.obd

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgeTest {
    @Test fun wait_returnsAfterTimeout() = runTest {
        Nudge().wait(1_000)
        assertEquals(1_000L, currentTime)
    }

    @Test fun wait_returnsEarlyOnPoke() = runTest {
        val n = Nudge()
        launch { delay(200); n.poke() }
        n.wait(10_000)
        assertEquals(200L, currentTime)
    }

    @Test fun poke_beforeWait_wakesNextWaitOnce() = runTest {
        val n = Nudge()
        n.poke()
        n.wait(10_000)
        assertEquals(0L, currentTime)
        n.wait(1_000)
        assertEquals(1_000L, currentTime)
    }
}
