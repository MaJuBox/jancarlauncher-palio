package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Test

class SensorChecklistTest {
    private fun mark(rows: List<SensorRow>, label: String) = rows.first { it.label == label }.mark

    @Test fun rows_notConnected_everythingUnknown() {
        val rows = SensorChecklist.rows(emptySet(), connected = false, batteryV = null)
        assertEquals(true, rows.isNotEmpty())
        assertEquals(true, rows.all { it.mark == Mark.Unknown })
    }

    @Test fun rows_connectedWithMaf_marksSpeedRpmCoolantByPid() {
        val supported = setOf(0x0C, 0x0D, 0x10, 0x05)
        val rows = SensorChecklist.rows(supported, connected = true, batteryV = 14.1f)
        assertEquals(Mark.Yes, mark(rows, "Giro"))
        assertEquals(Mark.Yes, mark(rows, "Velocidade"))
        assertEquals(Mark.Yes, mark(rows, "Ar admitido (MAF)"))
        assertEquals(Mark.Yes, mark(rows, "Temperatura da água"))
        assertEquals(Mark.No, mark(rows, "Etanol (%)"))
        assertEquals(Mark.Yes, mark(rows, "Tensão da bateria"))
        assertEquals(Mark.No, mark(SensorChecklist.rows(supported, true, null), "Tensão da bateria"))
    }

    @Test fun consumptionSummary_mafWins() {
        assertEquals("Consumo: pelo MAF", SensorChecklist.consumptionSummary(setOf(0x10, 0x0B, 0x0F, 0x0C), true))
        assertEquals("Consumo: pelo coletor", SensorChecklist.consumptionSummary(setOf(0x0B, 0x0F, 0x0C), true))
        assertEquals("Consumo: indisponível", SensorChecklist.consumptionSummary(setOf(0x0B, 0x0F), true))
        assertEquals("Consumo: —", SensorChecklist.consumptionSummary(emptySet(), false))
    }
}
