package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiagnosisRecordTest {
    private fun scan(t: Long) = TechnicalScan(
        wallMs = t,
        protocol = "ISO 9141-2",
        mil = MilStatus(true, 2),
        confirmed = listOf("P0301"),
        pending = listOf("P0171"),
        permanent = listOf("P0420"),
        freezeFrame = "RPM 1200 · água 88 °C",
        readiness = Readiness(true, 2, listOf(Monitor("Catalisador", true, true), Monitor("Evap", true, false))),
        sensors = mapOf(0x0C to 1200f, 0x05 to 88f),
    )

    @Test fun roundTrip_keepsEverything() {
        val r = fromTechnicalScan(
            vehicleLabel = "Fiat Palio Fire 1.0 16V 2001",
            scan = scan(1_700_000_000_000L),
            symptoms = "Falha em marcha lenta com motor frio",
            repairs = "Vela do cilindro 1 trocada",
            clearOutcome = ClearOutcome.CLEARED,
            after = scan(1_700_000_100_000L).copy(confirmed = emptyList(), pending = emptyList(), permanent = emptyList()),
            notes = "Acompanhar se a falha retorna",
        )
        val back = DiagnosisRecord.fromJson(r.toJson())
        assertEquals(r, back)
        assertEquals(listOf("P0301", "P0171", "P0420"), back.codesBefore)
        assertEquals(emptyList<String>(), back.codesAfter)
        assertEquals("CLEARED", back.clearOutcome)
        assertEquals(mapOf(0x0C to 1200f, 0x05 to 88f), back.sensors)
    }

    @Test fun roundTrip_withoutAfter_keepsNulls() {
        val r = fromTechnicalScan("Fiat Palio Fire 1.0 16V 2001", scan(5L), symptoms = "", repairs = "")
        val back = DiagnosisRecord.fromJson(r.toJson())
        assertNull(back.codesAfter)
        assertNull(back.clearOutcome)
        assertEquals("Luz de injeção acesa (2 código(s)); 1/2 monitores completos; incompletos: Evap", back.readinessText)
    }

    @Test fun fromTechnicalScan_idStartsWithWallMs() {
        val r = fromTechnicalScan("Palio", scan(42L), symptoms = "", repairs = "")
        assertEquals(true, r.id.startsWith("42-"))
        assertEquals(42L, r.wallMs)
    }
}
