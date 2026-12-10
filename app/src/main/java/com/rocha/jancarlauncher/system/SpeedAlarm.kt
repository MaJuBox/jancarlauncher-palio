package com.rocha.jancarlauncher.system

import android.content.Context
import android.location.LocationManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.map.EffectiveLimit
import com.rocha.jancarlauncher.obd.Beep
import com.rocha.jancarlauncher.obd.SpeedAlertRule
import com.rocha.jancarlauncher.ui.dash.DashModel
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Aviso de velocidade alta (escolha da Mayra, 2026-12-09): acima do limite → bipe alto + voz ("Velocidade alta,
 * passou de 80") + tela vermelha (o Painel mostra a faixa). Roda no escopo do app e usa a velocidade que já chega:
 * a do CAN quando a conexão está aberta (Painel, Carro, cartão sobre o AA), senão a do OBD, senão o GPS do tablet.
 * Funciona com o mapa aberto ou não: o laço não depende de nenhuma tela.
 *
 * AVISA, não segura o carro: nenhum app com ELM327 consegue cortar aceleração num Palio 2001 — um limitador de
 * verdade precisa de um aparelho instalado no carro (ver README). O limite que vale é o efetivo: limite da via
 * (placa/mapa, senão tipo da via pelo CTB) quando o mapa sabe, senão o limite configurado pela usuária.
 */
class SpeedAlarm(private val app: JancarApp) {
    private val rule = SpeedAlertRule()
    private var tone: ToneGenerator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    /** Limite configurado pela usuária (km/h); `null` = desligado. Lido também pelo cartão sobre o AA. */
    val limit: StateFlow<Int?> = app.settings.speedLimit.stateIn(app.appScope, SharingStarted.Eagerly, null)

    /** Limite que vale de verdade: o da via (mapa) quando há, senão o configurado. */
    val effectiveLimit: StateFlow<Int?> = combine(app.settings.speedLimit, app.roadLimit) { user, road ->
        road?.limit ?: user
    }.stateIn(app.appScope, SharingStarted.Eagerly, null)

    /** De onde veio o limite efetivo, para mostrar na tela. */
    val effectiveSource: StateFlow<EffectiveLimit?> = app.roadLimit

    fun start() {
        app.appScope.launch {
            while (true) {
                // Uma volta com erro não pode parar o aviso nem derrubar a HOME: registra e segue.
                runCatching {
                    val effective = effectiveLimit.value
                    val beep = rule.update(currentSpeed(), effective, SystemClock.elapsedRealtime())
                    if (beep != null) {
                        play(beep)
                        if (beep == Beep.Double && effective != null) speak(effective)
                    }
                }.onFailure { app.log.add("velocidade", "erro: ${it.javaClass.simpleName}: ${it.message}") }
                delay(250)
            }
        }
    }

    /** Só prévias de debug: velocidade de mentira (o emulador não tem CAN nem OBD). */
    @Volatile var debugSpeed: Float? = null

    /** CAN, senão OBD, senão GPS do tablet (fresco, < 15 s). */
    private fun currentSpeed(): Float? {
        debugSpeed?.let { return it }
        val can = app.canBus
        if (can.connected.value) {
            DashModel.reading(app.carService.state.value, can.dashboard.value).speed?.let { return it }
        }
        app.obd.live.value.speedKmh?.let { return it }
        return gpsSpeedKmh()
    }

    private fun gpsSpeedKmh(): Float? {
        if (ContextCompat.checkSelfPermission(app, android.Manifest.permission.ACCESS_FINE_LOCATION) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return null
        val lm = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time } ?: return null
        if (System.currentTimeMillis() - loc.time > 15_000) return null
        return if (loc.hasSpeed()) loc.speed * 3.6f else null
    }

    private fun play(beep: Beep) {
        val t = tone ?: runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME) }.getOrNull()?.also { tone = it } ?: return
        if (beep == Beep.Double) app.log.add("velocidade", "acima de ${effectiveLimit.value} km/h")
        runCatching {
            t.startTone(if (beep == Beep.Double) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 300)
        }
    }

    /** Voz em pt-BR, só na primeira passada do limite (o bipe duplo); sem TTS no aparelho = só o bipe. */
    private fun speak(limitKmh: Int) {
        val engine = tts ?: runCatching {
            TextToSpeech(app) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = runCatching { tts?.setLanguage(Locale("pt", "BR")) }.getOrNull() != TextToSpeech.LANG_MISSING_DATA
                }
            }.also { tts = it }
        }.getOrNull() ?: return
        if (!ttsReady) return
        runCatching { engine.speak("Velocidade alta, passou de $limitKmh", TextToSpeech.QUEUE_FLUSH, null, "speed-alarm") }
    }

    private companion object {
        const val VOLUME = 80
    }
}
