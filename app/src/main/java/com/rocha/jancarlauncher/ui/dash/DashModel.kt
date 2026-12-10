package com.rocha.jancarlauncher.ui.dash

import com.rocha.jancarlauncher.obd.BatteryAlert
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.can.Cabin
import com.rocha.jancarlauncher.can.CarState
import com.rocha.jancarlauncher.can.DashBoard
import com.rocha.jancarlauncher.can.Lights
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Regras do Painel (velocidade/RPM em estilo de painel esportivo). Faixas pensadas para o Palio Fire 1.0 16V:
 * ajuste só aqui se o corte de giro real for diferente.
 */
object DashModel {
    const val RPM_MAX = 7000

    /**
     * Modo de condução, trocado por um botão no Painel: define o ponto de troca de marcha. Dia a dia em 3000 rpm;
     * BRAVO no **torque máximo do motor Fire 1.0 16V, 4000 rpm** (94 Nm, fichas técnicas).
     * Só o modo bravo mostra a faixa amarela "SHIFT"; o dia a dia avisa só com cor.
     */
    enum class DriveMode(val label: String, val shiftRpm: Int, val shiftBanner: Boolean) {
        Daily("DIA A DIA", 3000, shiftBanner = false),
        Sport("BRAVO", 4000, shiftBanner = true);

        fun next(): DriveMode = entries[(ordinal + 1) % entries.size]

        companion object {
            /** Modo salvo nas preferências; ausente ou desconhecido = dia a dia. */
            fun fromName(name: String?): DriveMode = entries.firstOrNull { it.name == name } ?: Daily
        }
    }

    /** Quantos rpm antes do ponto de troca a barra e o número ficam âmbar ("chegando perto"). */
    const val SHIFT_APPROACH_RPM = 500

    enum class ShiftStage { None, Near, Shift }

    fun shiftStage(rpm: Float?, mode: DriveMode): ShiftStage = when {
        rpm == null -> ShiftStage.None
        rpm >= mode.shiftRpm -> ShiftStage.Shift
        rpm >= mode.shiftRpm - SHIFT_APPROACH_RPM -> ShiftStage.Near
        else -> ShiftStage.None
    }

    /** Segmentos da barra (200 rpm cada). */
    const val SEGMENTS = 35

    /** Valor desconhecido: um traço só (em fonte grande, "--" vira dois blocos soltos). */
    const val DASH = "—"

    private const val STEP = RPM_MAX.toFloat() / SEGMENTS
    private val ptBr = Locale.forLanguageTag("pt-BR")

    enum class Zone { Normal, Warn, Red }

    /** Quantos segmentos acendem; qualquer giro > 0 acende pelo menos 1 (marcha lenta aparece). */
    fun litSegments(rpm: Float?): Int {
        if (rpm == null || rpm <= 0f) return 0
        return floor(rpm / STEP).toInt().coerceIn(1, SEGMENTS)
    }

    /** Primeiro segmento cujo início é ≥ [rpm]. */
    fun segmentFor(rpm: Int): Int = ceil(rpm / STEP).toInt()

    /** Faixa do segmento [index] pelo giro em que ele começa, relativa ao ponto de troca do [mode]. */
    fun zone(index: Int, mode: DriveMode): Zone {
        val start = index * STEP
        return when {
            start >= mode.shiftRpm -> Zone.Red
            start >= mode.shiftRpm - SHIFT_APPROACH_RPM -> Zone.Warn
            else -> Zone.Normal
        }
    }

    fun speedText(speed: Float?): String = speed?.roundToInt()?.coerceIn(0, 999)?.toString() ?: DASH

    /** Arredonda a dezenas: o valor cru oscila a cada leitura e o número ficaria tremendo. */
    fun rpmText(rpm: Float?): String = rpm?.let { ((it / 10f).roundToInt() * 10).coerceAtLeast(0).toString() } ?: DASH

    /** Odômetro total em km com ponto de milhar; ≤ 0 = CAN sem dado (carro rodado nunca marca 0). */
    fun odoText(km: Int?): String = km?.takeIf { it > 0 }?.let { String.format(ptBr, "%,d", it) } ?: DASH

    /** Uma casa decimal com vírgula (combustível, temperatura). */
    fun valueText(value: Float?): String = value?.let { String.format(ptBr, "%.1f", it) } ?: DASH

    /** Aberturas do carro: `true` = aberta, `false` = fechada, `null` = sem dado. */
    data class Doors(
        val frontLeft: Boolean? = null,
        val frontRight: Boolean? = null,
        val rearLeft: Boolean? = null,
        val rearRight: Boolean? = null,
        val trunk: Boolean? = null,
        val hood: Boolean? = null,
    ) {
        private val all get() = listOf(frontLeft, frontRight, rearLeft, rearRight, trunk, hood)
        val anyOpen: Boolean get() = all.any { it == true }
        val known: Boolean get() = all.any { it != null }
    }

    /** O que o Painel mostra, já com a origem decidida. `null` = sem dado ("—"). */
    data class Reading(
        val speed: Float?,
        val rpm: Float?,
        val fuelLiters: Float?,
        val outsideTempC: Float?,
        val odoKm: Int?,
        val doors: Doors = Doors(),
        /** Fio de iluminação do chicote (GPIO, via ICar); validado no Fox. */
        val headlightOn: Boolean? = null,
        val turnLeft: Boolean? = null,
        val turnRight: Boolean? = null,
        /**
         * Farol de milha: bit FRONT_FOG da máscara de luzes do ICar. A caixa CAN (PQ) não manda; se a MCU manda
         * nesta central ainda **não foi testado** (teste no carro marcado para 2026-11-16). Sem dado = `null`.
         */
        val fogOn: Boolean? = null,
        /**
         * Farol baixo e alto: bits LOW_BEAM (7) e HIGH_BEAM (6) da máscara de luzes do ICar. Mesma situação do milha:
         * o app CAN lê esses bits da caixa mas não os repassa, então só chegam se a MCU os preencher (**não testado**;
         * o registro "luzes:" mostra no carro se algum bit muda). Sem dado = `null`.
         */
        val lowBeamOn: Boolean? = null,
        val highBeamOn: Boolean? = null,
    ) {
        /** Algum sinal de farol aceso: o fio do chicote ou um dos bits baixo/alto. */
        val anyHeadlight: Boolean get() = headlightOn == true || lowBeamOn == true || highBeamOn == true
    }

    /**
     * Ordem das fontes (variante Palio no tablet: sem central Jancar, sem CAN e sem ICar — só o OBD-II):
     * - Na central do Fox (testado em 2026-11-07) o ICar vem vazio e o CAN bus tem os dados, então o CAN
     *   vem primeiro e o ICar fica de reserva.
     * - No tablet o CAN e o ICar não existem: giro e velocidade vêm do OBD ([obd], PIDs 0C/0D); combustível,
     *   temperatura externa, hodômetro, portas, faróis e setas não existem no OBD e ficam sem dado ("—", e os
     *   indicadores somem da tela em vez de mostrar valor inventado).
     * `Int.MIN_VALUE` é "sem dado" no CAN.
     * - Velocidade: o app CAN descarta o 0 enquanto ele nunca mudou (`CanPopWind.isSpeedValid`); com
     *   RPM chegando, velocidade ausente é 0.
     * - Temperatura externa: o CAN entrega °C + 40 (74,5 contra 34,5 na tela original, ao mesmo tempo).
     * - Portas/porta-malas: `Cabin` do CAN (1 = aberta; testado: porta do motorista = 1). O protocolo PQ
     *   não manda o capô nem o cinto (o cinto fica sempre no valor padrão 1, por isso fica de fora).
     * - Setas/pisca-alerta: `Lights` do CAN (testado no Fox em 2026-11-13). Vem a posição da alavanca,
     *   fixa enquanto ligada (quem pisca é o `DashScreen`); o pisca-alerta chega como as duas setas = 1 e o campo
     *   `emergencyFlasher` nunca vem (fica Int.MIN_VALUE).
     * - Farol: fio do chicote lido pelo ICar (o CAN não expõe).
     * - Freio de mão e bateria: fora do Painel. O CAN não expõe nenhum dos dois, e o fio do freio de mão
     *   não está ligado nesta instalação (testado em 2026-11-07: nunca mudou).
     */
    fun reading(
        car: CarState, can: DashBoard?, cabin: Cabin? = null, lights: Lights? = null,
        obd: ObdClient.Live? = null,
    ): Reading {
        val canRpm = can?.rotationRate?.takeIf { it != Int.MIN_VALUE && it >= 0 }?.toFloat()
        val canSpeed = can?.speed?.takeIf { it != Int.MIN_VALUE && it >= 0 }?.toFloat()
            ?: if (canRpm != null) 0f else null
        // OBD só quando conectado: giro e velocidade do ELM327 (última fonte; sem CAN nem ICar, é a única).
        val obdConnected = obd?.status == ObdClient.Status.Connected
        val obdRpm = if (obdConnected) obd?.rpm else null
        val obdSpeed = if (obdConnected) obd?.speedKmh else null
        // Combustível 0 = a central ainda sem o dado (visto no carro em 2026-11-15 com o tanque não vazio): vira "—".
        val rawFuel = can?.fuel?.takeIf { it.isCanValue() && it > 0f }
        val rawTemp = can?.ambientTemp?.takeIf { it.isCanValue() }?.let { it - CAN_TEMP_OFFSET }
        // Quadro deslocado: logo após ligar o carro o app CAN pode ler o 0x41 um byte adiante (visto em 2026-11-15:
        // 689442 km, 182 L, 175 °C). Combustível ou temperatura impossíveis = hodômetro, combustível e temperatura
        // desse quadro descartados ("—" até chegar um quadro bom). O giro vem antes do trecho deslocado e fica.
        val shifted = (rawFuel != null && rawFuel > MAX_FUEL_LITERS) || (rawTemp != null && rawTemp !in TEMP_RANGE_C)
        val canFuel = rawFuel.takeUnless { shifted }
        val canTemp = rawTemp.takeUnless { shifted }
        return Reading(
            speed = canSpeed ?: car.speed ?: obdSpeed,
            rpm = canRpm ?: car.rpm ?: obdRpm,
            fuelLiters = canFuel ?: car.fuelLiters?.takeIf { it > 0f },
            outsideTempC = canTemp ?: car.outsideTempC,
            odoKm = can?.odo?.takeIf { it > 0 && !shifted },
            doors = Doors(
                frontLeft = cabin?.flDoorStatus.flag() ?: car.isDoorOpen(DOOR_FRONT_LEFT),
                frontRight = cabin?.frDoorStatus.flag() ?: car.isDoorOpen(DOOR_FRONT_RIGHT),
                rearLeft = cabin?.rlDoorStatus.flag() ?: car.isDoorOpen(DOOR_REAR_LEFT),
                rearRight = cabin?.rrDoorStatus.flag() ?: car.isDoorOpen(DOOR_REAR_RIGHT),
                trunk = cabin?.trunkStatus.flag() ?: car.isDoorOpen(DOOR_TRUNK),
                hood = cabin?.bonnetStatus.flag() ?: car.isDoorOpen(DOOR_HOOD),
            ),
            headlightOn = car.headlightOn,
            turnLeft = turn(lights?.leftDirectionIndicator, lights?.emergencyFlasher)
                ?: turn(car.isLightOn(LIGHT_TURN_LEFT), car.isLightOn(LIGHT_EMERGENCY)),
            turnRight = turn(lights?.rightDirectionIndicator, lights?.emergencyFlasher)
                ?: turn(car.isLightOn(LIGHT_TURN_RIGHT), car.isLightOn(LIGHT_EMERGENCY)),
            // Máscara negativa = sem dado (todos os bits em 1 acenderiam o farol de milha à toa).
            fogOn = lightBit(car.lightMask, LIGHT_FRONT_FOG),
            lowBeamOn = lightBit(car.lightMask, LIGHT_LOW_BEAM),
            highBeamOn = lightBit(car.lightMask, LIGHT_HIGH_BEAM),
        )
    }

    /** Bit [index] da máscara de luzes do ICar; máscara ausente ou negativa (tudo em 1) = sem dado. */
    private fun lightBit(mask: Int?, index: Int): Boolean? =
        mask?.takeIf { it >= 0 }?.let { (it shr index) and 1 == 1 }

    /**
     * Texto para o registro do app ("luzes: ..."): quais luzes a máscara do ICar e o fio do farol dizem acesas. Serve
     * para descobrir no carro se a MCU preenche os bits de milha, baixo e alto (ligar uma luz de cada vez).
     */
    fun lightsText(mask: Int?, headWire: Boolean?): String {
        val names = listOf(
            LIGHT_TURN_LEFT to "seta esq.", LIGHT_TURN_RIGHT to "seta dir.", LIGHT_MARKER to "lanterna",
            LIGHT_EMERGENCY to "pisca-alerta", LIGHT_FRONT_FOG to "milha", LIGHT_REAR_FOG to "neblina tras.",
            LIGHT_HIGH_BEAM to "ALTA", LIGHT_LOW_BEAM to "BAIXA",
        )
        val m = mask?.takeIf { it >= 0 }
        val on = if (m == null) "sem dado" else names.filter { (m shr it.first) and 1 == 1 }.joinToString(", ") { it.second }.ifEmpty { "nenhuma" }
        val bits = m?.let { " (0b" + Integer.toBinaryString(it).padStart(8, '0') + ")" }.orEmpty()
        val wire = when (headWire) { true -> "aceso"; false -> "apagado"; null -> "?" }
        return "mascara=$on$bits fio-do-farol=$wire"
    }

    /** Seta acesa pela própria seta ou pelo pisca-alerta; `null` só se nenhum dos dois chegou. */
    private fun turn(signal: Int?, hazard: Int?): Boolean? = turn(signal.flag(), hazard.flag())

    private fun turn(signal: Boolean?, hazard: Boolean?): Boolean? =
        if (signal == null && hazard == null) null else signal == true || hazard == true

    /** Valor do CAN: 1 = ligado/aberto, 0 = desligado/fechado, qualquer outro (Int.MIN_VALUE) = sem dado. */
    private fun Int?.flag(): Boolean? = when (this) {
        1 -> true
        0 -> false
        else -> null
    }

    // Índices do ICar (CarState.isDoorOpen / isLightOn).
    private const val DOOR_FRONT_LEFT = 0
    private const val DOOR_FRONT_RIGHT = 1
    private const val DOOR_REAR_LEFT = 2
    private const val DOOR_REAR_RIGHT = 3
    private const val DOOR_HOOD = 4
    private const val DOOR_TRUNK = 6
    private const val LIGHT_TURN_LEFT = 0
    private const val LIGHT_TURN_RIGHT = 1
    private const val LIGHT_MARKER = 2
    private const val LIGHT_EMERGENCY = 3
    private const val LIGHT_FRONT_FOG = 4
    private const val LIGHT_REAR_FOG = 5
    private const val LIGHT_HIGH_BEAM = 6
    private const val LIGHT_LOW_BEAM = 7

    /** Avisos do Painel; a faixa só aparece quando há algum. [red] = grave (vermelho), senão âmbar. */
    enum class Alert(val red: Boolean) {
        Shift(true), Overheat(true), BatteryNotCharging(true), DoorOpen(true), LowFuel(false), BatteryWeak(false),
    }

    /**
     * Saúde do motor pelo OBD (`obd/HealthMonitor`): avisos de bateria e de água, com os valores para o texto.
     * Nunca vira número fixo no Painel (decisão de 2026-11-07: Painel limpo, avisos só quando acontecem).
     */
    data class Health(
        val battery: BatteryAlert? = null,
        val overheat: Boolean = false,
        val coolantC: Float? = null,
        val batteryV: Float? = null,
    )

    /** Andando acima disto com porta aberta vira aviso vermelho (parado é normal). */
    const val DOOR_ALERT_KMH = 5f

    /** Quais estão abertas, por extenso (detalhe da faixa de aviso). */
    fun openDoorsText(d: Doors): String = listOfNotNull(
        "Motorista".takeIf { d.frontLeft == true },
        "Passageiro".takeIf { d.frontRight == true },
        "Traseira esq.".takeIf { d.rearLeft == true },
        "Traseira dir.".takeIf { d.rearRight == true },
        "Porta-malas".takeIf { d.trunk == true },
        "Capô".takeIf { d.hood == true },
    ).joinToString(", ")

    /** Reserva: a partir daqui avisa (rodar com o tanque no fim força a bomba de combustível). */
    const val LOW_FUEL_LITERS = 7f

    /** Avisos ativos, o mais grave primeiro; lista vazia = tudo bem, nada aparece. */
    fun alerts(r: Reading, mode: DriveMode = DriveMode.Daily, health: Health = Health()): List<Alert> = buildList {
        // Hora de trocar no modo bravo: vem antes de tudo enquanto durar (a tela mostra só ele).
        if (mode.shiftBanner && shiftStage(r.rpm, mode) == ShiftStage.Shift) add(Alert.Shift)
        if (health.overheat) add(Alert.Overheat)
        when (health.battery) {
            BatteryAlert.NotCharging -> add(Alert.BatteryNotCharging)
            else -> {}
        }
        if (r.doors.anyOpen && r.speed != null && r.speed >= DOOR_ALERT_KMH) add(Alert.DoorOpen)
        // 0 L costuma ser o CAN ainda sem leitura logo após a partida, não tanque vazio.
        if (r.fuelLiters != null && r.fuelLiters > 0f && r.fuelLiters <= LOW_FUEL_LITERS) add(Alert.LowFuel)
        if (health.battery == BatteryAlert.Weak) add(Alert.BatteryWeak)
    }

    private const val CAN_TEMP_OFFSET = 40f

    /** Tanque do Palio (48 L) com folga: acima disso a leitura é lixo. */
    private const val MAX_FUEL_LITERS = 55f

    /** Temperatura externa possível; fora disso a leitura é lixo. */
    private val TEMP_RANGE_C = -40f..70f

    private fun Float.isCanValue() = !isNaN() && this != Int.MIN_VALUE.toFloat()
}
