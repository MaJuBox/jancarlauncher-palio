package com.rocha.jancarlauncher.ui.car3d

import androidx.compose.ui.graphics.Color
import com.rocha.jancarlauncher.catalog.BodyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Car3dViewTest {
    @Test fun modelAsset_hatch() {
        assertEquals("models/hatch.glb", modelAssetForBodyType("hatch"))
    }

    @Test fun modelAsset_allBodyTypes() {
        assertEquals("models/sedan.glb", modelAssetForBodyType("sedan"))
        assertEquals("models/suv.glb", modelAssetForBodyType("suv"))
        assertEquals("models/pickup.glb", modelAssetForBodyType("pickup"))
    }

    @Test fun modelAsset_unknownOrEmpty_fallsBackToHatch() {
        assertEquals("models/hatch.glb", modelAssetForBodyType("fusca"))
        assertEquals("models/hatch.glb", modelAssetForBodyType(""))
        assertEquals("models/hatch.glb", modelAssetForBodyType("   "))
    }

    @Test fun modelAsset_isCaseInsensitive() {
        assertEquals("models/suv.glb", modelAssetForBodyType("SUV"))
        assertEquals("models/sedan.glb", modelAssetForBodyType("Sedan"))
    }

    @Test fun modelAsset_everyCatalogBodyTypeHasAnAsset() {
        // Todo tipo de carroceria do catalogo resolve para um dos 4 GLBs que existem no APK —
        // nenhum veiculo fica sem 3D (nem preso ao modelo do Palio).
        val known = setOf("models/hatch.glb", "models/sedan.glb", "models/suv.glb", "models/pickup.glb")
        BodyType.entries.forEach { type ->
            assertTrue(type.name, known.contains(modelAssetForBodyType(type.name.lowercase())))
        }
    }

    @Test fun paintToColor_red() {
        assertEquals(Color(0xFFC8141D), paintToColor(CarPaint.Vermelho))
    }

    @Test fun paintToColor_original_isSilver() {
        assertEquals(DEFAULT_SILVER, paintToColor(CarPaint.Original))
    }

    @Test fun paintForArgb_roundTrip() {
        CarPaint.entries.filter { it.swatch != null }.forEach {
            assertEquals(it, paintForArgb(it.swatch!!))
        }
        assertEquals(CarPaint.Original, paintForArgb(0xFF123456L))
    }

    @Test fun panelCamera_allBodyTypes_fitFrame() {
        // A camera do Painel fica na frente-direita e acima do alvo, a uma
        // distancia calculada para o modelo inteiro caber no visor 372x210
        // (a camera antiga ficava em (3, 1.5, 5) sem mirar o alvo e o carro
        // saia cortado ao meio no Painel).
        listOf("hatch", "sedan", "suv", "pickup").forEach { type ->
            val cam = panelCameraForBodyType(type)
            assertTrue("$type: camera na frente (+x)", cam.x > 1.5f)
            assertTrue("$type: camera do lado (+z)", cam.z > 2.5f)
            assertTrue("$type: camera acima do alvo", cam.y > PANEL_TARGET.y)
            val d = kotlin.math.sqrt(
                (cam.x - PANEL_TARGET.x) * (cam.x - PANEL_TARGET.x) +
                (cam.y - PANEL_TARGET.y) * (cam.y - PANEL_TARGET.y) +
                (cam.z - PANEL_TARGET.z) * (cam.z - PANEL_TARGET.z)
            )
            assertTrue("$type: distancia 3,5..5,0 m (d=$d)", d in 3.5f..5.0f)
        }
        // O carro maior (pickup) fica mais longe que o hatch.
        val hatch = panelCameraForBodyType("hatch")
        val pickup = panelCameraForBodyType("pickup")
        val dist = { p: io.github.sceneview.math.Position ->
            kotlin.math.sqrt(p.x * p.x + (p.y - PANEL_TARGET.y) * (p.y - PANEL_TARGET.y) + p.z * p.z)
        }
        assertTrue(dist(pickup) > dist(hatch))
        // Tipo desconhecido usa a camera do hatch.
        assertEquals(hatch, panelCameraForBodyType("fusca"))
    }

    @Test fun orbitCamera_allBodyTypes_fitFrame() {
        listOf("hatch", "sedan", "suv", "pickup").forEach { type ->
            val cam = orbitCameraForBodyType(type)
            assertTrue("$type: camera na frente (+x)", cam.x > 1.5f)
            assertTrue("$type: camera do lado (+z)", cam.z > 2.5f)
            assertTrue("$type: camera acima do alvo", cam.y > PANEL_TARGET.y)
        }
        assertEquals(orbitCameraForBodyType("hatch"), orbitCameraForBodyType("fusca"))
    }
}
