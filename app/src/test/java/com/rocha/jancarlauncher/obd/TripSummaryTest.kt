package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class TripSummaryTest {
    private fun at(day: Int, h: Int, m: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, day, h, m, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun rec(start: Long, km: Double = 10.0, liters: Double = 1.0) =
        TripRecord(start, start + 1_000, movingS = 600.0, km = km, liters = liters, ethanolLiters = 0.0, maxKmh = 80f, stoppedS = 60.0)

    private val now = at(17, 20, 0)
    private val all = listOf(rec(at(17, 8, 0)), rec(at(17, 12, 0), km = 20.0), rec(at(14, 9, 0)), rec(at(1, 9, 0)))

    @Test fun hoje_onlyToday() {
        val s = TripSummary.of(all, TripPeriod.Hoje, now)
        assertEquals(2, s.count)
        assertEquals(30.0, s.km, 1e-9)
        assertEquals(2 * 660.0, s.driveS, 1e-9)
    }

    @Test fun semana_last7Days() {
        assertEquals(3, TripSummary.of(all, TripPeriod.Semana, now).count)
    }

    @Test fun tudo_everything() {
        assertEquals(4, TripSummary.of(all, TripPeriod.Tudo, now).count)
    }

    @Test fun emptyPeriod_hasNoKmPerLiter() {
        val s = TripSummary.of(emptyList(), TripPeriod.Hoje, now)
        assertEquals(0, s.count)
        assertNull(s.kmPerLiter)
    }

    @Test fun oldRecordWithoutStopped_driveIsMoving() {
        val old = TripRecord(1, 2, 600.0, 10.0, 1.0, 0.0, 80f)
        assertEquals(600.0, TripSummary.of(listOf(old), TripPeriod.Tudo, now).driveS, 1e-9)
    }
}
