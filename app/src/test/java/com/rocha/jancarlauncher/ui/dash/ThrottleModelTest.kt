package com.rocha.jancarlauncher.ui.dash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ThrottleModelTest {
    @Test fun normalize_restAt15_mapsTo0and100() {
        assertEquals(0f, ThrottleModel.normalize(15f, 15f)!!, 0.01f)
        assertEquals(100f, ThrottleModel.normalize(100f, 15f)!!, 0.01f)
        assertEquals(50f, ThrottleModel.normalize(57.5f, 15f)!!, 0.01f)
    }

    @Test fun normalize_nullOrWildValues_clamped() {
        assertNull(ThrottleModel.normalize(null, 15f))
        assertEquals(100f, ThrottleModel.normalize(120f, 15f)!!, 0.01f)
        assertEquals(0f, ThrottleModel.normalize(5f, 15f)!!, 0.01f)
        assertEquals(40f, ThrottleModel.normalize(40f, null)!!, 0.01f)
    }

    @Test fun rest_learnsMinimumUpTo25() {
        assertNull(RestLearner().update(30f))
        val r = RestLearner()
        r.update(30f); r.update(16f); r.update(15f)
        assertEquals(15f, r.update(18f)!!, 0f)
        assertNull(RestLearner().update(40f))
    }

    @Test fun history_dropsOlderThanWindow() {
        val h = ThrottleHistory(windowMs = 30_000)
        h.add(0, 10f); h.add(20_000, 50f); h.add(40_000, 80f)
        val p = h.points(40_000)
        assertEquals(2, p.size)
        assertEquals(1f, p.last().first, 0.001f)
        assertEquals(80f, p.last().second!!, 0f)
        assertEquals((20_000f - 10_000f) / 30_000f, p.first().first, 0.001f)
    }

    @Test fun history_nullSampleLeavesGap() {
        val h = ThrottleHistory()
        h.add(1_000, 10f); h.add(1_250, null); h.add(1_500, 20f)
        val p = h.points(1_500)
        assertEquals(3, p.size)
        assertNull(p[1].second)
        assertNotNull(p[0].second)
    }

    @Test fun history_capsPointCount() {
        val h = ThrottleHistory(windowMs = 1_000_000, maxPoints = 120)
        for (i in 0 until 500) h.add(i * 250L, i % 100f)
        assertEquals(120, h.points(500 * 250L).size)
    }
}
