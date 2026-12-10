package com.rocha.jancarlauncher.ui.dash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedAreaTest {
    @Test fun roomy_keepsFullSizeAndGearBelow() {
        val a = SpeedArea.of(areaDp = 284f, cards = false)
        assertEquals(156, a.speedSp)
        assertFalse(a.gearBeside)
    }

    @Test fun grande_noStrip_keepsFullSize() {
        // Grande sem faixa: ~227 dp; 156 sp + 64 dp da marcha = 220 cabem (a regra antiga encolhia para ~138 sp).
        assertEquals(156, SpeedArea.of(areaDp = 227f, cards = false).speedSp)
    }

    @Test fun cards_reserveTheCardMargin() {
        assertEquals(143, SpeedArea.of(areaDp = 227f, cards = true).speedSp)
    }

    @Test fun extraWithStrip_putsKmhAndGearBesideTheNumber() {
        // Extra com faixa de aviso/SHIFT: ~73 dp. km/h e marcha ao lado do número, nunca sob a faixa.
        val a = SpeedArea.of(areaDp = 73f, cards = false)
        assertTrue(a.gearBeside)
        assertEquals(65, a.speedSp)
    }

    @Test fun cards_besideAlsoReservesTheCardMargin() {
        // Extra em cartões (tema claro de Tocando e Carro): sem descontar a margem, o número era cortado pelo cartão.
        val a = SpeedArea.of(areaDp = 100f, cards = true)
        assertTrue(a.gearBeside)
        assertEquals(72, a.speedSp)
    }

    @Test fun neverBelowTheFloor() {
        assertEquals(56, SpeedArea.of(areaDp = 20f, cards = false).speedSp)
    }
}
