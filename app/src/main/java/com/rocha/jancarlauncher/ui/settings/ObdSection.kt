package com.rocha.jancarlauncher.ui.settings

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.ui.dash.ConsumptionText
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/**
 * Ajustes › Carro › OBD (pedido do dono, 2026-12-05: "toda configuração de OBD não seria bom ficar na tela de Painel"): a tela OBD
 * (abas Conexão, Sensores, Viagens e Falhas) abre daqui; o Painel só mostra leituras.
 */
@Composable
fun ObdSection(onOpen: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val c = JTheme.colors
    val live by app.obd.live.collectAsState()
    SettingsCard("OBD") {
        BasicText(
            ConsumptionText.status(live) ?: "Adaptador conectado.",
            style = JancarType.body.copy(color = c.muted),
        )
        SettingsButton("Abrir OBD · conexão, sensores, viagens e falhas", accent = true, onClick = onOpen)
    }
}
