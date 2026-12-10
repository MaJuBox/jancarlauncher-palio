package com.rocha.jancarlauncher

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.preferencesDataStore
import com.rocha.jancarlauncher.boot.CrashRestarter
import com.rocha.jancarlauncher.can.CanBusClient
import com.rocha.jancarlauncher.can.JancarCarClient
import com.rocha.jancarlauncher.media.JancarMediaClient
import com.rocha.jancarlauncher.obd.DiagnosisHistory
import com.rocha.jancarlauncher.obd.DtcCatalog
import com.rocha.jancarlauncher.obd.HealthMonitor
import com.rocha.jancarlauncher.obd.ScanHistory
import com.rocha.jancarlauncher.obd.TripStore
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.overlay.AutoOverlay
import com.rocha.jancarlauncher.overlay.MuseMode
import com.rocha.jancarlauncher.overlay.MuseOverlay
import com.rocha.jancarlauncher.launch.LaunchController
import com.rocha.jancarlauncher.power.ScreenStateTracker
import com.rocha.jancarlauncher.power.SharedPrefsScreenOffStore
import com.rocha.jancarlauncher.power.WakeWelcomeTracker
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.system.CrashStore
import com.rocha.jancarlauncher.system.RingLog
import com.rocha.jancarlauncher.system.SpeedAlarm
import java.io.File

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

class JancarApp : Application() {
    /** Eventos importantes (OBD/CAN, atualização, avisos), para o relatório de erros. */
    val log = RingLog()

    /** Crashes gravados no aparelho, lidos em Ajustes › Relatório de erros. */
    val crashes: CrashStore by lazy { CrashStore(File(filesDir, "crash")) }

    val settings: SettingsStore by lazy { SettingsStore(settingsDataStore) }
    val launchController: LaunchController by lazy { LaunchController.create(this) }

    val wakeTracker: WakeWelcomeTracker by lazy {
        WakeWelcomeTracker(SharedPrefsScreenOffStore(this), SystemClock::elapsedRealtime)
    }

    // Instância única por processo (fase de calibração do CAN bus, ver can/VehicleInfoCard.kt).
    val canBus: CanBusClient by lazy { CanBusClient(this, log) }

    // Via principal (servico ICar da Jancar, somente leitura); instancia unica, ver can/CarStateCard.kt.
    val carService: JancarCarClient by lazy { JancarCarClient(this, log) }

    // Serviço de mídia da Jancar (faixa do app Música); instância única, conectada pelo AppRoot.
    val media: JancarMediaClient by lazy { JancarMediaClient(this, log) }

    // O que a Home sabe da mídia, para o cartão sobre o Android Auto (que não é Compose).
    val mediaBridge = com.rocha.jancarlauncher.media.MediaBridge()

    // Leitor OBD-II (ELM327 Bluetooth): consumo para o Painel; ligado pelo AppRoot o tempo todo.
    val obd: ObdClient by lazy {
        ObdClient(this, settings, log).also { c -> c.onTripFinished = { tripStore.add(it) } }
    }

    /** Escopo do app (vida do processo) para monitores que não pertencem a uma tela. */
    val appScope = com.rocha.jancarlauncher.system.appScope(log)

    // Bateria e água pelo OBD (avisos do Painel, da tela Fox e do cartão sobre o AA).
    val health: HealthMonitor by lazy { HealthMonitor(obd.live, appScope, log) }

    // Aviso sonoro acima do limite de velocidade (CAN quando aberto, senão OBD).
    val speedAlarm: SpeedAlarm by lazy { SpeedAlarm(this) }

    // Limite da via em vigor (mapa/GPS): preenchido pela tela do mapa; `null` = sem dado (vale o configurado).
    val roadLimit = kotlinx.coroutines.flow.MutableStateFlow<com.rocha.jancarlauncher.map.EffectiveLimit?>(null)

    // Viagens anteriores (uma por ligada do carro), gravadas quando o ObdClient fecha uma.
    val tripStore: TripStore by lazy { TripStore(File(filesDir, "obd")) }

    // Scanner de falhas: últimas leituras e a tabela própria de códigos em português.
    val scanHistory: ScanHistory by lazy { ScanHistory(File(filesDir, "obd")) }

    // Histórico de diagnósticos do Modo Técnico (etapas 7–8): veículo, códigos, sensores e reparos.
    val diagnosisHistory: DiagnosisHistory by lazy { DiagnosisHistory(File(filesDir, "obd")) }

    /** Player de áudio embutido do tablet (rádio por internet + música local): uma única instância no app,
     * para a rádio e a música não tocarem ao mesmo tempo (ver media/BuiltinAudio). */
    val builtinAudio: com.rocha.jancarlauncher.media.BuiltinAudioPlayer by lazy {
        com.rocha.jancarlauncher.media.BuiltinAudioPlayer(this)
    }
    val dtcCatalog: DtcCatalog by lazy {
        DtcCatalog(runCatching { assets.open("obd/dtc_pt.json").bufferedReader().use { it.readText() } }.getOrDefault("{}"))
    }

    // Faixa do Painel por cima do Android Auto/CarPlay; ligada pelo AppRoot.
    val autoOverlay: AutoOverlay by lazy { AutoOverlay(this) }

    // Modo "Falar com a Muse" (bolha com o avatar por cima do navegador, só durante a conversa).
    val museMode = MuseMode()
    val museOverlay: MuseOverlay by lazy { MuseOverlay(this) }

    // Teclas do volante (aviso da central), só leitura; Ajustes › Teclas do volante.
    val wheelKeys: com.rocha.jancarlauncher.wheel.WheelKeyMonitor by lazy { com.rocha.jancarlauncher.wheel.WheelKeyMonitor(this, log) }

    override fun onCreate() {
        super.onCreate()
        CrashRestarter.install(this)
        ScreenStateTracker(this, wakeTracker).register()
        speedAlarm.start()
        wheelKeys.register()
    }
}
