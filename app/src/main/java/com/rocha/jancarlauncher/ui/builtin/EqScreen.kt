package com.rocha.jancarlauncher.ui.builtin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.media.EqState
import com.rocha.jancarlauncher.ui.home.JSlider

/**
 * Equalizador: android.media.audiofx.Equalizer na sessão de áudio do player embutido (rádio + música).
 * Só liga depois que uma música ou rádio tocou pela primeira vez (a sessão de áudio só existe então).
 * O áudio do vídeo não passa por ele (o vídeo tem player próprio).
 */
@Composable
fun EqRoute(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val audio = app.builtinAudio
    var tick by remember { mutableIntStateOf(0) }
    var eq by remember { mutableStateOf<EqState?>(null) }

    LaunchedEffect(tick) { eq = audio.eqState() }

    BuiltinScreen("EQUALIZADOR", onBack) {
        BuiltinCard {
            BuiltinCaption("EQUALIZADOR")
            val state = eq
            if (state == null) {
                BuiltinBody("O equalizador só liga depois que uma música ou rádio tocou pela primeira vez.")
                BuiltinButton("Tentar de novo", onClick = { tick++ })
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuiltinButton(
                        if (state.enabled) "Equalizador ligado" else "Equalizador desligado",
                        onClick = {
                            audio.setEqEnabled(!state.enabled)
                            eq = audio.eqState()
                        },
                        accent = state.enabled,
                    )
                }
                if (state.presets.isNotEmpty()) {
                    BuiltinCaption("PREDEFINIDOS")
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.presets.forEachIndexed { index, preset ->
                            BuiltinMiniButton(preset) {
                                audio.useEqPreset(index)
                                eq = audio.eqState()
                            }
                        }
                    }
                }
                BuiltinCaption("BANDAS")
                state.bands.forEach { band ->
                    BuiltinCaption("${band.centerHz} Hz — ${"%.1f".format(band.levelDb)} dB")
                    val span = band.maxDb - band.minDb
                    val percent = if (span > 0f) ((band.levelDb - band.minDb) / span * 100).toInt() else 50
                    JSlider(
                        value = percent,
                        min = 0,
                        max = 100,
                        onChange = {
                            audio.setEqBandLevel(band.index, band.minDb + span * it / 100f)
                            eq = audio.eqState()
                        },
                        onChangeFinished = {},
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            BuiltinBody("Vale para a música e a rádio do Mya Car. O áudio do vídeo não passa por ele.")
        }
    }
}
