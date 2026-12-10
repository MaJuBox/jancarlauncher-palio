package com.rocha.jancarlauncher.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleCatalogTest {

    /** JSON de exemplo embutido (o JSON real do asset não existe no teste unitário de JVM). */
    private val sampleJson = """
        {
          "_doc": ["documentação ignorada pelo parse"],
          "brands": [
            {
              "id": "fiat", "name": "Fiat",
              "models": [
                {
                  "id": "palio", "name": "Palio", "bodyType": "hatch",
                  "years": [2000, 2001, 2002], "generations": ["G1", "G2"],
                  "versions": ["Fire 1.0 16V", "ELX 1.4"], "engines": ["1.0 16V", "1.4"],
                  "fuels": ["Gasolina", "Flex"],
                  "colors": ["Original", "Vermelho", "Preto"]
                },
                {
                  "id": "toro", "name": "Toro", "bodyType": "pickup",
                  "years": [2016, 2017], "generations": ["1ª geração"],
                  "versions": ["Volcano 2.0 Diesel"], "engines": ["2.0 Multijet Diesel"],
                  "fuels": ["Diesel"], "colors": ["Original", "Branco"]
                }
              ]
            },
            {
              "id": "jeep", "name": "Jeep",
              "models": [
                {
                  "id": "renegade", "name": "Renegade", "bodyType": "suv",
                  "years": [2015], "generations": ["1ª geração"],
                  "versions": ["Sport 1.8"], "engines": ["1.8 E.torQ"],
                  "fuels": ["Flex"], "colors": ["Original"]
                }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test fun parseCatalog_parsesBrandsAndModels() {
        val brands = VehicleCatalog.parseCatalog(sampleJson)
        assertEquals(2, brands.size)
        val fiat = brands[0]
        assertEquals("fiat", fiat.id)
        assertEquals("Fiat", fiat.name)
        assertEquals(2, fiat.models.size)

        val palio = fiat.models[0]
        assertEquals("palio", palio.id)
        assertEquals("Palio", palio.name)
        assertEquals(BodyType.HATCH, palio.bodyType)
        assertEquals(listOf(2000, 2001, 2002), palio.years)
        assertEquals(listOf("G1", "G2"), palio.generations)
        assertEquals(listOf("Fire 1.0 16V", "ELX 1.4"), palio.versions)
        assertEquals(listOf("1.0 16V", "1.4"), palio.engines)
        assertEquals(listOf("Gasolina", "Flex"), palio.fuels)
        assertEquals(listOf("Original", "Vermelho", "Preto"), palio.colors)

        assertEquals(BodyType.PICKUP, fiat.models[1].bodyType)
        assertEquals(BodyType.SUV, brands[1].models[0].bodyType)
    }

    @Test fun parseCatalog_invalidJson_returnsEmptyList() {
        assertTrue(VehicleCatalog.parseCatalog("").isEmpty())
        assertTrue(VehicleCatalog.parseCatalog("não é json").isEmpty())
        assertTrue(VehicleCatalog.parseCatalog("{}").isEmpty())
        assertTrue(VehicleCatalog.parseCatalog("""{"brands": []}""").isEmpty())
    }

    @Test fun parseCatalog_skipsBrokenBrandOrModel_keepsTheRest() {
        val json = """
            {"brands": [
              {"id": "fiat", "name": "Fiat", "models": [
                {"id": "palio", "name": "Palio", "bodyType": "hatch",
                 "years": [2001], "generations": ["G2"], "versions": ["Fire 1.0 16V"],
                 "engines": ["1.0 16V"], "fuels": ["Flex"], "colors": ["Original"]},
                {"id": "", "name": "Sem id", "bodyType": "hatch",
                 "years": [], "generations": [], "versions": [], "engines": [], "fuels": [], "colors": []}
              ]},
              {"id": "", "name": "Sem id", "models": []}
            ]}
        """.trimIndent()
        val brands = VehicleCatalog.parseCatalog(json)
        assertEquals(1, brands.size)
        assertEquals(1, brands[0].models.size)
        assertEquals("palio", brands[0].models[0].id)
    }

    @Test fun parseCatalog_unknownBodyType_defaultsToHatch() {
        val json = """
            {"brands": [{"id": "x", "name": "X", "models": [
              {"id": "y", "name": "Y", "bodyType": "caminhão",
               "years": [2020], "generations": [], "versions": [], "engines": [], "fuels": [], "colors": []}
            ]}]}
        """.trimIndent()
        assertEquals(BodyType.HATCH, VehicleCatalog.parseCatalog(json)[0].models[0].bodyType)
    }

    @Test fun bodyType_fromName() {
        assertEquals(BodyType.HATCH, BodyType.fromName("hatch"))
        assertEquals(BodyType.SEDAN, BodyType.fromName("sedan"))
        assertEquals(BodyType.SUV, BodyType.fromName("SUV"))
        assertEquals(BodyType.PICKUP, BodyType.fromName("pickup"))
        assertEquals(BodyType.PICKUP, BodyType.fromName("picape"))
        assertNull(BodyType.fromName("caminhão"))
        assertNull(BodyType.fromName(null))
        assertNull(BodyType.fromName(""))
    }

    @Test fun defaultVehicle_isPalio2001Prata() {
        val v = VehicleCatalog.defaultVehicle()
        assertEquals("palio-2001", v.id)
        assertEquals("fiat", v.brandId)
        assertEquals("Fiat", v.brandName)
        assertEquals("palio", v.modelId)
        assertEquals("Palio", v.modelName)
        assertEquals(2001, v.year)
        assertEquals("G2", v.generation)
        assertEquals("Fire 1.0 16V", v.version)
        assertEquals("1.0 16V", v.engine)
        assertEquals("Flex", v.fuel)
        assertEquals("Original", v.color)
        assertEquals(BodyType.HATCH, v.bodyType)
        assertEquals("Fiat Palio Fire 1.0 16V · 2001", v.displayName)
    }

    @Test fun savedVehicle_jsonRoundTrip() {
        val original = VehicleCatalog.defaultVehicle()
        val restored = SavedVehicle.fromJson(original.toJson())
        assertEquals(original, restored)
    }

    @Test fun savedVehicle_fromJson_invalid_returnsNull() {
        assertNull(SavedVehicle.fromJson(""))
        assertNull(SavedVehicle.fromJson("não é json"))
        assertNull(SavedVehicle.fromJson("""{"brandId": "fiat"}""")) // sem id/modelId
        assertNull(SavedVehicle.fromJson("""{"id": "x", "modelId": "palio"}""")) // sem brandId
    }

    @Test fun savedVehicle_fromJson_unknownBodyType_defaultsToHatch() {
        val v = SavedVehicle.fromJson(
            VehicleCatalog.defaultVehicle().copy(bodyType = BodyType.SUV).toJson()
                .replace("\"suv\"", "\"caminhão\""),
        )
        assertEquals(BodyType.HATCH, v?.bodyType)
    }

    @Test fun savedVehicle_listJsonRoundTrip() {
        val list = listOf(
            VehicleCatalog.defaultVehicle(),
            VehicleCatalog.defaultVehicle().copy(id = "gol-2012", brandId = "volkswagen", brandName = "Volkswagen", modelId = "gol", modelName = "Gol", year = 2012, generation = "G5", version = "1.0", engine = "1.0 8V", color = "Branco", bodyType = BodyType.HATCH),
        )
        val restored = SavedVehicle.listFromJson(SavedVehicle.listToJson(list))
        assertEquals(list, restored)
        assertTrue(SavedVehicle.listFromJson("").isEmpty())
        assertTrue(SavedVehicle.listFromJson("lixo").isEmpty())
        assertTrue(SavedVehicle.listFromJson("[]").isEmpty())
    }
}
