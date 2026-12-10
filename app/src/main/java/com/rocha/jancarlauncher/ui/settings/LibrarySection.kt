package com.rocha.jancarlauncher.ui.settings

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.ui.car3d.CarLibrary
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Ajustes › Carro › Biblioteca de carros: qual carro aparece na tela do Carro (abre a biblioteca). */
@Composable
fun LibrarySection(onOpen: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val c = JTheme.colors
    val carId by app.settings.carId.collectAsState(initial = null)
    val car = CarLibrary.current(carId)
    SettingsCard("Biblioteca de carros") {
        BasicText(
            "Em uso: ${car.name} · ${car.year}. Troque o carro (Palio, Fox, Gol, Uno, Celta, Onix) ou importe " +
                "uma foto da galeria — a imagem que a Muse gerar na conversa entra por lá.",
            style = JancarType.body.copy(color = c.muted),
        )
        SettingsButton("Abrir biblioteca de carros", accent = true, onClick = onOpen)
    }
}
