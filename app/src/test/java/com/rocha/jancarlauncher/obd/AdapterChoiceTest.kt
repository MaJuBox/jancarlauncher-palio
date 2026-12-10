package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdapterChoiceTest {
    private val obdii = Found("OBDII", "AA", true)
    private val vlink = Found("V-LINK", "BB", true)

    @Test fun pick_chosenPresent_winsOverNameMatch() {
        assertEquals(AdapterChoice.Pick.Use(vlink), AdapterChoice.pick("BB", listOf(obdii, vlink)))
    }

    @Test fun pick_chosenNotBonded_isNotPaired_noFallback() {
        assertEquals(
            AdapterChoice.Pick.Missing(ObdProblem.NotPaired),
            AdapterChoice.pick("CC", listOf(obdii)),
        )
    }

    @Test fun pick_noChoice_firstByName() {
        val phone = Found("Celular", "DD", true)
        assertEquals(AdapterChoice.Pick.Use(obdii), AdapterChoice.pick(null, listOf(phone, obdii, vlink)))
        assertEquals(
            AdapterChoice.Pick.Missing(ObdProblem.NoAdapterChosen),
            AdapterChoice.pick(null, listOf(phone)),
        )
    }

    @Test fun looksObd_nullName_isFalse() {
        assertFalse(Found(null, "EE", false).looksObd)
        assertEquals("EE", Found(null, "EE", false).title)
    }

    @Test fun looksObd_vlink_isTrue() {
        assertTrue(vlink.looksObd)
    }

    @Test fun order_chosenFirst_thenLooksObd_thenBonded_thenName() {
        val chosen = Found("Fone", "F1", true)
        val unnamedBonded = Found(null, "U1", true)
        val newObd = Found("ELM327", "N1", false)
        val other = Found("TV", "T1", false)
        val ordered = AdapterChoice.order(listOf(other, unnamedBonded, newObd, vlink, chosen), "F1")
        assertEquals(listOf(chosen, vlink, newObd, unnamedBonded, other), ordered)
    }

    @Test fun canSearch_speedRules() {
        assertTrue(AdapterChoice.canSearch(null))
        assertTrue(AdapterChoice.canSearch(0f))
        assertTrue(AdapterChoice.canSearch(3f))
        assertFalse(AdapterChoice.canSearch(4f))
    }
}
