package com.rocha.jancarlauncher.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoadLimitTest {
    @Test fun ctbForHighway_mapsOsmTypesToCtb() {
        // CTB art. 61, § 1º (automóvel): rodovia de pista dupla 110, pista simples 100, arterial 60, coletora 40,
        // local 30, estrada 60.
        assertEquals(110, RoadLimit.ctbForHighway("motorway"))
        assertEquals(100, RoadLimit.ctbForHighway("trunk"))
        assertEquals(60, RoadLimit.ctbForHighway("primary"))
        assertEquals(40, RoadLimit.ctbForHighway("secondary"))
        assertEquals(40, RoadLimit.ctbForHighway("tertiary"))
        assertEquals(30, RoadLimit.ctbForHighway("residential"))
        assertEquals(30, RoadLimit.ctbForHighway("unclassified"))
        assertEquals(30, RoadLimit.ctbForHighway("living_street"))
        assertEquals(60, RoadLimit.ctbForHighway("track"))
        assertNull(RoadLimit.ctbForHighway(null))
        assertNull(RoadLimit.ctbForHighway("footway"))
    }

    @Test fun parseMaxspeed_formats() {
        assertEquals(80, RoadLimit.parseMaxspeed("80"))
        assertEquals(80, RoadLimit.parseMaxspeed("80 km/h"))
        assertEquals(80, RoadLimit.parseMaxspeed("50 mph")) // 50 mph ≈ 80 km/h
        assertEquals(110, RoadLimit.parseMaxspeed("110"))
        assertNull(RoadLimit.parseMaxspeed("RO:urban")) // limite por zona, sem número
        assertNull(RoadLimit.parseMaxspeed(null))
        assertNull(RoadLimit.parseMaxspeed(""))
        assertNull(RoadLimit.parseMaxspeed("walk"))
        assertNull(RoadLimit.parseMaxspeed("500")) // fora da faixa
    }

    @Test fun effective_priority_signThenRoadTypeThenConfigured() {
        // 1) placa/mapa; 2) tipo da via (CTB); 3) configurado.
        assertEquals(EffectiveLimit(80, LimitSource.Sign), RoadLimit.effective(80, "primary", 60))
        assertEquals(EffectiveLimit(60, LimitSource.RoadType), RoadLimit.effective(null, "primary", 80))
        assertEquals(EffectiveLimit(80, LimitSource.Configured), RoadLimit.effective(null, null, 80))
        assertEquals(EffectiveLimit(80, LimitSource.Configured), RoadLimit.effective(null, "footway", 80))
        assertNull(RoadLimit.effective(null, null, null))
    }

    @Test fun sourceLabel_names() {
        assertEquals("placa/mapa", RoadLimit.sourceLabel(LimitSource.Sign))
        assertEquals("tipo da via (CTB)", RoadLimit.sourceLabel(LimitSource.RoadType))
        assertEquals("configurado", RoadLimit.sourceLabel(LimitSource.Configured))
    }
}
