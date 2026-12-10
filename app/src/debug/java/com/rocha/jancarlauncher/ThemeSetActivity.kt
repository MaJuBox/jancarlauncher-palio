package com.rocha.jancarlauncher

import android.app.Activity
import android.os.Bundle
import com.rocha.jancarlauncher.ui.home.HomeLayout
import com.rocha.jancarlauncher.ui.home.ThemePreset
import kotlinx.coroutines.runBlocking

/**
 * Só debug: troca o tema sem abrir a galeria (para fotografar os 6 pacotes).
 * `adb shell am start -n com.rocha.jancarlauncher/.ThemeSetActivity --es preset Grade` (nome do HomeLayout: aplica o
 * pacote inteiro, Home + variações). `--es layout Grade` troca só o Home; `--es style drawer=Grade` só uma variação
 * (chaves: welcome, drawer, alert, shift, empty, light_dash). `--es size Normal|Grande|Extra` troca o Tamanho da interface.
 */
class ThemeSetActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = (application as JancarApp).settings
        runBlocking {
            intent.getStringExtra("preset")?.let {
                val p = ThemePreset.of(HomeLayout.fromName(it))
                settings.applyPreset(p.layout.name, p.styleMap())
            }
            intent.getStringExtra("size")?.let { settings.setUiSize(it) }
            intent.getStringExtra("layout")?.let { settings.setHomeLayout(HomeLayout.fromName(it).name) }
            intent.getStringExtra("style")?.split("=", limit = 2)?.takeIf { it.size == 2 }?.let { (k, v) -> settings.setScreenStyle(k, v) }
        }
        finish()
    }
}
