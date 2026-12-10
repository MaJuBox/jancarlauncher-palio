package com.rocha.jancarlauncher.obd

enum class Mark { Yes, No, Unknown }

data class SensorRow(val label: String, val mark: Mark)

/** Checklist dos sensores que o app usa, a partir dos PIDs que o carro disse suportar (0100/0120/0140). */
object SensorChecklist {
    fun rows(supported: Set<Int>, connected: Boolean, batteryV: Float?): List<SensorRow> {
        fun pid(label: String, pid: Int) =
            SensorRow(label, if (!connected) Mark.Unknown else if (pid in supported) Mark.Yes else Mark.No)
        return listOf(
            pid("Giro", ElmProtocol.RPM),
            pid("Velocidade", ElmProtocol.SPEED),
            pid("Ar admitido (MAF)", ElmProtocol.MAF),
            pid("Temperatura da água", ElmProtocol.COOLANT),
            pid("Etanol (%)", ElmProtocol.ETHANOL),
            // A tensão vem do adaptador (ATRV), não do carro: vale a leitura, não a lista de PIDs.
            SensorRow("Tensão da bateria", if (!connected) Mark.Unknown else if (batteryV != null) Mark.Yes else Mark.No),
        )
    }

    fun consumptionSummary(supported: Set<Int>, connected: Boolean): String = when {
        !connected -> "Consumo: —"
        ElmProtocol.MAF in supported -> "Consumo: pelo MAF"
        listOf(ElmProtocol.MAP, ElmProtocol.IAT, ElmProtocol.RPM).all { it in supported } -> "Consumo: pelo coletor"
        else -> "Consumo: indisponível"
    }
}
