package com.rocha.jancarlauncher.ui.settings

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.catalog.VehicleStore
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Ajustes › Carro › Meus veículos (Mya Car MULTIMARCAS, etapa 2): qual veículo está em uso (abre a seleção). */
@Composable
fun VehicleSection(onOpen: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val c = JTheme.colors
    val store = remember(app.settings) { VehicleStore(app.settings) }
    val saved by app.settings.vehicles.collectAsState(initial = emptyList())
    val activeId by app.settings.activeVehicleId.collectAsState(initial = null)
    val active = remember(saved, activeId) { store.resolveActive(saved, activeId) }
    SettingsCard("Meus veículos") {
        BasicText(
            "Em uso: ${active.brandName} ${active.modelName} · ${active.year} · ${active.version}. " +
                "Troque de veículo, adicione outro ou veja o 3D genérico do tipo de carroceria.",
            style = JancarType.body.copy(color = c.muted),
        )
        SettingsButton("Abrir meus veículos", accent = true, onClick = onOpen)
    }
}
