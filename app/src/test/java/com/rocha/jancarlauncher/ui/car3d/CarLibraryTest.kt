package com.rocha.jancarlauncher.ui.car3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarLibraryTest {
    @Test fun library_hasAtLeastSixCars_withUniqueIds() {
        assertTrue(CarLibrary.cars.size >= 6)
        assertEquals(CarLibrary.cars.size, CarLibrary.cars.map { it.id }.toSet().size)
        assertTrue(CarLibrary.cars.map { it.id }.containsAll(listOf("palio", "fox", "gol", "uno", "celta", "onix")))
    }

    @Test fun library_carsHaveNameYearAssetsAndDefaultPaint() {
        for (car in CarLibrary.cars) {
            assertTrue(car.name.isNotBlank())
            assertTrue(car.year.toIntOrNull() in 2000..2026)
            assertTrue(car.photoAsset.startsWith("car/") && car.photoAsset.endsWith(".png"))
            assertTrue(car.maskAsset.startsWith("car/") && car.maskAsset.endsWith(".png"))
            assertNotNull(car.defaultPaint)
        }
    }

    @Test fun current_defaultsToPalio() {
        assertEquals("palio", CarLibrary.current(null).id)
        assertEquals("palio", CarLibrary.current("um-carro-qualquer").id)
        assertEquals("gol", CarLibrary.current("gol").id)
        assertNull(CarLibrary.byId("um-carro-qualquer"))
        assertEquals("fox", CarLibrary.byId("fox")?.id)
    }
}
