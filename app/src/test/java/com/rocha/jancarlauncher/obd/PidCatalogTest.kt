package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PidCatalogTest {
    private fun value(pid: Int, vararg bytes: Int) = PidCatalog.find(pid)!!.decode(bytes)

    @Test fun decodes_rpm_coolant_throttle() {
        assertEquals(1726f, value(0x0C, 0x1A, 0xF8)!!, 0.01f)
        assertEquals(83f, value(0x05, 0x7B)!!, 0.01f)
        assertEquals(100f, value(0x11, 0xFF)!!, 0.01f)
    }

    @Test fun decodes_fuelTrim_centeredAt128() {
        assertEquals(0f, value(0x06, 0x80)!!, 0.01f)
        assertEquals(12.5f, value(0x06, 0x90)!!, 0.01f)
        assertEquals(-100f, value(0x07, 0x00)!!, 0.01f)
    }

    @Test fun decodes_moduleVoltage_catalystTemp_o2_lambda() {
        assertEquals(14.41f, value(0x42, 0x38, 0x4A)!!, 0.001f)
        assertEquals(260f, value(0x3C, 0x0B, 0xB8)!!, 0.01f)
        assertEquals(0.45f, value(0x14, 0x5A, 0xFF)!!, 0.001f)
        assertEquals(1.0f, value(0x44, 0x80, 0x00)!!, 0.001f)
    }

    @Test fun decodes_timingAdvance_negativeAllowed() {
        assertEquals(-64f, value(0x0E, 0x00)!!, 0.01f)
        assertEquals(10f, value(0x0E, 0x94)!!, 0.01f)
    }

    @Test fun catalog_isConsistent() {
        val all = PidCatalog.all
        assertTrue(all.size >= 35)
        assertEquals(all.size, all.map { it.pid }.distinct().size)
        for (p in all) {
            assertTrue("nome vazio em %02X".format(p.pid), p.name.isNotBlank())
            assertTrue(p.bytes in 1..2)
            assertNotNull("decode quebrou em %02X".format(p.pid), p.decode(IntArray(p.bytes)))
        }
    }

    @Test fun shortResponse_decodesToNull() {
        assertNull(PidCatalog.find(0x0C)!!.decode(intArrayOf(0x1A)))
    }

    @Test fun format_usesCommaAndDecimals() {
        assertEquals("1726", PidCatalog.find(0x0C)!!.format(1726f))
        assertEquals("14,4", PidCatalog.find(0x42)!!.format(14.41f))
        assertEquals("—", PidCatalog.find(0x42)!!.format(null))
    }

    @Test fun split_separatesReadableFromListOnly() {
        val (known, other) = PidCatalog.split(setOf(0x01, 0x03, 0x05, 0x0C, 0x13, 0x20, 0x7F))
        assertEquals(listOf(0x05, 0x0C), known.map { it.pid })
        // 01, 03 e 13 existem mas não têm leitura numérica; 20 é só a lista de PIDs; 7F não é padrão conhecido.
        assertEquals(listOf(0x01, 0x03, 0x13, 0x7F), other)
    }
}
