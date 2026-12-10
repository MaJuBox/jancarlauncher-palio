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
        assertTrue(text.contains("a limpeza só acontece no Modo Técnico"))
        assertFalse(text.contains("null"))
    }

    @Test fun build_withoutData_saysSo() {
        val text = MuseReport.build(MuseReportInput(ObdClient.Live(), Trip(), null, emptyList(), null, null, null))
        assertTrue(text.contains("não conectado"))
        assertTrue(text.contains("Nenhuma viagem registrada ainda"))
        assertTrue(text.contains("Nenhuma leitura de falhas ainda"))
        assertTrue(text.contains("VIN: não lido"))
    }

    private fun technicalScan(t: Long, codes: List<String>) = TechnicalScan(
        wallMs = t,
        protocol = "ISO 9141-2",
        mil = MilStatus(true, codes.size),
        confirmed = codes,
        pending = emptyList(),
        permanent = null,
        freezeFrame = "RPM 1200 · água 88 °C",
        readiness = Readiness(true, codes.size, listOf(Monitor("Catalisador", true, true), Monitor("Evap", true, false))),
        sensors = mapOf(0x0C to 1200f, 0x05 to 88f),
    )

    @Test fun build_withTechnicalScan_hasTechnicalSection() {
        val previous = listOf(
            DiagnosisRecord(
                id = "1-1", wallMs = 1_699_000_000_000L, vehicleLabel = "Fiat Palio Fire 1.0 16V 2001",
                codesBefore = listOf("P0301"), codesAfter = emptyList(), sensors = emptyMap(), freezeFrame = null,
                readinessText = null, symptoms = "Falha em marcha lenta", repairs = "Vela trocada",
                clearOutcome = "CLEARED", notes = "",
            ),
        )
        val text = MuseReport.build(
            input().copy(
                technicalScan = technicalScan(1_700_000_000_000L, listOf("P0301")),
                previousDiagnoses = previous,
                codeDescriptions = mapOf("P0301" to "Falha de combustão no cilindro 1"),
                symptoms = "Falha em marcha lenta com motor frio",
                tests = "Vela e bobina do cilindro 1 conferidas",
            ),
            nowMs = 1_700_000_200_000L,
        )
        assertTrue(text.contains("MODO TÉCNICO (DIAGNÓSTICO)"))
        assertTrue(text.contains("DADOS CONFIRMADOS (recebidos do veículo)"))
        assertTrue(text.contains("ISO 9141-2"))
        assertTrue(text.contains("P0301 (confirmado): Falha de combustão no cilindro 1"))
        assertTrue(text.contains("RPM 1200 · água 88 °C"))
        assertTrue(text.contains("1/2 monitores completos"))
        assertTrue(text.contains("Giro do motor"))
        assertTrue(text.contains("Falha em marcha lenta com motor frio"))
        assertTrue(text.contains("Vela e bobina do cilindro 1 conferidas"))
        assertTrue(text.contains("distinga dados confirmados"))
        assertTrue(text.contains("HISTÓRICO (diagnósticos anteriores)"))
        assertTrue(text.contains("Vela trocada"))
        assertFalse(text.contains("mya123"))
        assertFalse(text.contains("null"))
    }

    @Test fun build_withBeforeAfter_comparesCodes() {
        val text = MuseReport.build(
            input().copy(
                beforeAfter = technicalScan(1_700_000_000_000L, listOf("P0301", "P0171")) to
                    technicalScan(1_700_000_100_000L, listOf("P0171")),
            ),
            nowMs = 1_700_000_200_000L,
        )
        assertTrue(text.contains("ANTES / DEPOIS DO REPARO"))
        assertTrue(text.contains("Sumiram na nova leitura: P0301"))
        assertTrue(text.contains("Continuam: P0171"))
        assertTrue(text.contains("Código não detectado na nova leitura é um resultado positivo, mas é preciso verificar o funcionamento do motor e acompanhar se a falha retorna."))
        assertFalse(text.contains("null"))
    }
}
