package com.rocha.jancarlauncher.ui.obd

import org.junit.Assert.assertEquals
import org.junit.Test

class ObdTabTest {
    @Test fun fourTabs_inOrder() {
        assertEquals(listOf("CONEXÃO", "SENSORES", "VIAGENS", "FALHAS"), ObdTab.entries.map { it.label })
        assertEquals(ObdTab.Conexao, ObdTab.entries.first())
    }
}
