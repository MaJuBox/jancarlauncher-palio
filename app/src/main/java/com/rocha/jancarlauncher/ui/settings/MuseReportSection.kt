package com.rocha.jancarlauncher.ui.settings

import android.widget.Toast
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.obd.MuseShare
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.launch

/** Ajustes › Carro › Relatório para a Muse: gera o texto com os dados do carro e abre o compartilhamento. */
@Composable
fun MuseReportSection() {
    val app = LocalContext.current.applicationContext as JancarApp
    val context = LocalContext.current
    val c = JTheme.colors
    val scope = rememberCoroutineScope()
    SettingsCard("Relatório para a Muse") {
        BasicText(
            "Um texto com giro, velocidade, temperatura, consumo, custo, km das viagens e códigos de falha com " +
                "explicação. A Muse não lê os dados ao vivo — mande o arquivo para ela e ela explica tudo.",
            style = JancarType.body.copy(color = c.muted),
        )
        SettingsButton(
            "Gerar relatório para a Muse",
            accent = true,
            onClick = {
                scope.launch {
                    if (!MuseShare.shareReport(context, app)) {
                        Toast.makeText(context, "Não consegui gerar o relatório.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }
}
