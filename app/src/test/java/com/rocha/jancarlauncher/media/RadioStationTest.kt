package com.rocha.jancarlauncher.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioStationTest {
    @Test fun json_roundTrip() {
        val station = RadioStation("custom-1", "Minha Rádio", "https://exemplo.com/stream.mp3")
        val back = RadioStation.fromJson(station.toJson())
        assertEquals(station, back)
    }

    @Test fun json_invalid_returnsNullOrEmpty() {
        assertNull(RadioStation.fromJson("não é json"))
        assertNull(RadioStation.fromJson("""{"id":"x"}"""))
        assertEquals(emptyList<RadioStation>(), RadioStation.listFromJson("não é json"))
        assertEquals(emptyList<RadioStation>(), RadioStation.listFromJson("[]"))
    }

    @Test fun listJson_roundTrip_skipsBadItems() {
        val stations = listOf(
            RadioStation("a", "A", "https://a.com/s"),
            RadioStation("b", "B", "https://b.com/s"),
        )
        assertEquals(stations, RadioStation.listFromJson(RadioStation.listToJson(stations)))
    }

    @Test fun defaultStations_allBuiltinHttps_uniqueIds() {
        val defaults = RadioStation.DEFAULT_STATIONS
        assertTrue(defaults.isNotEmpty())
        assertTrue(defaults.all { it.builtin })
        assertTrue(defaults.all { it.url.startsWith("https://") })
        assertEquals(defaults.size, defaults.map { it.id }.distinct().size)
        assertEquals(defaults.size, defaults.map { it.name }.distinct().size)
    }
}
