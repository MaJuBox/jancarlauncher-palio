package com.rocha.jancarlauncher.ui.home

import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.ui.theme.ScreenStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePresetTest {
    @Test fun sixPresets_oneHomeEach() {
        assertEquals(6, ThemePreset.entries.size)
        assertEquals(HomeLayout.entries.toSet(), ThemePreset.entries.map { it.layout }.toSet())
        assertEquals(6,ThemePreset.entries.map { it.layout }.distinct().size)
    }

    @Test fun of_returnsThePresetOfThatHome() {
        for (l in HomeLayout.entries) assertEquals(l, ThemePreset.of(l).layout)
    }

    @Test fun styleMap_hasAllSixKeys_andRoundTrips() {
        for (p in ThemePreset.entries) {
            val m = p.styleMap()
            assertEquals(SettingsStore.STYLE_KEYS.toSet(), m.keys)
            assertEquals(p.styles, ScreenStyles.fromPrefs(m))
        }
    }

    @Test fun tableFromDesign() {
        assertEquals(ScreenStyles.Set(), ThemePreset.of(HomeLayout.Atual).styles)
        assertEquals(
            ScreenStyles.Set(
                ScreenStyles.Welcome.Topo, ScreenStyles.Drawer.Grade, ScreenStyles.Alert.Cartao,
                ScreenStyles.Shift.Barra, ScreenStyles.Empty.Unico, ScreenStyles.LightDash.Cartoes,
            ),
            ThemePreset.of(HomeLayout.Carro).styles,
        )
    }

    @Test fun smallDrawer_onlyInAandB() {
        val atual = ThemePreset.entries.filter { it.styles.drawer == ScreenStyles.Drawer.Atual }.map { it.layout }
        assertEquals(setOf(HomeLayout.Atual, HomeLayout.Dock), atual.toSet())
        assertTrue(atual.size == 2)
    }
}
