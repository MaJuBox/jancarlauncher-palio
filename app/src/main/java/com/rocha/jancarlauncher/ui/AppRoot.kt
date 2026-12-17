package com.rocha.jancarlauncher.ui

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.launch.AppTargets
import com.rocha.jancarlauncher.launch.Builtin
import com.rocha.jancarlauncher.launch.PackageGateway
import com.rocha.jancarlauncher.launch.ShortcutMode
import com.rocha.jancarlauncher.launch.SettingsActions
import com.rocha.jancarlauncher.catalog.SavedVehicle
import com.rocha.jancarlauncher.catalog.VehicleStore
import com.rocha.jancarlauncher.obd.MuseShare
import com.rocha.jancarlauncher.obd.ScanResult
import com.rocha.jancarlauncher.obd.TechnicalScan
import com.rocha.jancarlauncher.obd.fromTechnicalScan
import com.rocha.jancarlauncher.security.PinStore
import com.rocha.jancarlauncher.ui.car3d.Car3dRoute
import com.rocha.jancarlauncher.ui.car3d.CarPaint
import com.rocha.jancarlauncher.ui.catalog.VehicleSelectRoute
import com.rocha.jancarlauncher.ui.history.DiagnosisHistoryRoute
import com.rocha.jancarlauncher.ui.muse.MuseRoute
import com.rocha.jancarlauncher.ui.tech.ChangePinRoute
import com.rocha.jancarlauncher.ui.tech.ClearCodesRoute
import com.rocha.jancarlauncher.ui.tech.DiagnosisRoute
import com.rocha.jancarlauncher.ui.tech.TechnicalHomeRoute
import com.rocha.jancarlauncher.ui.tech.TechnicalPinRoute
import com.rocha.jancarlauncher.ui.tech.TechnicalSession
import com.rocha.jancarlauncher.ui.components.JIcon
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.voice.VoiceCommand
import com.rocha.jancarlauncher.voice.VoiceCommandRecognizer
import com.rocha.jancarlauncher.voice.VoiceCommands
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rocha.jancarlauncher.media.JancarNowPlaying
import com.rocha.jancarlauncher.media.NowPlayingSource
import com.rocha.jancarlauncher.media.rememberNowPlaying
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.rocha.jancarlauncher.power.ScreenOffPolicy
import com.rocha.jancarlauncher.ui.car3d.CarRoute
import com.rocha.jancarlauncher.ui.dash.DashRoute
import com.rocha.jancarlauncher.ui.screenoff.ScreenOffScreen
import com.rocha.jancarlauncher.settings.NightModeController
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.settings.WelcomePolicy
import com.rocha.jancarlauncher.system.rememberAdbStatus
import com.rocha.jancarlauncher.system.rememberWifiStatus
import com.rocha.jancarlauncher.ui.drawer.DrawerScreen
import com.rocha.jancarlauncher.ui.home.BrightnessController
import com.rocha.jancarlauncher.ui.home.HomeScreen
import com.rocha.jancarlauncher.ui.home.rememberClock
import com.rocha.jancarlauncher.ui.nav.Screen
import com.rocha.jancarlauncher.ui.nav.ScreenRestore
import com.rocha.jancarlauncher.ui.theme.JancarTheme
import com.rocha.jancarlauncher.ui.welcome.WelcomeScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun AppRoot(
    settings: SettingsStore,
    actions: UiActions,
    gateway: PackageGateway,
    brightness: BrightnessController,
    events: Flow<Screen>,
    bootCount: Int,
    forceWelcome: Boolean,
) {
    val dark by settings.dark.collectAsState(initial = null)
    val uiSizeName by settings.uiSize.collectAsState(initial = null)
    // Tema (arranjo) da Home, escolhido na galeria.
    val homeLayoutName by settings.homeLayout.collectAsState(initial = null)
    // Versões das outras telas (abas da galeria), para todas as telas lerem via LocalScreenStyles.
    val stylePrefs by settings.screenStyles.collectAsState(initial = emptyMap())
    val screenStyles = com.rocha.jancarlauncher.ui.theme.ScreenStyles.fromPrefs(stylePrefs)
    // Veículo em uso (Mya Car MULTIMARCAS): o ativo salvo, ou o Palio padrão.
    val vehicleStore = remember(settings) { VehicleStore(settings) }
    val savedVehicles by settings.vehicles.collectAsState(initial = emptyList())
    val activeVehicleId by settings.activeVehicleId.collectAsState(initial = null)
    val activeVehicle = remember(savedVehicles, activeVehicleId) { vehicleStore.resolveActive(savedVehicles, activeVehicleId) }
    val vehicleLabel = "${activeVehicle.brandName} ${activeVehicle.modelName} · ${activeVehicle.year} · ${activeVehicle.version}"
    // Ao recriar a activity, nunca volta direto no Painel/Gaveta/tela apagada (ver ScreenRestore).
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen?>(null) }
    var brightnessOpen by rememberSaveable { mutableStateOf(false) }
    // Para onde voltam as telas do OBD: Ajustes (de onde abrem) ou a Home (atalho do topo).
    var obdReturn by remember { mutableStateOf<Screen>(Screen.Settings) }
    // Para onde volta a biblioteca de carros: Carro (de onde abre) ou Ajustes.
    var libraryReturn by remember { mutableStateOf<Screen>(Screen.Car) }
    // Para onde volta o Modo Técnico (sempre Ajustes, de onde abre).
    var techReturn by remember { mutableStateOf<Screen>(Screen.Settings) }
    // Atalhos configuráveis: o atalho aberto no seletor de app e os modos salvos (embutido/app/escondido).
    var shortcutPickerId by remember { mutableStateOf<String?>(null) }
    // Para onde volta a janela interna da Muse: a tela de onde ela foi aberta (Home, gaveta etc.).
    var museReturn by remember { mutableStateOf<Screen>(Screen.Home) }
    val shortcutModes by settings.shortcutModes.collectAsState(initial = emptyMap())
    // Atalhos escondidos (Ajustes › Atalhos): não aparecem na Home (as chaves são os ids dos atalhos).
    val hiddenHomeApps = remember(shortcutModes) { shortcutModes.filterValues { it is ShortcutMode.Hidden }.keys }
    // Idem na gaveta — lá o id da música é "bt_music" (Música BT), não "music".
    val hiddenDrawerIds = remember(shortcutModes) {
        shortcutModes.filterValues { it is ShortcutMode.Hidden }.keys.mapTo(mutableSetOf()) { id ->
            if (id == "music") "bt_music" else id
        }
    }
    // Veículo escolhido para ver em 3D (da tela Meus veículos).
    var car3dVehicle by remember { mutableStateOf<SavedVehicle?>(null) }
    // Leitura atual para a tela de apagar erros (vem do diagnóstico).
    var clearScan by remember { mutableStateOf<ScanResult?>(null) }
    // Ajustes › Escolher tema: volta à Home e abre a galeria (consumido pela Home).
    var themesRequest by remember { mutableStateOf(false) }
    var brightnessPercent by remember { mutableIntStateOf(brightness.currentSystemPercent()) }
    val scope = rememberCoroutineScope()
    val clock by rememberClock()
    val nowPlaying = rememberNowPlaying()
    // Música da Jancar (IMedia): conexão única enquanto o launcher está aberto.
    val jancarMedia = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp).media
    // Fase 14: só enquanto o launcher está visível (START..STOP). Com o Android Auto na frente o launcher fica parado
    // mas registrado, e os avisos síncronos da central (estado a cada segundo) podem prender a thread que processa
    // as teclas do volante; solto, ela não espera por nós. O cartão sobre o AA manda comandos avulsos (playAny...).
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val appForLog = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp
    androidx.compose.runtime.DisposableEffect(jancarMedia, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> jancarMedia.connect()
                Lifecycle.Event.ON_STOP -> {
                    jancarMedia.disconnect()
                    appForLog.log.add("ciclo", "launcher parou: IMedia/ICar soltos")
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            jancarMedia.disconnect()
        }
    }
    // Serviço do carro (ICar): conexão única enquanto o launcher está aberto; o farol comanda o modo noturno.
    val carService = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp).carService
    androidx.compose.runtime.DisposableEffect(carService, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> carService.connect()
                Lifecycle.Event.ON_STOP -> carService.disconnect() // Fase 14, como a mídia acima
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            carService.disconnect()
        }
    }
    // OBD-II sempre conectado enquanto o launcher roda: a média da viagem conta tudo até zerar (escolha do dono).
    val obd = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp).obd
    androidx.compose.runtime.DisposableEffect(obd) {
        obd.start()
        onDispose { obd.stop() }
    }
    // Faixa do Painel sobre o Android Auto: vigia quem está na frente enquanto o launcher roda.
    val autoOverlay = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp).autoOverlay
    androidx.compose.runtime.DisposableEffect(autoOverlay) {
        autoOverlay.start()
        onDispose { autoOverlay.stop() }
    }
    // Bolha da Muse: só enquanto o modo "Falar com a Muse" está ativo; fora dele, a Muse fica escondida.
    val museOverlay = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp).museOverlay
    androidx.compose.runtime.DisposableEffect(museOverlay) {
        museOverlay.start()
        onDispose { museOverlay.stop() }
    }
    val headlightOn by remember(carService) { carService.state.map { it.headlightOn }.distinctUntilChanged() }
        .collectAsState(initial = null)
    val jancarInfo by jancarMedia.info.collectAsState()
    val jancarArt by jancarMedia.artPng.collectAsState()
    // O serviço manda o estado a cada segundo (posição avançando): só tocando/parado interessa ao card,
    // então zera posição/duração para não recompor a tela inteira a cada segundo na central.
    val jancarPlayFlow = remember(jancarMedia) {
        jancarMedia.playState.map { it?.copy(c = 0, d = 0) }.distinctUntilChanged()
    }
    val jancarPlay by jancarPlayFlow.collectAsState(initial = null)
    val jancarNow = JancarNowPlaying.map(jancarInfo, jancarPlay, jancarArt)
    val sessionNow = nowPlaying.state.value
    val nowSource = JancarNowPlaying.pick(sessionNow, jancarNow)
    val shownNow = if (nowSource == NowPlayingSource.Jancar) jancarNow else sessionNow
    // Publica para o cartão sobre o Android Auto (player ⏮ ⏯ ⏭ embaixo da velocidade).
    val bridge = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.rocha.jancarlauncher.JancarApp).mediaBridge
    // Funções embutidas do tablet + atalhos configuráveis: o que cada botão abre (ver launch/BuiltinFallback
    // e launch/ShortcutConfig). O UiActions consulta os modos ao abrir; aqui só liga o destino embutido.
    androidx.compose.runtime.SideEffect {
        actions.shortcutModes = shortcutModes
        actions.onBuiltin = { builtin ->
            screen = when (builtin) {
                Builtin.Radio -> Screen.BuiltinRadio
                Builtin.Music -> Screen.BuiltinMusic
                Builtin.Video -> Screen.BuiltinVideo
                Builtin.Gallery -> Screen.BuiltinGallery
                Builtin.Files -> Screen.BuiltinFiles
                Builtin.Eq -> Screen.BuiltinEq
            }
        }
        // "Falar com a Muse" (Home, gaveta e comando de voz) abre a janela interna, sem sair do app.
        actions.onOpenMuse = {
            museReturn = when (screen) {
                null, Screen.Muse, Screen.Off, Screen.Welcome -> Screen.Home
                else -> screen!!
            }
            screen = Screen.Muse
        }
        // Spotify dentro do Mya Car (gaveta e atalho de música apontando para o Spotify).
        actions.onOpenSpotify = { screen = Screen.Spotify }
    }
    androidx.compose.runtime.SideEffect {
        bridge.state = shownNow
        bridge.source = nowSource
        bridge.jancar = com.rocha.jancarlauncher.media.Transport(jancarMedia::playAny, jancarMedia::pauseAny, jancarMedia::nextAny, jancarMedia::previousAny)
        bridge.session = com.rocha.jancarlauncher.media.Transport(nowPlaying::play, nowPlaying::pause, nowPlaying::next, nowPlaying::previous)
    }
    val adbStatus by rememberAdbStatus(tickKey = clock)
    val wifiStatus by rememberWifiStatus(tickKey = clock)

    // Retomar a música: conta só as Boas-vindas de ligar a central (abrir o app ou acordar da suspensão), nunca a de
    // acordar do "Apagar tela". Contador para não cancelar se o dono tocar logo na Boas-vindas.
    var welcomes by remember { mutableIntStateOf(0) }
    fun powerOnWelcome(origin: com.rocha.jancarlauncher.media.WelcomeOrigin) {
        if (com.rocha.jancarlauncher.media.MusicResume.countsAsPowerOn(origin)) welcomes++
    }

    // Tela inicial: Boas-vindas na 1ª abertura após reinício (ou quando a ativação por "acordar" pediu).
    LaunchedEffect(Unit) {
        // Volta do login do Spotify com o processo morto: abre direto na tela do Spotify para confirmar.
        if (com.rocha.jancarlauncher.spotify.SpotifyCallbackBus.pending != null) screen = Screen.Spotify
        if (screen == null) {
            val saved = settings.lastBootCount.first()
            screen = if (forceWelcome || WelcomePolicy.shouldShowOnLaunch(bootCount, saved)) Screen.Welcome else Screen.Home
            if (screen == Screen.Welcome) powerOnWelcome(com.rocha.jancarlauncher.media.WelcomeOrigin.Launch)
        }
    }
    // Migração (1 vez): escolhas soltas de versões anteriores viram o pacote do Home salvo (Trilho/Oito e ausente = A).
    LaunchedEffect(Unit) {
        if (!settings.presetsApplied.first()) {
            val preset = com.rocha.jancarlauncher.ui.home.ThemePreset.of(
                com.rocha.jancarlauncher.ui.home.HomeLayout.fromName(settings.homeLayout.first()),
            )
            settings.applyPreset(preset.layout.name, preset.styleMap())
        }
    }
    // Limite de velocidade padrão 80 km/h (1 vez): a usuária pode mudar ou desligar nos Ajustes; quem já escolheu
    // um limite não é tocado. Só avisa — nunca segura o carro (ver README).
    LaunchedEffect(Unit) {
        if (!settings.speedLimitDefaultApplied.first()) {
            settings.setSpeedLimit(80)
            settings.setSpeedLimitDefaultApplied()
        }
    }
    // Tema removido (2026-12-06, "diminuir pra 6 temas"): quem o tinha salvo recebe o pacote inteiro do parecido
    // (Home + 6 estilos), senão a Home cairia num arranjo com a Gaveta/Boas-vindas de outro pacote. Roda de novo sem
    // efeito: depois de regravar o nome é válido.
    LaunchedEffect(Unit) {
        com.rocha.jancarlauncher.ui.home.HomeLayout.removedTarget(settings.homeLayout.first())?.let {
            val preset = com.rocha.jancarlauncher.ui.home.ThemePreset.of(it)
            settings.applyPreset(preset.layout.name, preset.styleMap())
        }
    }
    // Brilho: só reaplica o que o usuário escolheu; sem escolha, não mexe no brilho da central.
    LaunchedEffect(Unit) {
        settings.userBrightness.first()?.let {
            brightnessPercent = it
            brightness.apply(it)
        }
    }
    LaunchedEffect(events) {
        events.collect {
            screen = it
            // Boas-vindas pela MainActivity = a central acordou da suspensão (ScreenStateTracker).
            if (it == Screen.Welcome) powerOnWelcome(com.rocha.jancarlauncher.media.WelcomeOrigin.WakeFromSuspend)
        }
    }

    // Última fonte tocando (para retomar ao ligar): grava sempre que algo está tocando.
    LaunchedEffect(nowSource, shownNow.isPlaying) {
        if (!shownNow.isPlaying) return@LaunchedEffect
        val src = if (nowSource == NowPlayingSource.Jancar) com.rocha.jancarlauncher.media.LastSource.Jancar
        else nowPlaying.packageName?.let { com.rocha.jancarlauncher.media.LastSource.Session(it) }
        src?.let { settings.setLastSource(it.encode()) }
    }
    // Retomar a música ao ligar (Ajustes; desligado por padrão): a cada Boas-vindas de ligar a central, depois de
    // alguns segundos.
    LaunchedEffect(welcomes) {
        if (welcomes == 0) return@LaunchedEffect
        kotlinx.coroutines.delay(com.rocha.jancarlauncher.media.MusicResume.DELAY_MS)
        val last = com.rocha.jancarlauncher.media.LastSource.decode(settings.lastSource.first())
        val playing = jancarMedia.playState.value?.b == 3 || nowPlaying.state.value.isPlaying
        if (com.rocha.jancarlauncher.media.MusicResume.shouldResume(settings.resumeMusic.first(), last, autoOverlay.foregroundPackage, playing)) {
            android.util.Log.i("JancarResume", "retomando a música: $last")
            when (last) {
                com.rocha.jancarlauncher.media.LastSource.Jancar -> jancarMedia.play()
                is com.rocha.jancarlauncher.media.LastSource.Session -> if (nowPlaying.packageName == last.pkg) nowPlaying.play()
                null -> {}
            }
        }
    }

    // "Apagar tela": ao entrar em Off a janela vai ao brilho mínimo; ao sair, volta o brilho do usuário
    // (inclusive uma mudança do modo noturno que ficou adiada enquanto a tela estava apagada).
    var wasOff by remember { mutableStateOf(false) }
    LaunchedEffect(screen) {
        val now = screen ?: return@LaunchedEffect
        val isOff = now == Screen.Off
        if (isOff || wasOff) {
            val user = settings.userBrightness.first()
            if (!isOff && user != null) {
                brightnessPercent = user
                brightness.apply(user)
            } else {
                brightness.applyWindow(ScreenOffPolicy.windowBrightness(now, user))
            }
        }
        wasOff = isOff
    }
    // Outro app passou à frente (ex.: câmera de ré) com a tela apagada: ao voltar, Boas-vindas, não a tela preta.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        screen = screen?.let(ScreenOffPolicy::afterLeavingForeground)
    }

    // Modo noturno: farol aceso = noite (sem leitura do farol, vale a janela de horário). Reavaliado a cada
    // tick de minuto e quando o farol muda. A espera de 3 s evita trocar o tema num liga-desliga rápido e dá
    // tempo do ICar conectar na abertura. Toggle manual do usuário não é revertido até a próxima transição.
    LaunchedEffect(clock, headlightOn) {
        kotlinx.coroutines.delay(3_000)
        val now = java.time.LocalTime.now()
        val wasApplied = settings.nightModeApplied.first()
        val currentDark = settings.dark.first()
        val currentBrightness = settings.userBrightness.first()
        val previousDark = settings.preNightDark.first()
        val previousBrightness = settings.preNightBrightness.first()
        when (
            val action = NightModeController.evaluate(
                now = now,
                wasApplied = wasApplied,
                currentDark = currentDark,
                currentBrightness = currentBrightness,
                previousDark = previousDark,
                previousBrightness = previousBrightness,
                headlightOn = headlightOn,
            )
        ) {
            is NightModeController.Action.ApplyNight -> {
                settings.applyNightMode(action.previousDark, action.previousBrightness)
                if (action.previousBrightness != null) {
                    brightnessPercent = com.rocha.jancarlauncher.settings.NightModePolicy.NIGHT_BRIGHTNESS
                    // Com a tela apagada só grava; o brilho novo é aplicado ao acordar.
                    if (ScreenOffPolicy.shouldApplyBrightness(screen ?: Screen.Home)) brightness.apply(brightnessPercent)
                }
            }
            is NightModeController.Action.RestoreDay -> {
                settings.restoreDayMode(action.dark, action.brightness)
                if (action.brightness != null) {
                    brightnessPercent = action.brightness
                    if (ScreenOffPolicy.shouldApplyBrightness(screen ?: Screen.Home)) brightness.apply(brightnessPercent)
                }
            }
            NightModeController.Action.NoOp -> {}
        }
    }

    BackHandler(enabled = true) {
        when {
            brightnessOpen -> brightnessOpen = false
            screen == Screen.Off -> screen = ScreenOffPolicy.afterWake(Screen.Off)
            screen == Screen.Drawer || screen == Screen.Dash || screen == Screen.Settings -> screen = Screen.Home
            screen == Screen.Car -> screen = Screen.Dash
            screen == Screen.Obd -> screen = obdReturn
            screen == Screen.Map -> screen = Screen.Dash
            screen == Screen.Library -> screen = libraryReturn
            screen == Screen.VehicleSelect -> screen = Screen.Settings
            screen == Screen.Car3d -> screen = Screen.VehicleSelect
            screen == Screen.TechPin -> screen = techReturn
            // Sair do Modo Técnico bloqueia a sessão (o PIN é pedido de novo na próxima entrada).
            screen == Screen.TechHome -> { TechnicalSession.lock(); screen = techReturn }
            screen == Screen.TechDiagnosis -> screen = Screen.TechHome
            screen == Screen.TechClear -> screen = Screen.TechDiagnosis
            screen == Screen.TechChangePin -> screen = Screen.TechHome
            screen == Screen.TechHistory -> screen = Screen.TechHome
            // Funções embutidas do tablet: voltar vai para a Home; o seletor de app volta aos Ajustes.
            screen == Screen.BuiltinRadio || screen == Screen.BuiltinMusic || screen == Screen.BuiltinVideo ||
                screen == Screen.BuiltinGallery || screen == Screen.BuiltinFiles || screen == Screen.BuiltinEq -> screen = Screen.Home
            screen == Screen.ShortcutPicker -> screen = Screen.Settings
            screen == Screen.Spotify -> screen = Screen.Home
            // Janela da Muse: o voltar da própria tela anda no histórico da página antes de fechar;
            // este é só o caminho de reserva.
            screen == Screen.Muse -> screen = museReturn
            // Home/Boas-vindas: a tela inicial não "sai" com o botão voltar.
        }
    }

    val isDark = dark
    val current = screen
    if (isDark == null || current == null) {
        // Até carregar tema e tela inicial, só o fundo escuro (igual ao windowBackground).
        Box(Modifier.fillMaxSize().background(Color(0xFF0A0B0F)))
        return
    }

    // Transporte da fonte que está tocando: os mesmos botões da Home e os comandos de voz usam estes.
    val playNow: () -> Unit = { if (nowSource == NowPlayingSource.Jancar) jancarMedia.play() else nowPlaying.play() }
    val pauseNow: () -> Unit = {
        if (nowSource == NowPlayingSource.Jancar) jancarMedia.pause() else nowPlaying.pause()
        // Pausou de propósito: não retomar ao ligar a central.
        scope.launch { settings.setLastSource(com.rocha.jancarlauncher.media.LastSource.CLEARED) }
    }
    val nextNow: () -> Unit = { if (nowSource == NowPlayingSource.Jancar) jancarMedia.next() else nowPlaying.next() }

    // Controle por voz do próprio app (botão flutuante de microfone): um toque, uma frase, uma ação — sem sair da
    // tela do carro e sem abrir o navegador. Sem palavra de ativação e sem escuta contínua (ver README).
    val context = androidx.compose.ui.platform.LocalContext.current
    val pinStore = remember { PinStore(context) }
    val voiceRecognizer = remember { VoiceCommandRecognizer(context) }
    var voiceListening by remember { mutableStateOf(false) }
    fun runVoiceCommand(command: VoiceCommand) {
        when (command) {
            VoiceCommand.OpenDash -> screen = Screen.Dash
            VoiceCommand.PlayMusic -> playNow()
            VoiceCommand.Pause -> pauseNow()
            VoiceCommand.Next -> nextNow()
            VoiceCommand.OpenRadio -> actions.open(AppTargets.RADIO)
            VoiceCommand.ShowConsumption -> { obdReturn = Screen.Home; screen = Screen.Obd }
            VoiceCommand.GoHome -> screen = Screen.Home
            VoiceCommand.TalkToMuse -> actions.openMuse()
            VoiceCommand.Unknown -> Toast.makeText(
                context,
                "Não entendi. Tente: abrir painel, tocar música, pausar, próxima, abrir rádio, mostrar consumo, voltar à home ou falar com a Muse.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(context, "Sem permissão de microfone, não consigo ouvir.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        voiceListening = true
        voiceRecognizer.listen(
            onResult = { heard ->
                voiceListening = false
                runVoiceCommand(VoiceCommands.match(heard))
            },
            onError = { reason ->
                voiceListening = false
                Toast.makeText(context, reason, Toast.LENGTH_SHORT).show()
            },
        )
    }
    fun startVoiceListen() {
        if (voiceListening) return
        if (!voiceRecognizer.isAvailable()) {
            Toast.makeText(context, "Reconhecimento de voz indisponível neste aparelho.", Toast.LENGTH_SHORT).show()
            return
        }
        micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    com.rocha.jancarlauncher.ui.theme.UiScaleProvider(com.rocha.jancarlauncher.ui.theme.UiScale.Size.fromName(uiSizeName)) {
    JancarTheme(isDark) {
    androidx.compose.runtime.CompositionLocalProvider(com.rocha.jancarlauncher.ui.theme.LocalScreenStyles provides screenStyles) {
        val toggleTheme: () -> Unit = { scope.launch { settings.setDark(!isDark) } }
        Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = current,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
            label = "screen",
        ) { targetScreen ->
            when (targetScreen) {
            Screen.Welcome -> WelcomeScreen(clock) {
                screen = Screen.Home
                scope.launch { settings.setLastBootCount(bootCount) }
            }
            Screen.Home -> HomeScreen(
                clock = clock,
                isDark = isDark,
                brightnessPercent = brightnessPercent,
                brightnessOpen = brightnessOpen,
                actions = actions,
                onToggleTheme = toggleTheme,
                onToggleBrightness = { brightnessOpen = !brightnessOpen },
                onCloseBrightness = { brightnessOpen = false },
                onBrightnessChange = { brightnessPercent = it; brightness.apply(it) },
                onBrightnessChangeFinished = { scope.launch { settings.setUserBrightness(brightnessPercent) } },
                onOpenDrawer = { brightnessOpen = false; screen = Screen.Drawer },
                nowPlaying = shownNow,
                // Botões vão para a fonte que o card está mostrando.
                onPlay = playNow,
                onPause = pauseNow,
                onNext = nextNow,
                onPrevious = { if (nowSource == NowPlayingSource.Jancar) jancarMedia.previous() else nowPlaying.previous() },
                onOpenSource = com.rocha.jancarlauncher.media.PlayerSource.target(nowSource, jancarInfo?.mediaType, nowPlaying.packageName)?.let { t -> { actions.open(t) } },
                adbStatus = adbStatus,
                onOpenAdbSettings = { actions.openSettings(SettingsActions.DEVELOPER_OPTIONS) },
                wifi = wifiStatus,
                onScreenOff = { brightnessOpen = false; screen = Screen.Off },
                onOpenDash = { brightnessOpen = false; screen = Screen.Dash },
                onOpenSettings = { brightnessOpen = false; screen = Screen.Settings },
                openThemesRequest = themesRequest,
                onThemesRequestHandled = { themesRequest = false },
                onOpenObd = { brightnessOpen = false; obdReturn = Screen.Home; screen = Screen.Obd },
                layout = com.rocha.jancarlauncher.ui.home.HomeLayout.fromName(homeLayoutName),
                onPresetChange = { scope.launch { settings.applyPreset(it.layout.name, it.styleMap()) } },
                hiddenApps = hiddenHomeApps,
            )
            Screen.Dash -> DashRoute(onBack = { screen = Screen.Home }, onOpenCar = { screen = Screen.Car }, onOpenMap = { screen = Screen.Map })
            Screen.Map -> com.rocha.jancarlauncher.map.MapRoute(onBack = { screen = Screen.Dash })
            Screen.Obd -> com.rocha.jancarlauncher.ui.obd.ObdRoute(onBack = { screen = obdReturn })
            Screen.Car -> CarRoute(onBack = { screen = Screen.Dash }, onOpenLibrary = { libraryReturn = Screen.Car; screen = Screen.Library })
            Screen.Library -> com.rocha.jancarlauncher.ui.car3d.LibraryRoute(onBack = { screen = libraryReturn })
            // Mya Car MULTIMARCAS: seleção de veículos e 3D genérico (a Home não muda — entram pelos Ajustes).
            Screen.VehicleSelect -> VehicleSelectRoute(
                settings = settings,
                onBack = { screen = Screen.Settings },
                onOpen3d = { v -> car3dVehicle = v; screen = Screen.Car3d },
            )
            Screen.Car3d -> {
                val v = car3dVehicle ?: activeVehicle
                Car3dRoute(
                    bodyType = v.bodyType.name.lowercase(),
                    colorArgb = CarPaint.fromName(v.color).swatch ?: 0xFFC8C8C8L,
                    title = "${v.brandName} ${v.modelName}",
                    onBack = { screen = Screen.VehicleSelect },
                )
            }
            // Modo Técnico: PIN → menu → diagnóstico / apagar / histórico / trocar PIN.
            Screen.TechPin -> TechnicalPinRoute(
                pinStore = pinStore,
                onUnlocked = { screen = Screen.TechHome },
                onBack = { screen = techReturn },
            )
            Screen.TechHome -> TechnicalHomeRoute(
                vehicleLabel = vehicleLabel,
                onOpenDiagnosis = { screen = Screen.TechDiagnosis },
                onOpenHistory = { screen = Screen.TechHistory },
                onChangePin = { screen = Screen.TechChangePin },
                onExit = { TechnicalSession.lock(); screen = techReturn },
                onOpenClear = { if (clearScan != null) screen = Screen.TechClear else screen = Screen.TechDiagnosis },
            )
            Screen.TechDiagnosis -> DiagnosisRoute(
                obd = obd,
                vehicleLabel = vehicleLabel,
                onSave = { scan, symptoms, repairs ->
                    scope.launch {
                        appForLog.diagnosisHistory.add(fromTechnicalScan(vehicleLabel, scan, symptoms, repairs))
                        Toast.makeText(context, "Diagnóstico salvo no histórico.", Toast.LENGTH_SHORT).show()
                    }
                },
                onBack = { screen = Screen.TechHome },
                onOpenClear = { s -> clearScan = s; screen = Screen.TechClear },
            )
            Screen.TechClear -> ClearCodesRoute(
                obd = obd,
                lastScan = clearScan,
                onBack = { screen = Screen.TechDiagnosis },
            )
            Screen.TechChangePin -> ChangePinRoute(
                pinStore = pinStore,
                onBack = { screen = Screen.TechHome },
            )
            Screen.TechHistory -> DiagnosisHistoryRoute(
                history = appForLog.diagnosisHistory,
                onOpenReport = { record ->
                    scope.launch {
                        val scan = TechnicalScan(
                            wallMs = record.wallMs,
                            protocol = null,
                            mil = null,
                            confirmed = record.codesBefore,
                            pending = emptyList(),
                            permanent = null,
                            freezeFrame = record.freezeFrame,
                            readiness = null,
                            sensors = record.sensors,
                        )
                        val ok = MuseShare.shareTechnicalReport(
                            context, appForLog, scan, record.vehicleLabel,
                            appForLog.diagnosisHistory.list(),
                            symptoms = record.symptoms, tests = record.repairs,
                        )
                        if (!ok) Toast.makeText(context, "Não consegui abrir o compartilhamento.", Toast.LENGTH_SHORT).show()
                    }
                },
                onBack = { screen = Screen.TechHome },
            )
            Screen.Settings -> com.rocha.jancarlauncher.ui.settings.SettingsScreen(
                onBack = { screen = Screen.Home },
                sections = listOf(
                    { com.rocha.jancarlauncher.ui.settings.SettingsGroup("Aparência") },
                    { com.rocha.jancarlauncher.ui.settings.ThemeSection(
                        themeLabel = com.rocha.jancarlauncher.ui.home.HomeLayout.fromName(homeLayoutName).let { "${it.letter} · ${it.label}" },
                        onOpenThemes = { themesRequest = true; screen = Screen.Home },
                    ) },
                    { com.rocha.jancarlauncher.ui.settings.UiSizeSection() },
                    { com.rocha.jancarlauncher.ui.settings.SettingsGroup("Carro") },
                    { com.rocha.jancarlauncher.ui.settings.ObdSection(onOpen = { obdReturn = Screen.Settings; screen = Screen.Obd }) },
                    { com.rocha.jancarlauncher.ui.settings.LibrarySection(onOpen = { libraryReturn = Screen.Settings; screen = Screen.Library }) },
                    { com.rocha.jancarlauncher.ui.settings.VehicleSection(onOpen = { screen = Screen.VehicleSelect }) },
                    { com.rocha.jancarlauncher.ui.settings.TechnicalSection(onOpen = { techReturn = Screen.Settings; screen = Screen.TechPin }) },
                    { com.rocha.jancarlauncher.ui.settings.ShortcutSection(settings = settings, onOpenPicker = { id -> shortcutPickerId = id; screen = Screen.ShortcutPicker }) },
                    { com.rocha.jancarlauncher.ui.settings.MuseReportSection() },
                    { com.rocha.jancarlauncher.ui.settings.MusicResumeSection() },
                    { com.rocha.jancarlauncher.ui.settings.WheelKeysSection() },
                    { com.rocha.jancarlauncher.ui.settings.SettingsGroup("Sistema") },
                    { com.rocha.jancarlauncher.ui.settings.AndroidSettingsSection(onOpen = { actions.openSettings(SettingsActions.MAIN) }) },
                    { com.rocha.jancarlauncher.ui.settings.UpdateSection() },
                    { com.rocha.jancarlauncher.ui.settings.CrashReportSection() },
                ),
            )
            Screen.Off -> ScreenOffScreen(onWake = { screen = ScreenOffPolicy.afterWake(Screen.Off) })
            // Funções embutidas do tablet (quando o app da central não está instalado): rádio, música,
            // vídeo, galeria, arquivos e equalizador do Mya Car (ver ui/builtin).
            Screen.BuiltinRadio -> com.rocha.jancarlauncher.ui.builtin.RadioRoute(settings = settings, onBack = { screen = Screen.Home })
            Screen.BuiltinMusic -> com.rocha.jancarlauncher.ui.builtin.MusicRoute(onBack = { screen = Screen.Home })
            Screen.BuiltinVideo -> com.rocha.jancarlauncher.ui.builtin.VideoRoute(onBack = { screen = Screen.Home })
            Screen.BuiltinGallery -> com.rocha.jancarlauncher.ui.builtin.GalleryRoute(onBack = { screen = Screen.Home })
            Screen.BuiltinFiles -> com.rocha.jancarlauncher.ui.builtin.FilesRoute(onBack = { screen = Screen.Home })
            Screen.BuiltinEq -> com.rocha.jancarlauncher.ui.builtin.EqRoute(onBack = { screen = Screen.Home })
            Screen.ShortcutPicker -> com.rocha.jancarlauncher.ui.settings.ShortcutPickerRoute(
                settings = settings,
                shortcutId = shortcutPickerId ?: "radio",
                onBack = { screen = Screen.Settings },
            )
            // Muse dentro do Mya Car: janela interna (WebView), com "abrir no navegador" de reserva.
            Screen.Muse -> MuseRoute(
                onBack = { screen = museReturn },
                onOpenInBrowser = { actions.openMuseInBrowser() },
            )
            Screen.Spotify -> com.rocha.jancarlauncher.ui.spotify.SpotifyRoute(
                nowPlaying = nowPlaying,
                onBack = { screen = Screen.Home },
            )
            Screen.Drawer -> DrawerScreen(
                isDark = isDark,
                gateway = gateway,
                actions = actions,
                onBack = { screen = Screen.Home },
                hiddenEntries = hiddenDrawerIds,
            )
            }
        }
        // Botão flutuante de voz: pequeno e discreto, no canto de baixo; some nas Boas-vindas, na tela
        // apagada e na janela da Muse (lá ele cobriria o campo da conversa — o microfone é o da página).
        if (current != Screen.Welcome && current != Screen.Off && current != Screen.Muse) {
            VoiceMicFab(listening = voiceListening, onClick = ::startVoiceListen)
        }
        }
    }
    }
    }
}

private val ScreenSaver = Saver<Screen?, String>(
    save = { ScreenRestore.save(it) },
    restore = { ScreenRestore.restore(it) },
)

/**
 * Botão flutuante de microfone (controle por voz do próprio app): fica no canto inferior esquerdo de todas as telas
 * (menos Boas-vindas e tela apagada). Ouvindo, fica com a cor de destaque e o texto "Ouvindo…".
 */
@Composable
private fun VoiceMicFab(listening: Boolean, onClick: () -> Unit) {
    val c = com.rocha.jancarlauncher.ui.theme.JTheme.colors
    Box(Modifier.fillMaxSize().padding(start = 20.dp, bottom = 20.dp), contentAlignment = Alignment.BottomStart) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(56.dp).clip(CircleShape)
                    .background(if (listening) c.accent.copy(alpha = 0.25f) else c.surface)
                    .border(1.dp, if (listening) c.accent else c.surfaceBorder, CircleShape)
                    .clickable(onClickLabel = "Comando de voz") { onClick() },
                contentAlignment = Alignment.Center,
            ) {
                JIcon(JIcons.Mic, if (listening) c.accent else c.icon, 26.dp)
            }
            if (listening) BasicText("Ouvindo…", style = com.rocha.jancarlauncher.ui.theme.JancarType.chip.copy(color = c.accent))
        }
    }
}
