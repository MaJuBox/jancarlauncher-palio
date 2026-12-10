package com.rocha.jancarlauncher.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.system.RingLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlin.coroutines.coroutineContext

/**
 * Leitor OBD-II pelo adaptador ELM327 Bluetooth pareado com a central (pedido do dono, 2026-11-13: média
 * instantânea e média da viagem no Painel). **Somente leitura**, só PIDs padrão ([ElmProtocol]).
 *
 * Fica conectado sempre que o launcher roda (escolha do dono: a média da viagem conta tudo até zerar). Enquanto
 * isso, outro app de OBD não consegue usar o adaptador (o ELM327 aceita uma conexão só).
 */
class ObdClient(context: Context, private val settings: SettingsStore, private val log: RingLog? = null) {
    enum class Status { Off, NoAdapter, Connecting, Connected, NoFuelData }

    data class Live(
        val status: Status = Status.Off,
        val adapter: String? = null,
        val speedKmh: Float? = null,
        val litersPerHour: Float? = null,
        val kmPerLiter: Float? = null,
        /** % de etanol informado pelo carro (PID 0x52); `null` = o carro não informa (vale a escolha do Painel). */
        val ethanolPercent: Float? = null,
        /** Temperatura da água do motor (PID 05), °C; `null` = o carro não informa ou ainda não leu. */
        val coolantC: Float? = null,
        /** Tensão da bateria pelo `ATRV` (pino 16 do conector), V; `null` = sem leitura. */
        val batteryV: Float? = null,
        /** Giro do motor (PID 0C), rpm; `null` = o carro não informa ou ainda não leu. */
        val rpm: Float? = null,
        /** Pedal do acelerador (PID 49, senão borboleta 11), 0..100% sem o repouso aprendido; `null` = o carro não informa. */
        val throttlePct: Float? = null,
        /** PIDs que o carro disse suportar (0100/0120/0140); vazio = ainda não conectou. */
        val supported: Set<Int> = emptySet(),
        /** Sensores extras lidos em rodízio (ver [ObdClient]): PID → valor; vazio = ainda não lidos. */
        val extra: Map<Int, Float> = emptyMap(),
        /** VIN (modo 09 PID 02); `null` = a ECU não informou. */
        val vin: String? = null,
        /** Freeze frame (modo 02) em texto; `null` = ainda não lido ou sem falha guardada. */
        val freezeFrame: String? = null,
        /** Por que não conecta (última falha); `null` = sem problema conhecido. */
        val problem: ObdProblem? = null,
    )

    /** Porta única do socket: o ciclo de leitura e os pedidos avulsos ([exclusive]) se revezam. */
    private val gate = ElmGate()

    /** Acorda a espera do laço (escolher, trocar ou reconectar agora). */
    private val nudge = Nudge()
    /** Adaptador escolhido na tela OBD Cliente (endereço, nome); `null` = vale o nome ([AdapterChoice.OBD_NAME]). */
    @Volatile private var chosen: Pair<String, String?>? = null
    /** O próprio "reconectar" derrubou o socket: a queda seguinte não é um problema do adaptador. */
    @Volatile private var userReset = false
    /** A linha "tentando conectar" do registro sai uma vez por rodada de falhas (o laço tenta a cada 10 s); o logcat a cada tentativa. */
    @Volatile private var attemptLogged = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var blend = FuelModel.Blend.Gasolina

    private val _live = MutableStateFlow(Live())
    val live: StateFlow<Live> = _live
    private val _trip = MutableStateFlow(Trip())
    val trip: StateFlow<Trip> = _trip

    /** Viagens por ligada do carro: a atual (ao vivo) e o aviso de viagem fechada (o `JancarApp` guarda). */
    private val recorder = TripRecorder()
    private val _currentTrip = MutableStateFlow<TripRecord?>(null)
    val currentTrip: StateFlow<TripRecord?> = _currentTrip
     var onTripFinished: ((TripRecord) -> Unit)? = null

    private fun finish(closed: TripRecord?) {
        if (closed != null) {
            log?.add("obd", "viagem fechada: %.1f km, %.2f L".format(closed.km, closed.liters))
            runCatching { onTripFinished?.invoke(closed) }
        }
        _currentTrip.value = recorder.current
    }

    /** Chamado no thread principal pelo AppRoot. */
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            val (l, k, e) = settings.trip.first()
            _trip.value = Trip(l, k, e)
            launch { settings.fuelBlend.collect { blend = FuelModel.Blend.fromName(it) } }
            chosen = settings.obdAdapter.first() // antes do 1º laço: senão o primeiro achado seria pelo nome
            launch { settings.obdAdapter.collect { chosen = it } }
            loop()
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        closeSocket()
        persistTrip()
        _live.value = Live()
    }

    fun resetTrip() {
        _trip.value = Trip()
        persistTrip()
    }

    private fun persistTrip() {
        val t = _trip.value
        scope.launch { settings.setTrip(t.liters, t.km, t.ethanolLiters) }
    }

    private suspend fun loop() {
        while (coroutineContext.isActive) {
            finish(recorder.tick(SystemClock.elapsedRealtime()))
            val (device, missing) = findAdapter()
            if (device == null) {
                _live.value = Live(Status.NoAdapter, problem = missing)
                nudge.wait(30_000)
                continue
            }
            val name = deviceName(device)
            Log.i(TAG, "OBD: tentando conectar em ${name ?: device.address} (${device.address})")
            if (!attemptLogged) { attemptLogged = true; log?.add("obd", "tentando conectar em ${name ?: device.address}") }
            _live.value = Live(Status.Connecting, name)
            var problem: ObdProblem? = null
            try {
                session(device, name)
            } catch (e: Exception) {
                Log.w(TAG, "OBD: ${e.javaClass.simpleName}: ${e.message}")
                val byUser = userReset
                userReset = false
                problem = ObdProblem.afterFailure(e, byUser)
                log?.add("obd", if (byUser) "reconectando" else "caiu: ${e.javaClass.simpleName}: ${e.message} (${problem?.text()})")
            } finally {
                closeSocket()
                persistTrip()
                recorder.disconnected(SystemClock.elapsedRealtime(), System.currentTimeMillis())
            }
            _live.value = Live(Status.Connecting, name, problem = problem)
            nudge.wait(10_000)
        }
    }

    /** Adaptador escolhido na tela OBD Cliente: salva, derruba a conexão atual e reconecta já. */
    fun choose(address: String, name: String?) {
        log?.add("obd", "adaptador escolhido: ${name ?: address}")
        scope.launch { settings.setObdAdapter(address, name) }
        chosen = address to name
        reconnectNow(quiet = true)
    }

    /** Esquece a escolha (volta a achar pelo nome) e reconecta já. */
    fun forget() {
        log?.add("obd", "escolha do adaptador apagada")
        scope.launch { settings.clearObdAdapter() }
        chosen = null
        reconnectNow(quiet = true)
    }

    /** Derruba a conexão atual (se houver) e tenta de novo agora, sem esperar os 10–30 s. */
    fun reconnectNow(quiet: Boolean = false) {
        if (!quiet) log?.add("obd", "reconectar agora")
        userReset = socket != null
        closeSocket()
        nudge.poke()
    }

    /** ELM327 pareado: o escolhido (por endereço) ou, sem escolha, pelo nome. Sem aparelho = o motivo. */
    @SuppressLint("MissingPermission")
    private fun findAdapter(): Pair<BluetoothDevice?, ObdProblem?> = try {
        @Suppress("DEPRECATION")
        val bt = BluetoothAdapter.getDefaultAdapter()
        if (bt == null || !bt.isEnabled) null to ObdProblem.BluetoothOff
        else {
            val devices = bt.bondedDevices.orEmpty().toList()
            when (val pick = AdapterChoice.pick(chosen?.first, devices.map { Found(deviceName(it), it.address, true) })) {
                is AdapterChoice.Pick.Use -> devices.first { it.address == pick.device.address } to null
                is AdapterChoice.Pick.Missing -> null to pick.problem
            }
        }
    } catch (e: SecurityException) {
        Log.w(TAG, "OBD: sem permissão de Bluetooth: ${e.message}")
        null to ObdProblem.NoPermission
    }

    @SuppressLint("MissingPermission")
    private fun deviceName(d: BluetoothDevice): String? = try { d.name } catch (_: SecurityException) { null }

    @SuppressLint("MissingPermission")
    private suspend fun session(device: BluetoothDevice, name: String?) {
        val s = device.createRfcommSocketToServiceRecord(SPP)
        socket = s
        @Suppress("DEPRECATION")
        runCatching { BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery() }
        ConnectGuard.run(onTimeout = { runCatching { s.close() } }) { s.connect() }
        val io = ElmIo(s.inputStream, s.outputStream)
        for (cmd in ElmProtocol.INIT) io.send(cmd, if (cmd == "ATZ") 2_500 else 1_200)

        // Só usa o que o carro diz que tem (0100 / 0120 / 0140).
        val supported = mutableSetOf<Int>()
        for (base in listOf(ElmProtocol.PIDS_01_20, ElmProtocol.PIDS_21_40, ElmProtocol.PIDS_41_60)) {
            if (base != 0 && base !in supported) break
            ElmProtocol.parse(io.send(ElmProtocol.request(base), 6_000), base, 4)
                ?.let { supported += ElmProtocol.supported(it, base) }
        }
        Log.i(TAG, "OBD conectado em $name; PIDs: ${supported.sorted().joinToString { "%02X".format(it) }}")
        log?.add("obd", "conectado em $name")
        attemptLogged = false

        // VIN e freeze frame: uma vez por sessão, sem travar nada (a ECU do Palio pode não informar — tudo bem).
        var vin: String? = null
        var freezeFrame: String? = null
        runCatching {
            vin = ElmProtocol.parseVin(io.send("0902", 6_000))
            if (vin != null) log?.add("obd", "VIN: $vin")
        }
        runCatching {
            val ffDtc = ElmProtocol.parseMode(io.send("0202", 6_000), mode = 2, pid = 0x02, bytes = 2)
                ?.takeIf { it[0] != 0 || it[1] != 0 }?.let { Dtc.code(it[0], it[1]) }
            val ffValues = mutableMapOf<Int, Float>()
            for (pid in listOf(0x05, 0x0C, 0x0D, 0x0F)) {
                if (pid !in supported) continue
                val info = PidCatalog.find(pid) ?: continue
                ElmProtocol.parseMode(io.send("02%02X".format(pid), 6_000), mode = 2, pid = pid, bytes = info.bytes)
                    ?.let(info::decode)?.let { ffValues[pid] = it }
            }
            if (ffDtc != null || ffValues.isNotEmpty()) freezeFrame = ElmProtocol.freezeFrameText(ffDtc, ffValues)
        }

        val useMaf = ElmProtocol.MAF in supported
        val useMap = !useMaf && listOf(ElmProtocol.MAP, ElmProtocol.IAT, ElmProtocol.RPM).all { it in supported }
        val hasEthanol = ElmProtocol.ETHANOL in supported
        val hasCoolant = ElmProtocol.COOLANT in supported

        val hasRpm = ElmProtocol.RPM in supported
        val throttlePid = listOf(ElmProtocol.PEDAL, ElmProtocol.THROTTLE).firstOrNull { it in supported }
        val restLearner = com.rocha.jancarlauncher.ui.dash.RestLearner()
        var throttle: Float? = null

        // Sensores extras: todos os PIDs padrão que a ECU suporta e que o laço rápido não lê — um por ciclo, em
        // rodízio (a tela de diagnóstico e o relatório mostram estes valores).
        val fastPids = setOf(
            ElmProtocol.RPM, ElmProtocol.SPEED, ElmProtocol.COOLANT, ElmProtocol.MAP, ElmProtocol.IAT,
            ElmProtocol.MAF, ElmProtocol.ETHANOL, ElmProtocol.THROTTLE, ElmProtocol.PEDAL,
        )
        val extraPids = PidCatalog.all.filter { it.pid in supported && it.pid !in fastPids }
        val extraValues = mutableMapOf<Int, Float>()
        var extraIndex = 0

        var last = SystemClock.elapsedRealtime()
        var lastPersist = last
        var lastEthanolRead = 0L
        var ethanol: Float? = null
        var coolant: Float? = null
        var lastCoolantRead = 0L
        var battery: Float? = null
        var lastBatteryRead = 0L
        var rpm: Float? = null
        var lastRpmRead = 0L
        var misses = 0
        gate.link = io
        try {
            while (coroutineContext.isActive) {
                // Um ciclo inteiro de cada vez na porta: a leitura de falhas espera o fim do ciclo.
                gate.use { link ->
                    fun read(pid: Int, bytes: Int) = ElmProtocol.parse(link.send(ElmProtocol.request(pid)), pid, bytes)
                    val speed = read(ElmProtocol.SPEED, 1)?.let(ElmProtocol::speed)
                    val air = when {
                        useMaf -> read(ElmProtocol.MAF, 2)?.let(ElmProtocol::mafGramsPerSecond)
                        useMap -> {
                            val map = read(ElmProtocol.MAP, 1)?.let(ElmProtocol::manifoldPressure)
                            val iat = read(ElmProtocol.IAT, 1)?.let(ElmProtocol::intakeTemp)
                            rpm = read(ElmProtocol.RPM, 2)?.let(ElmProtocol::rpm)
                            val r = rpm
                            if (map != null && iat != null && r != null) FuelModel.airFromManifold(map, iat, r) else null
                        }
                        else -> null
                    }
                    val now = SystemClock.elapsedRealtime()
                    if (hasEthanol && now - lastEthanolRead > 30_000) {
                        ethanol = read(ElmProtocol.ETHANOL, 1)?.let(ElmProtocol::ethanolPercent) ?: ethanol
                        lastEthanolRead = now
                    }
                    // Temperatura da água muda devagar: a cada 2 s basta.
                    if (hasCoolant && now - lastCoolantRead > 2_000) {
                        coolant = read(ElmProtocol.COOLANT, 1)?.let(ElmProtocol::coolantTemp) ?: coolant
                        lastCoolantRead = now
                    }
                    // Giro: no MAP já vem a cada ciclo; senão, a cada 1 s (aviso de bateria precisa saber se o motor roda).
                    if (!useMap && hasRpm && now - lastRpmRead > 1_000) {
                        rpm = read(ElmProtocol.RPM, 2)?.let(ElmProtocol::rpm)
                        lastRpmRead = now
                    }
                    // Acelerador a cada ciclo; o repouso do pedal é aprendido (o do VW não zera).
                    if (throttlePid != null) {
                        val raw = read(throttlePid, 1)?.let(ElmProtocol::percent)
                        throttle = com.rocha.jancarlauncher.ui.dash.ThrottleModel.normalize(raw, restLearner.update(raw))
                    }
                    // Bateria (ATRV) a cada 5 s.
                    if (now - lastBatteryRead > 5_000) {
                        val v = ElmProtocol.parseVoltage(link.send(ElmProtocol.VOLTAGE))?.plus(ElmProtocol.ATRV_OFFSET_V)
                        if ((v == null) != (battery == null)) log?.add("obd", if (v == null) "tensão sumiu" else "tensão %.1f V".format(v))
                        battery = v
                        lastBatteryRead = now
                    }
                    // Um sensor extra por ciclo, em rodízio.
                    if (extraPids.isNotEmpty()) {
                        val info = extraPids[extraIndex % extraPids.size]
                        extraIndex++
                        read(info.pid, info.bytes)?.let(info::decode)?.let { extraValues[info.pid] = it }
                    }
                    // Sem resposta seguida (ignição desligada, adaptador travado): cai para reconectar.
                    misses = if (speed == null) misses + 1 else 0
                    if (misses >= 8) throw IllegalStateException("sem resposta do carro")

                    val lph = air?.let { FuelModel.litersPerHour(it, ethanol?.div(100f) ?: blend.ethanol) }
                    val dt = (now - last) / 1000.0
                    last = now
                    if (lph != null && speed != null) _trip.value = _trip.value.add(lph, speed, dt, ethanol?.div(100f) ?: blend.ethanol)
                    finish(recorder.sample(now, System.currentTimeMillis(), speed, lph, ethanol?.div(100f) ?: blend.ethanol, dt, rpm, coolant, battery))
                    _live.value = Live(
                        status = if (useMaf || useMap) Status.Connected else Status.NoFuelData,
                        adapter = name,
                        speedKmh = speed,
                        litersPerHour = lph,
                        kmPerLiter = if (lph != null && speed != null) FuelModel.kmPerLiter(speed, lph) else null,
                        ethanolPercent = ethanol,
                        coolantC = coolant,
                        batteryV = battery,
                        rpm = rpm,
                        throttlePct = throttle,
                        supported = supported,
                        extra = extraValues.toMap(),
                        vin = vin,
                        freezeFrame = freezeFrame,
                    )
                    if (now - lastPersist > 15_000) { persistTrip(); lastPersist = now }
                }
                delay(250)
            }
        } finally {
            gate.link = null
        }
    }

    /**
     * Pedido avulso ao adaptador (ex.: leitura de falhas), entre dois ciclos de leitura, sem segunda conexão.
     * `null` = OBD desconectado.
     */
    /** Lê um PID padrão pela porta exclusiva (a tela "Sensores ao vivo" lê um de cada vez para o ciclo do Painel continuar). */
    suspend fun readPid(info: PidInfo): Float? =
        exclusive { ElmProtocol.parse(it.send(ElmProtocol.request(info.pid)), info.pid, info.bytes)?.let(info::decode) }

    suspend fun <T> exclusive(block: (ElmLink) -> T): T? = kotlinx.coroutines.withContext(Dispatchers.IO) { gate.use(block) }

    /** Lê as falhas do carro (só leitura). Desconectado = resultado com erro, sem códigos. */
    suspend fun scan(): ScanResult {
        val now = System.currentTimeMillis()
        val r = exclusive { Scanner.run(it, now) } ?: ScanResult(now, null, emptyList(), emptyList(), null, "OBD não conectado")
        log?.add("obd", "falhas: luz=${r.mil?.milOn} c=${r.confirmed} p=${r.pending} x=${r.permanent} erro=${r.error}")
        return r
    }

    /**
     * Leitura técnica completa do Modo Técnico (etapas 5–6 do PROJETO-MYA-CAR.md): protocolo, falhas (03/07/0A),
     * freeze frame, prontidão (0101) e sensores. Só leitura — nada aqui apaga códigos. `null` = OBD desconectado.
     * O protocolo (`ATDP`) que falhar vira `null` no resultado, sem derrubar o resto da leitura; a leitura de falhas
     * que parar no meio fica em [TechnicalScan.error], com o que já tinha lido.
     */
    suspend fun technicalScan(): TechnicalScan? {
        val now = System.currentTimeMillis()
        return exclusive { link ->
            val protocol = runCatching { link.send("ATDP", 3_000) }.getOrNull()
                ?.replace(">", "")?.replace("\r", " ")?.replace("\n", " ")?.trim()
                ?.takeIf { it.isNotEmpty() && !it.contains("?") && !it.contains("ERROR", ignoreCase = true) }
            val scan = Scanner.run(link, now)
            val freezeFrame = readFreezeFrame(link)
            val readiness = runCatching { ReadinessParser.parseRaw(link.send("0101")) }.getOrNull()
            val sensors = readMainSensors(link)
            log?.add(
                "obd",
                "diagnóstico técnico: protocolo=${protocol ?: "?"} luz=${scan.mil?.milOn} " +
                    "c=${scan.confirmed} p=${scan.pending} x=${scan.permanent} erro=${scan.error}",
            )
            TechnicalScan(
                wallMs = now,
                protocol = protocol,
                mil = scan.mil,
                confirmed = scan.confirmed,
                pending = scan.pending,
                permanent = scan.permanent,
                freezeFrame = freezeFrame,
                readiness = readiness,
                sensors = sensors,
                error = scan.error,
            )
        }
    }

    /**
     * Limpeza controlada de códigos (modo 04), só dentro do Modo Técnico e só depois da confirmação explícita do
     * mecânico na tela (esta função nunca é chamada sozinha). Fluxo: exige o carro parado, envia `04`, espera 1 s e
     * faz nova leitura para comparar com [preScan]. Nunca apaga automaticamente; nunca apaga sem [preScan] salvo
     * antes (o diagnóstico anterior é guardado pelo histórico antes de a tela chamar isto).
     *
     * [ClearResult.after] é a nova leitura (`null` só se o OBD caiu no meio); se a nova leitura parou no meio, o
     * resultado é [ClearOutcome.ADAPTER_FAILED] com a leitura parcial em `after`, para a tela mostrar o que leu.
     */
    suspend fun clearFaultCodes(preScan: ScanResult): ClearResult {
        val speed = live.value.speedKmh
        if (!ScanGate.allowed(speed)) {
            val message = if (speed == null) {
                "Sem leitura de velocidade — não é possível confirmar que o carro está parado"
            } else {
                "Carro em movimento — pare o veículo"
            }
            return ClearResult(ClearOutcome.ADAPTER_FAILED, preScan, null, message)
        }
        val accepted = exclusive { link -> DtcClear.parseClearResponse(link.send("04", 6_000)) }
            ?: return ClearResult(ClearOutcome.ADAPTER_FAILED, preScan, null, "OBD não conectado")
        if (!accepted) {
            log?.add("obd", "limpeza modo 04: ECU não aceitou")
            return ClearResult(ClearOutcome.ECU_REFUSED, preScan, null, "A ECU não aceitou apagar os códigos")
        }
        delay(1_000)
        val after = exclusive { link -> Scanner.run(link, System.currentTimeMillis()) }
            ?: return ClearResult(ClearOutcome.ADAPTER_FAILED, preScan, null, "OBD desconectou durante a nova leitura")
        if (after.error != null) {
            log?.add("obd", "limpeza modo 04: nova leitura incompleta (${after.error})")
            return ClearResult(
                ClearOutcome.ADAPTER_FAILED, preScan, after,
                "A nova leitura não foi concluída — leia as falhas de novo para conferir",
            )
        }
        val beforeCodes = (preScan.confirmed + preScan.pending).toSet()
        val afterCodes = (after.confirmed + after.pending).toSet()
        val stillPresent = beforeCodes intersect afterCodes
        val permanentStill = preScan.permanent.orEmpty().toSet() intersect after.permanent.orEmpty().toSet()
        val outcome = when {
            stillPresent.isNotEmpty() -> ClearOutcome.STILL_PRESENT
            permanentStill.isNotEmpty() -> ClearOutcome.PERMANENT
            else -> ClearOutcome.CLEARED
        }
        val message = when (outcome) {
            ClearOutcome.CLEARED -> "Códigos apagados — nenhum dos códigos anteriores apareceu na nova leitura"
            ClearOutcome.STILL_PRESENT -> "Códigos que continuam: ${stillPresent.sorted().joinToString(", ")}"
            ClearOutcome.PERMANENT -> "Código permanente: ${permanentStill.sorted().joinToString(", ")} — não sai com a limpeza comum"
            else -> ""
        }
        log?.add("obd", "limpeza modo 04: $outcome")
        return ClearResult(outcome, preScan, after, message)
    }

    /** Freeze frame (modo 02): o código que disparou + água, giro, velocidade e ar admitido — mesma lógica da [session]. */
    private fun readFreezeFrame(link: ElmLink): String? {
        return runCatching {
            val ffDtc = ElmProtocol.parseMode(link.send("0202", 6_000), mode = 2, pid = 0x02, bytes = 2)
                ?.takeIf { it[0] != 0 || it[1] != 0 }?.let { Dtc.code(it[0], it[1]) }
            val supported = live.value.supported
            val ffValues = mutableMapOf<Int, Float>()
            // Sem a lista de PIDs suportados ainda (laço não leu), tenta os 4 do mesmo jeito: sem resposta, `null`.
            val pids = if (supported.isEmpty()) listOf(0x05, 0x0C, 0x0D, 0x0F)
            else listOf(0x05, 0x0C, 0x0D, 0x0F).filter { it in supported }
            for (pid in pids) {
                val info = PidCatalog.find(pid) ?: continue
                ElmProtocol.parseMode(link.send("02%02X".format(pid), 6_000), mode = 2, pid = pid, bytes = info.bytes)
                    ?.let(info::decode)?.let { ffValues[pid] = it }
            }
            if (ffDtc != null || ffValues.isNotEmpty()) ElmProtocol.freezeFrameText(ffDtc, ffValues) else null
        }.getOrNull()
    }

    /** Sensores principais lidos agora (por cima do que o laço já tem em `live.extra`); só os que a ECU respondeu. */
    private fun readMainSensors(link: ElmLink): Map<Int, Float> {
        val out = live.value.extra.toMutableMap()
        for (pid in MAIN_SENSOR_PIDS) {
            val info = PidCatalog.find(pid) ?: continue
            runCatching {
                ElmProtocol.parse(link.send(ElmProtocol.request(pid)), pid, info.bytes)
                    ?.let(info::decode)?.let { out[pid] = it }
            }
        }
        return out
    }

    private fun closeSocket() {
        runCatching { socket?.close() }
        socket = null
    }

    /** Envia um comando ao ELM e lê até o prompt '>' (ou o tempo acabar). */
    private class ElmIo(private val input: InputStream, private val output: OutputStream) : ElmLink {
        override fun send(cmd: String, timeoutMs: Long): String {
            while (input.available() > 0) input.read() // descarta sobra de resposta anterior
            output.write("$cmd\r".toByteArray())
            output.flush()
            val sb = StringBuilder()
            val end = SystemClock.elapsedRealtime() + timeoutMs
            while (SystemClock.elapsedRealtime() < end) {
                if (input.available() > 0) {
                    val c = input.read()
                    if (c < 0) break
                    if (c.toChar() == '>') break
                    sb.append(c.toChar())
                } else {
                    Thread.sleep(10)
                }
            }
            return sb.toString()
        }

    }

    companion object {
        private const val TAG = "ObdClient"
        private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        /** PIDs principais que o diagnóstico técnico lê na hora (carga, água, MAP, giro, velocidade, ar, MAF,
         * borboleta, nível de combustível e tensão do módulo). */
        private val MAIN_SENSOR_PIDS = listOf(0x04, 0x05, 0x0B, 0x0C, 0x0D, 0x0F, 0x10, 0x11, 0x2F, 0x42)
    }
}
