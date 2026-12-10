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
}
