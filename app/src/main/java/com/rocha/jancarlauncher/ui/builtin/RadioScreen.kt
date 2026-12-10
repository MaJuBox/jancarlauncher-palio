package com.rocha.jancarlauncher.ui.builtin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.media.RadioStation
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.ui.home.JSlider
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Rádio por internet (o tablet não tem sintonizador FM): estações prontas + as que a usuária adiciona
 * (nome + URL do stream, salvas no DataStore). Tocar é pelo player de áudio embutido (ver BuiltinAudio).
 */
@Composable
fun RadioRoute(settings: SettingsStore, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val audio = app.builtinAudio
    val audioState by audio.state.collectAsState()
    val customStations by settings.customRadioStations.collectAsState(initial = emptyList())
    val stations = RadioStation.DEFAULT_STATIONS + customStations
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    fun clearForm() {
        name = ""
        url = ""
        editingId = null
        formError = null
    }

    fun saveStation() {
        val cleanName = name.trim()
        val cleanUrl = url.trim()
        if (cleanName.isEmpty()) {
            formError = "Dê um nome para a estação."
            return
        }
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            formError = "A URL tem que começar com http:// ou https://."
            return
        }
        val station = RadioStation(
            id = editingId ?: "custom-${UUID.randomUUID()}",
            name = cleanName,
            url = cleanUrl,
            builtin = false,
        )
        scope.launch {
            settings.saveRadioStation(station)
            clearForm()
        }
    }

    BuiltinScreen("RÁDIO", onBack) {
        BuiltinCard {
            BuiltinCaption("TOCANDO AGORA")
            BuiltinBody(audioState.title ?: "Nada tocando", strong = true)
            val status = when {
                audioState.error != null -> audioState.error!!
                audioState.isLoading -> "Carregando…"
                audioState.isPlaying -> audioState.subtitle ?: "Tocando"
                audioState.title != null -> "Parado"
                else -> "Escolha uma estação abaixo."
            }
            BuiltinBody(status)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton(
                    if (audioState.isPlaying) "Pausar" else "Tocar",
                    onClick = { audio.togglePlayPause() },
                    accent = true,
                    enabled = audioState.title != null,
                )
                BuiltinButton("Parar", onClick = { audio.stop() }, enabled = audioState.title != null)
            }
            BuiltinCaption("VOLUME")
            JSlider(
                value = (audioState.volume * 100).toInt(),
                min = 0,
                max = 100,
                onChange = { audio.setVolume(it / 100f) },
                onChangeFinished = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BuiltinCard {
            BuiltinCaption("ESTAÇÕES")
            if (stations.isEmpty()) BuiltinBody("Nenhuma estação.")
            stations.forEach { station ->
                BuiltinRow(
                    title = station.name,
                    subtitle = if (station.builtin) "Pronta" else "Minha estação",
                    onClick = { audio.playRadio(station); confirmDeleteId = null },
                    selected = audio.currentRadio?.id == station.id,
                    trailing = if (!station.builtin) {
                        {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BuiltinMiniButton("Editar") {
                                    name = station.name
                                    url = station.url
                                    editingId = station.id
                                    formError = null
                                    confirmDeleteId = null
                                }
                                BuiltinMiniButton("Excluir", danger = true) {
                                    confirmDeleteId = station.id
                                }
                            }
                        }
                    } else {
                        null
                    },
                )
                if (confirmDeleteId == station.id) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BuiltinButton(
                            "Excluir mesmo?",
                            onClick = {
                                scope.launch {
                                    settings.deleteRadioStation(station.id)
                                    confirmDeleteId = null
                                    if (editingId == station.id) clearForm()
                                }
                            },
                            danger = true,
                        )
                        BuiltinButton("Cancelar", onClick = { confirmDeleteId = null })
                    }
                }
            }
        }
        BuiltinCard {
            BuiltinCaption(if (editingId == null) "ADICIONAR ESTAÇÃO" else "EDITAR ESTAÇÃO")
            BuiltinTextField(name, { name = it }, "Nome da estação (ex.: Minha Rádio)")
            BuiltinTextField(
                url,
                { url = it },
                "URL do stream (http:// ou https://)",
                keyboardType = KeyboardType.Uri,
            )
            formError?.let { BuiltinBody(it, strong = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton("Salvar estação", onClick = ::saveStation, accent = true)
                if (editingId != null) BuiltinButton("Cancelar", onClick = ::clearForm)
            }
            BuiltinBody("A URL tem que ser o endereço direto do áudio (mp3/aac). Se a estação não tocar, confira a URL — o endereço muda às vezes.")
        }
    }
}
