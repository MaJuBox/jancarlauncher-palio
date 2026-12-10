package com.rocha.jancarlauncher.ui.car3d

import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.Trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PalioClusterTest {
    @Test fun sweep_isSymmetric_likeTheRealCluster() {
        assertEquals(-125f, PalioCluster.angle(0f, 0f, 8f), 0.001f)
        assertEquals(0f, PalioCluster.angle(4f, 0f, 8f), 0.001f) // 4 no topo
        assertEquals(0f, PalioCluster.angle(100f, 0f, 200f), 0.001f) // 100 no topo
        assertEquals(125f, PalioCluster.angle(260f, 0f, 200f), 0.001f) // passa do fim: para no fim
    }

    @Test fun fuel_isFractionOfThe48LiterTank() {
        assertEquals(0.5f, PalioCluster.fuelFraction(24f)!!, 0.001f)
        assertEquals(1f, PalioCluster.fuelFraction(60f)!!, 0.001f)
        assertNull(PalioCluster.fuelFraction(null))
    }

    @Test fun coolant_scale50to130_noObdNoNeedle() {
        val on = { c: Float? -> ObdClient.Live(ObdClient.Status.Connected, coolantC = c) }
        assertEquals(0.5f, PalioCluster.coolantFraction(on(90f))!!, 0.001f) // 90 no topo, como no painel
        assertEquals(0f, PalioCluster.coolantFraction(on(25f))!!, 0f) // motor frio: encostado no começo
        assertEquals(1f, PalioCluster.coolantFraction(on(140f))!!, 0f)
        assertNull(PalioCluster.coolantFraction(on(null))) // o carro não informa
        assertNull(PalioCluster.coolantFraction(ObdClient.Live(coolantC = 90f))) // OBD desconectado
    }

    @Test fun coolant_isLinear_likeThePalioGauge() {
        // O marcador do Palio é linear: sem a faixa parada no 90 dos painéis VW.
        assertEquals(50f, PalioCluster.clusterCoolantC(30f), 0f) // frio: encostado no começo
        assertEquals(50f, PalioCluster.clusterCoolantC(50f), 0f)
        assertEquals(70f, PalioCluster.clusterCoolantC(70f), 0.001f)
        assertEquals(90f, PalioCluster.clusterCoolantC(90f), 0.001f)
        assertEquals(100f, PalioCluster.clusterCoolantC(100f), 0.001f) // ventoinha ligando: acompanha
        assertEquals(130f, PalioCluster.clusterCoolantC(140f), 0f) // fervendo: fim da escala
        // Nunca anda para trás com a temperatura subindo.
        var last = 0f
        for (c in 20..140) { val v = PalioCluster.clusterCoolantC(c.toFloat()); assertTrue(v >= last); last = v }
    }

    @Test fun coolant_needleFollowsTheRealTemperature() {
        val on = { c: Float -> ObdClient.Live(ObdClient.Status.Connected, coolantC = c) }
        assertEquals(0.625f, PalioCluster.coolantFraction(on(100f))!!, 0.001f) // (100-50)/80
    }

    @Test fun shiftLeds_followTheMode() {
        val daily = com.rocha.jancarlauncher.ui.dash.DashModel.DriveMode.Daily
        val sport = com.rocha.jancarlauncher.ui.dash.DashModel.DriveMode.Sport
        assertEquals(0, PalioCluster.shiftLeds(1400f, daily)) // antes da faixa: aro normal
        assertEquals(4, PalioCluster.shiftLeds(2250f, daily)) // meio da faixa 1500→3000
        assertEquals(8, PalioCluster.shiftLeds(3000f, daily)) // no ponto: todos
        assertEquals(0, PalioCluster.shiftLeds(2300f, sport)) // no BRAVO a faixa começa em 2500
        assertEquals(2, PalioCluster.shiftLeds(3000f, sport)) // faixa 2500→4000
        assertEquals(8, PalioCluster.shiftLeds(4000f, sport)) // torque máximo
        assertEquals(0, PalioCluster.shiftLeds(null, daily))
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 2, 2), (0 until 8).map { PalioCluster.ledZone(it) })
    }

    @Test fun lcd_usesDotAndDashesLikeTheCar() {
        assertEquals("33.0 °C", PalioCluster.lcdTemp(33f))
        assertEquals("--- °C", PalioCluster.lcdTemp(null))
        assertEquals("68201", PalioCluster.lcdKm(68201))
        assertEquals("-----", PalioCluster.lcdKm(null))
        assertEquals("133.2", PalioCluster.lcdTrip(Trip(10.0, 133.2)))
        assertEquals("13.3", PalioCluster.lcdConsumption(Trip(10.0, 133.2)))
        assertEquals("---", PalioCluster.lcdConsumption(Trip()))
    }
}
