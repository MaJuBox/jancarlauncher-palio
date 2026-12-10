package com.rocha.jancarlauncher.obd

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TripStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun rec(t: Long) = TripRecord(t, t + 1_000, 600.0, 10.0, 0.8, 0.2, 90f)

    @Test fun keepsNewest20_newestFirst_andRoundTrips() {
        val s = TripStore(tmp.root)
        for (t in 1L..22L) s.add(rec(t))
        val list = TripStore(tmp.root).list()
        assertEquals(20, list.size)
        assertEquals(22L, list.first().startWallMs)
        assertEquals(rec(22L), list.first())
    }

    @Test fun roundTripsNewFields() {
        val full = rec(5L).copy(
            stoppedS = 120.0, rpmSum = 250_000.0, rpmS = 100.0, maxCoolantC = 92f, minBatteryV = 12.8f,
            bestKml = 18.2, worstKml = 7.9, recentKmPerLiter = 14.0,
        )
        TripStore(tmp.root).add(full)
        // O km/L recente é só da viagem ao vivo: não é gravado.
        assertEquals(full.copy(recentKmPerLiter = null), TripStore(tmp.root).list().first())
    }

    @Test fun oldFileWithoutNewFields_stillLoads() {
        java.io.File(tmp.root, "trips.json").writeText(
            """[{"s":1,"e":2,"m":600.0,"km":10.0,"l":0.8,"el":0.2,"max":90.0}]""",
        )
        val r = TripStore(tmp.root).list().single()
        assertEquals(rec(1L).copy(endWallMs = 2L), r)
        assertEquals(600.0, r.driveS, 1e-9)
    }
}
