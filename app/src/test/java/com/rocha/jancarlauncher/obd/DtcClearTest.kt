package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcClearTest {
    @Test fun accepted_44() {
        assertTrue(DtcClear.parseClearResponse("44"))
        assertTrue(DtcClear.parseClearResponse("44\r>")) // prompt do ELM no fim
        assertTrue(DtcClear.parseClearResponse(" 44 "))
    }

    @Test fun refused_questionMark() {
        assertFalse(DtcClear.parseClearResponse("?"))
    }

    @Test fun refused_empty() {
        assertFalse(DtcClear.parseClearResponse(""))
        assertFalse(DtcClear.parseClearResponse("   "))
    }

    @Test fun refused_errors() {
        assertFalse(DtcClear.parseClearResponse("NO DATA"))
        assertFalse(DtcClear.parseClearResponse("ERROR"))
        assertFalse(DtcClear.parseClearResponse("UNABLE TO CONNECT"))
        assertFalse(DtcClear.parseClearResponse("STOPPED"))
    }

    @Test fun refused_otherMode() {
        // Resposta de outro modo (ex.: 43 = modo 03) não é aceitação da limpeza.
        assertFalse(DtcClear.parseClearResponse("430133"))
        assertFalse(DtcClear.parseClearResponse("410C1AF8"))
    }
}
