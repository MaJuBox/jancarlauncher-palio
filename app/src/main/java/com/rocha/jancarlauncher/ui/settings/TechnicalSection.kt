package com.rocha.jancarlauncher.ui.settings

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Ajustes › Carro › Modo Técnico (Mya Car MULTIMARCAS, etapa 4): área do mecânico, protegida por PIN. */
@Composable
fun TechnicalSection(onOpen: () -> Unit) {
    val c = JTheme.colors
    SettingsCard("Modo Técnico") {
        BasicText(
            "Área do mecânico: diagnóstico OBD2, apagar erros depois do reparo e histórico. " +
                "O acesso é protegido por PIN.",
            style = JancarType.body.copy(color = c.muted),
        )
        SettingsButton("Abrir Modo Técnico", accent = true, onClick = onOpen)
    }
}
