package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuseReportTest {
    private fun input() = MuseReportInput(
        live = ObdClient.Live(
            status = ObdClient.Status.Connected,
            adapter = "OBDII",
            speedKmh = 80f,
            rpm = 3246f,
            coolantC = 92f,
            batteryV = 13.8f,
            throttlePct = 25f,
            litersPerHour = 6.5f,
            kmPerLiter = 12.3f,
            ethanolPercent = 27f,
            supported = setOf(0x0C, 0x0D, 0x05, 0x2F),
            extra = mapOf(0x2F to 50f, 0x0E to 12f),
            vin = "9BWZZZ377VT004251",
            freezeFrame = "Falha registrada: P0133",
        ),
        trip = Trip(liters = 10.0, km = 123.0),
        currentTrip = TripRecord(startWallMs = 1_700_000_000_000L, endWallMs = 1_700_000_100_000L, movingS = 3600.0, km = 50.0, liters = 4.0, ethanolLiters = 1.0, maxKmh = 110f),
        trips = listOf(
            TripRecord(startWallMs = 1_700_000_000_000L, endWallMs = 1_700_000_100_000L, movingS = 3600.0, km = 50.0, liters = 4.0, ethanolLiters = 1.0, maxKmh = 110f),
        ),
        lastScan = ScanResult(wallMs = 1_700_000_000_000L, mil = MilStatus(milOn = true, count = 1), confirmed = listOf("P0133"), pending = emptyList(), permanent = null),
        gasCents = 600,
        ethCents = 400,
        extra = mapOf(0x2F to 50f, 0x0E to 12f),
        vin = "9BWZZZ377VT004251",
        freezeFrame = "Falha registrada: P0133",
    )

    @Test fun build_containsEverything() {
        val text = MuseReport.build(input(), nowMs = 1_700_000_200_000L)
        assertTrue(text.contains("Fiat Palio Fire 1.0 16V 2001"))
        assertTrue(text.contains("3246 rpm"))
        assertTrue(text.contains("80 km/h"))
        assertTrue(text.contains("92 °C"))
        assertTrue(text.contains("123,0 km"))
        assertTrue(text.contains("P0133"))
        assertTrue(text.contains("Luz de injeção: ACESA"))
        assertTrue(text.contains("9BWZZZ377VT004251"))
        assertTrue(text.contains("Nível de combustível"))
        assertTrue(text.contains("Avanço de ignição"))
        assertTrue(text.contains("Falha registrada: P0133"))
        assertTrue(text.contains("o app NÃO apaga códigos"))
        assertFalse(text.contains("null"))
    }

    @Test fun build_withoutData_saysSo() {
        val text = MuseReport.build(MuseReportInput(ObdClient.Live(), Trip(), null, emptyList(), null, null, null))
        assertTrue(text.contains("não conectado"))
        assertTrue(text.contains("Nenhuma viagem registrada ainda"))
        assertTrue(text.contains("Nenhuma leitura de falhas ainda"))
        assertTrue(text.contains("VIN: não lido"))
    }
}
