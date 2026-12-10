package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DiagnosisHistoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun record(t: Long) = DiagnosisRecord(
        id = "$t-1",
        wallMs = t,
        vehicleLabel = "Fiat Palio Fire 1.0 16V 2001",
        codesBefore = listOf("P0301"),
        codesAfter = null,
        sensors = emptyMap(),
        freezeFrame = null,
        readinessText = null,
        symptoms = "",
        repairs = "",
        clearOutcome = null,
        notes = "",
    )

    @Test fun keepsNewest50_newestFirst() {
        val h = DiagnosisHistory(tmp.root)
        for (t in 1L..52L) h.add(record(t))
        val list = h.list()
        assertEquals(50, list.size)
        assertEquals(52L, list.first().wallMs)
        assertEquals(3L, list.last().wallMs)
    }

    @Test fun getAndDelete() {
        val h = DiagnosisHistory(tmp.root)
        h.add(record(1L))
        h.add(record(2L))
        assertEquals(2L, h.get("2-1")?.wallMs)
        assertNull(h.get("não-existe"))
        h.delete("2-1")
        assertEquals(listOf(1L), h.list().map { it.wallMs })
        h.delete("não-existe")
        assertEquals(1, h.list().size)
    }

    @Test fun corruptFile_isEmpty_andNextAddRewrites() {
        File(tmp.root, "diagnoses.json").writeText("{lixo")
        val h = DiagnosisHistory(tmp.root)
        assertEquals(emptyList<DiagnosisRecord>(), h.list())
        h.add(record(1L))
        assertEquals(1, h.list().size)
    }
}
