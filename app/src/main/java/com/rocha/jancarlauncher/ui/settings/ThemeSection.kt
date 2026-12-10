package com.rocha.jancarlauncher.ui.settings

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Ajustes › Aparência › Tema: leva à Home com a galeria de temas aberta. [themeLabel] = o tema atual ("A · Atual"). */
@Composable
fun ThemeSection(themeLabel: String, onOpenThemes: () -> Unit) {
    val c = JTheme.colors
    SettingsCard("Tema da Home") {
        BasicText(
            "Cada tema muda a Home, as Boas-vindas, a Gaveta e o Painel de uma vez. Tema atual: $themeLabel.",
            style = JancarType.body.copy(color = c.muted),
        )
        SettingsButton("Escolher tema", accent = true, onClick = onOpenThemes)
    }
}

/** Ajustes › Sistema: o atalho para as configurações do Android (o chip "Ajustes" da Home abria isto antes de 1.17.0). */
@Composable
fun AndroidSettingsSection(onOpen: () -> Unit) {
    val c = JTheme.colors
    SettingsCard("Configurações do Android") {
        BasicText("Rede, som, tela, aplicativos e o resto do sistema da central.", style = JancarType.body.copy(color = c.muted))
        SettingsButton("Ajustes do Android", onClick = onOpen)
    }
}
