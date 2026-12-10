package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Test

class ObdLogLinesTest {
    @Test fun recent_keepsOnlyObdTagAndLastN() {
        val lines = listOf("08:00:01 obd: conectado em X", "08:00:02 can: algo") +
            (3..12).map { "08:00:%02d obd: evento $it".format(it) }
        val out = ObdLogLines.recent(lines, 8)
        assertEquals(8, out.size)
        assertEquals("08:00:05 obd: evento 5", out.first())
        assertEquals("08:00:12 obd: evento 12", out.last())
    }

    @Test fun recent_noObdLines_isEmpty() {
        assertEquals(emptyList<String>(), ObdLogLines.recent(listOf("08:00:02 can: algo")))
    }
}
