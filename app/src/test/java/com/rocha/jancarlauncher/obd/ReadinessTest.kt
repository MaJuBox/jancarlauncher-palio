package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessTest {
    /** Exemplo do datasheet do ELM327: `41 01 81 07 65 04` — luz acesa, 1 código, gasolina. */
    @Test fun parse_datasheetExample() {
        val r = ReadinessParser.parse(intArrayOf(0x81, 0x07, 0x65, 0x04))!!
        assertTrue(r.milOn)
        assertEquals(1, r.dtcCount)
        assertEquals(11, r.monitors.size)
        val byName = r.monitors.associateBy { it.name }
        // Byte B = 07: os 3 comuns suportados e completos (bits 4–6 zerados = completo).
        assertTrue(byName.getValue("Falha de combustão").let { it.supported && it.complete })
        assertTrue(byName.getValue("Sistema de combustível").let { it.supported && it.complete })
        assertTrue(byName.getValue("Componentes").let { it.supported && it.complete })
        // Byte C = 65 (0110 0101): catalisador, evaporativo, sensor de oxigênio e aquecedor suportados.
        assertTrue(byName.getValue("Catalisador").let { it.supported && it.complete })
        assertFalse(byName.getValue("Catalisador aquecido").supported)
        // Byte D = 04: só o evaporativo incompleto.
        assertTrue(byName.getValue("Evaporativo").let { it.supported && !it.complete })
        assertFalse(byName.getValue("Ar secundário").supported)
        assertFalse(byName.getValue("Ar-condicionado").supported)
        assertTrue(byName.getValue("Sensor de oxigênio").let { it.supported && it.complete })
        assertTrue(byName.getValue("Aquecedor do sensor de oxigênio").let { it.supported && it.complete })
        assertFalse(byName.getValue("EGR").supported)
    }

    @Test fun parse_allZero() {
        val r = ReadinessParser.parse(intArrayOf(0x00, 0x00, 0x00, 0x00))!!
        assertFalse(r.milOn)
        assertEquals(0, r.dtcCount)
        assertTrue(r.monitors.all { !it.supported })
    }

    @Test fun parse_milCount() {
        // A = 0x83: luz acesa, 3 códigos confirmados.
        val r = ReadinessParser.parse(intArrayOf(0x83, 0x00, 0x00, 0x00))!!
        assertTrue(r.milOn)
        assertEquals(3, r.dtcCount)
    }

    @Test fun parse_incompleteCommon() {
        // B = 0x77: os 3 comuns suportados (bits 0–2) e os 3 incompletos (bits 4–6).
        val r = ReadinessParser.parse(intArrayOf(0x00, 0x77, 0x00, 0x00))!!
        assertTrue(r.monitors.take(3).all { it.supported && !it.complete })
    }

    @Test fun parse_diesel_onlyCommonMonitors() {
        // B = 0x0F: bit 3 = diesel; os bytes C e D passam a ser monitores de diesel — não entram na lista.
        val r = ReadinessParser.parse(intArrayOf(0x00, 0x0F, 0xFF, 0xFF))!!
        assertEquals(3, r.monitors.size)
        assertEquals(listOf("Falha de combustão", "Sistema de combustível", "Componentes"), r.monitors.map { it.name })
    }

    @Test fun parse_short_returnsNull() {
        assertNull(ReadinessParser.parse(intArrayOf(0x81, 0x07, 0x65)))
        assertNull(ReadinessParser.parse(intArrayOf()))
    }

    @Test fun parseRaw_withSpaces() {
        val r = ReadinessParser.parseRaw("41 01 81 07 65 04")!!
        assertTrue(r.milOn)
        assertEquals(1, r.dtcCount)
        assertEquals("Evaporativo", r.monitors.first { it.supported && !it.complete }.name)
    }

    @Test fun parseRaw_noData_returnsNull() {
        assertNull(ReadinessParser.parseRaw("NO DATA"))
        assertNull(ReadinessParser.parseRaw("?"))
        assertNull(ReadinessParser.parseRaw("410181")) // curto: faltam bytes
    }
}
