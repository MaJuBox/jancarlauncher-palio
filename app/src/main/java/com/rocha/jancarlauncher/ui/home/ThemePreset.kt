package com.rocha.jancarlauncher.ui.home

import com.rocha.jancarlauncher.ui.theme.ScreenStyles
import com.rocha.jancarlauncher.ui.theme.ScreenStyles.Alert
import com.rocha.jancarlauncher.ui.theme.ScreenStyles.Drawer
import com.rocha.jancarlauncher.ui.theme.ScreenStyles.Empty
import com.rocha.jancarlauncher.ui.theme.ScreenStyles.LightDash
import com.rocha.jancarlauncher.ui.theme.ScreenStyles.Shift
import com.rocha.jancarlauncher.ui.theme.ScreenStyles.Welcome

/**
 * Pacotes de tema (pedido do dono, 2026-12-05: "no máximo 10 combinações pré-setadas, não quero ficar mudando cada tela";
 * reduzidos a 6 em 2026-12-06: "diminuir pra 6 temas").
 * Um pacote = um Home + as 6 variações das outras telas que combinam com ele; escolher na galeria aplica tudo de uma vez.
 * Cada Home pertence a exatamente um pacote. Gaveta "Atual" (alvos menores) só em A e B. Spec:
 * `docs/superpowers/specs/2026-12-05-pacotes-de-tema-design.md`.
 */
enum class ThemePreset(val layout: HomeLayout, val styles: ScreenStyles.Set) {
    Atual(HomeLayout.Atual, ScreenStyles.Set()),
    Dock(HomeLayout.Dock, ScreenStyles.Set(Welcome.Faixa, Drawer.Atual, Alert.Faixa, Shift.Faixa, Empty.Atual, LightDash.Foto)),
    Tocando(HomeLayout.Tocando, ScreenStyles.Set(Welcome.Centro, Drawer.Grade, Alert.Cartao, Shift.Barra, Empty.Unico, LightDash.Cartoes)),
    Central(HomeLayout.Central, ScreenStyles.Set(Welcome.Centro, Drawer.Grade, Alert.Cartao, Shift.Faixa, Empty.Unico, LightDash.Liso)),
    Carro(HomeLayout.Carro, ScreenStyles.Set(Welcome.Topo, Drawer.Grade, Alert.Cartao, Shift.Barra, Empty.Unico, LightDash.Cartoes)),
    Grade(HomeLayout.Grade, ScreenStyles.Set(Welcome.Canto, Drawer.Grade, Alert.Faixa, Shift.Faixa, Empty.Atual, LightDash.Foto));

    /** As 6 variações como o `SettingsStore` guarda (chave da tela → nome da opção). */
    fun styleMap(): Map<String, String> = mapOf(
        "welcome" to styles.welcome.name,
        "drawer" to styles.drawer.name,
        "alert" to styles.alert.name,
        "shift" to styles.shift.name,
        "empty" to styles.empty.name,
        "light_dash" to styles.lightDash.name,
    )

    companion object {
        /** O pacote de um Home (1 para 1). */
        fun of(layout: HomeLayout): ThemePreset = entries.first { it.layout == layout }
    }
}
