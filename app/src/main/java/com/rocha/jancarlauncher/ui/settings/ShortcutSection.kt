package com.rocha.jancarlauncher.ui.settings

import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.rocha.jancarlauncher.launch.ShortcutCatalog
import com.rocha.jancarlauncher.launch.ShortcutMode
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.launch

/** Texto curto do modo atual de um atalho. */
fun shortcutModeLabel(mode: ShortcutMode): String = when (mode) {
    ShortcutMode.Builtin -> "Função do Mya Car"
    ShortcutMode.Hidden -> "Escondido"
    is ShortcutMode.App -> "App: ${mode.pkg}"
}

/** Ajustes › Atalhos: o que cada botão abre (função do Mya Car, um app escolhido ou escondido). */
@Composable
fun ShortcutSection(settings: SettingsStore, onOpenPicker: (shortcutId: String) -> Unit) {
    val c = JTheme.colors
    val modes by settings.shortcutModes.collectAsState(initial = emptyMap())
    val scope = rememberCoroutineScope()
    SettingsCard("Atalhos") {
        BasicText(
            "Escolha o que cada botão abre: a função do Mya Car, um app que você escolher, ou esconda o botão.",
            style = JancarType.body.copy(color = c.muted),
        )
        ShortcutCatalog.all.forEach { def ->
            val mode = modes[def.id] ?: ShortcutMode.Builtin
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(def.name, style = JancarType.panelTitle.copy(color = c.fg))
                BasicText(shortcutModeLabel(mode), style = JancarType.body.copy(color = c.muted))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsButton(
                        "Mya Car",
                        accent = mode is ShortcutMode.Builtin,
                        onClick = { scope.launch { settings.setShortcutMode(def.id, ShortcutMode.Builtin) } },
                    )
                    SettingsButton(
                        "Escolher app…",
                        accent = mode is ShortcutMode.App,
                        onClick = { onOpenPicker(def.id) },
                    )
                    SettingsButton(
                        "Esconder",
                        accent = mode is ShortcutMode.Hidden,
                        onClick = { scope.launch { settings.setShortcutMode(def.id, ShortcutMode.Hidden) } },
                    )
                }
            }
        }
    }
}
