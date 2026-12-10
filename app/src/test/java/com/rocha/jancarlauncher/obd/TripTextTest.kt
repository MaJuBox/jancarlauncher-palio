package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class TripTextTest {
    private fun at(day: Int, h: Int, m: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, day, h, m, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val rec = TripRecord(at(17, 8, 12), at(17, 8, 40), movingS = 18 * 60.0, km = 12.4, liters = 0.94,
        ethanolLiters = 0.0, maxKmh = 98f)

    @Test fun main_withPrice() {
        assertEquals("12,4 km · 18 min · 13,2 km/L · R$ 5,82", TripText.main(rec, 619, 429))
    }

    @Test fun main_withoutPrice() {
        assertEquals("12,4 km · 18 min · 13,2 km/L", TripText.main(rec, null, null))
    }

    @Test fun main_tooLittleFuel_isDash_andLongTripInHours() {
        val r = rec.copy(liters = 0.01, movingS = 65 * 60.0)
        assertEquals("12,4 km · 1 h 05 min · — km/L", TripText.main(r, null, null))
    }

    @Test fun speeds() {
        assertEquals("média 41 km/h · máx 98 km/h", TripText.speeds(rec))
    }

    private fun sum(km: Double, liters: Double, count: Int = 3) = TripSummary(count, km, 72 * 60.0, liters, 0.0)

    @Test fun summaryTitle_pluralAndEmpty() {
        assertEquals("HOJE · 3 viagens", TripText.summaryTitle(TripPeriod.Hoje, sum(1.0, 1.0, 3)))
        assertEquals("SEMANA · 1 viagem", TripText.summaryTitle(TripPeriod.Semana, sum(1.0, 1.0, 1)))
        assertEquals("HOJE · nenhuma viagem", TripText.summaryTitle(TripPeriod.Hoje, sum(0.0, 0.0, 0)))
    }

    @Test fun summaryMain_withAndWithoutPrice() {
        assertEquals("48,0 km · 1 h 12 min · R$ 21,40", TripText.summaryMain(sum(48.0, 4.0), 535, 429))
        assertEquals("48,0 km · 1 h 12 min", TripText.summaryMain(sum(48.0, 4.0), null, null))
    }

    @Test fun summaryEfficiency_upDownSameAndNoCompare() {
        val s = sum(48.0, 4.0) // 12,0 km/L
        assertEquals("média 12,0 km/L (↑ 0,6 vs. sua média)", TripText.summaryEfficiency(s, sum(45.6, 4.0), TripPeriod.Hoje))
        assertEquals("média 12,0 km/L (↓ 0,6 vs. sua média)", TripText.summaryEfficiency(s, sum(50.4, 4.0), TripPeriod.Semana))
        assertEquals("média 12,0 km/L (na sua média)", TripText.summaryEfficiency(s, sum(48.08, 4.0), TripPeriod.Hoje))
        assertEquals("média 12,0 km/L", TripText.summaryEfficiency(s, sum(45.6, 4.0), TripPeriod.Tudo))
        assertEquals("média — km/L", TripText.summaryEfficiency(sum(0.0, 0.0, 0), sum(45.6, 4.0), TripPeriod.Hoje))
    }

    @Test fun recent_andSegments_andNullWhenMissing() {
        assertEquals("agora 14,1 km/L (últimos 5 min)", TripText.recent(rec.copy(recentKmPerLiter = 14.12)))
        assertNull(TripText.recent(rec))
        assertEquals("melhor trecho 18,2 km/L · pior 7,9 km/L", TripText.segments(rec.copy(bestKml = 18.2, worstKml = 7.9)))
        assertEquals("melhor trecho 99,9 km/L · pior 7,9 km/L", TripText.segments(rec.copy(bestKml = 250.0, worstKml = 7.9)))
        assertNull(TripText.segments(rec.copy(bestKml = 18.2)))
    }

    @Test fun stopsAndEngine_allPartsOrNothing() {
        val r = rec.copy(stoppedS = 240.0, rpmSum = 2350.0 * 600, rpmS = 600.0, maxCoolantC = 92f, minBatteryV = 13.6f)
        assertEquals("parado 4 min (18%) · 2.350 rpm médio · água máx 92 °C · bateria mín 13,6 V", TripText.stopsAndEngine(r))
        assertEquals("água máx 92 °C", TripText.stopsAndEngine(rec.copy(maxCoolantC = 92f)))
        assertNull(TripText.stopsAndEngine(rec))
    }

    @Test fun elapsed_minutesAndHours() {
        assertEquals("há 23 min", TripText.elapsed(rec, at(17, 8, 35)))
        assertEquals("há 1 h 05 min", TripText.elapsed(rec, at(17, 9, 17)))
    }

    @Test fun hints_bestOfWeek_needsEnoughOthers() {
        val best = rec.copy(km = 20.0, liters = 1.0)
        val others = listOf(rec.copy(startWallMs = at(16, 8, 0)), rec.copy(startWallMs = at(15, 8, 0)))
        assertEquals(listOf("Mais econômica da semana"), TripText.hints(best, others))
        assertEquals(emptyList<String>(), TripText.hints(best, others.take(1)))
        assertEquals(emptyList<String>(), TripText.hints(rec, others + best.copy(startWallMs = at(14, 8, 0))))
    }

    @Test fun hints_stoppedBatteryCoolant_maxTwo() {
        val r = rec.copy(stoppedS = 600.0, movingS = 900.0, minBatteryV = 11.8f, maxCoolantC = 106f)
        assertEquals(listOf("Muito tempo parado", "Bateria chegou a 11,8 V"), TripText.hints(r, emptyList()))
        assertEquals(listOf("Água chegou a 106 °C"), TripText.hints(rec.copy(maxCoolantC = 106f), emptyList()))
        // Parado pouco tempo no total: não avisa.
        assertEquals(emptyList<String>(), TripText.hints(rec.copy(stoppedS = 200.0, movingS = 200.0), emptyList()))
    }

    @Test fun whenText_todayYesterdayOrDate() {
        val now = at(17, 20, 0)
        assertEquals("hoje 08:12", TripText.whenText(rec, now))
        assertEquals("ontem 18:40", TripText.whenText(rec.copy(startWallMs = at(16, 18, 40)), now))
        assertEquals("14/11 07:55", TripText.whenText(rec.copy(startWallMs = at(14, 7, 55)), now))
    }
}
