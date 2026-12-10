package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElmProtocolTest {
    @Test fun parse_mode01() {
        assertEquals(intArrayOf(0x1A, 0xF8).toList(), ElmProtocol.parse("410C1AF8", 0x0C, 2)?.toList())
        assertNull(ElmProtocol.parse("NODATA", 0x0C, 2))
        assertNull(ElmProtocol.parse("410C1A", 0x0C, 2)) // curto
    }

    @Test fun parseMode_freezeFrame() {
        // Modo 02, PID 05: "42 05 5A" → água a 50 °C (0x5A − 40).
        val d = ElmProtocol.parseMode("42055A", mode = 2, pid = 0x05, bytes = 1)
        assertEquals(listOf(0x5A), d?.toList())
        // Modo 02, PID 02 = o DTC que disparou o freeze frame.
        val dtc = ElmProtocol.parseMode("42020133", mode = 2, pid = 0x02, bytes = 2)
        assertEquals(listOf(0x01, 0x33), dtc?.toList())
        assertEquals("P0133", Dtc.code(0x01, 0x33))
        assertNull(ElmProtocol.parseMode("41055A", mode = 2, pid = 0x05, bytes = 1)) // marcador do modo 01 não vale
    }

    @Test fun parseVin_singleLine() {
        // "9BWZZZ377VT004251" (VW) em ASCII hex, numa linha só (KWP/ISO 9141).
        val vin = "9BWZZZ377VT004251".toByteArray().joinToString("") { "%02X".format(it) }
        assertEquals("9BWZZZ377VT004251", ElmProtocol.parseVin("490201$vin"))
        assertNull(ElmProtocol.parseVin("NODATA"))
        assertNull(ElmProtocol.parseVin("4902014142")) // curto demais
    }

    @Test fun parseVin_canMultiFrame() {
        // CAN multiquadro: "0:..." / "1:..." com o VIN dividido; o "490201" está no 1º quadro.
        val hex = "9BWZZZ377VT004251".toByteArray().joinToString("") { "%02X".format(it) }
        val payload = "490201$hex"
        val raw = "0:${payload.take(14)}\r1:${payload.drop(14)}"
        assertEquals("9BWZZZ377VT004251", ElmProtocol.parseVin(raw))
    }

    @Test fun parseVin_rejectsInvalidChars() {
        // "I", "O" e "Q" não existem em VIN.
        val vin = "9BWZZZ377VTO04251".toByteArray().joinToString("") { "%02X".format(it) }
        assertNull(ElmProtocol.parseVin("490201$vin"))
    }

    @Test fun freezeFrameText_withValues() {
        val text = ElmProtocol.freezeFrameText("P0133", mapOf(0x05 to 50f, 0x0C to 2500f))
        assertTrue(text.contains("P0133"))
        assertTrue(text.contains("Temperatura da água"))
        assertTrue(text.contains("Giro do motor"))
    }

    @Test fun freezeFrameText_empty() {
        assertTrue(ElmProtocol.freezeFrameText(null, emptyMap()).contains("sem valores guardados"))
    }
}
