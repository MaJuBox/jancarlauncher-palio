package com.rocha.jancarlauncher.obd

/** Um aparelho Bluetooth (pareado ou achado na busca). [name] pode ser `null` (o Android nem sempre informa). */
data class Found(val name: String?, val address: String, val bonded: Boolean) {
    val looksObd: Boolean get() = name?.let { AdapterChoice.OBD_NAME.containsMatchIn(it) } == true
    val title: String get() = name ?: address
}

/** Regras puras de escolha e ordenação do adaptador OBD (sem Bluetooth, testáveis na JVM). */
object AdapterChoice {
    /** Nomes comuns de adaptadores ELM327. */
    val OBD_NAME = Regex("OBD|ELM|V-?LINK|VEEPEAK|KONNWEI|VGATE|ICAR|CAR SCANNER", RegexOption.IGNORE_CASE)

    sealed interface Pick {
        data class Use(val device: Found) : Pick
        data class Missing(val problem: ObdProblem) : Pick
    }

    /** O escolhido (por endereço) ganha sempre; sem escolha, o primeiro pareado cujo nome parece OBD. */
    fun pick(chosenAddress: String?, bonded: List<Found>): Pick {
        if (chosenAddress != null) {
            return bonded.firstOrNull { it.address == chosenAddress }?.let { Pick.Use(it) }
                ?: Pick.Missing(ObdProblem.NotPaired)
        }
        return bonded.firstOrNull { it.looksObd }?.let { Pick.Use(it) } ?: Pick.Missing(ObdProblem.NoAdapterChosen)
    }

    /** Escolhido, "parece OBD" (pareado antes), pareados, o resto; sem nome no fim do seu grupo. */
    fun order(found: List<Found>, chosenAddress: String?): List<Found> {
        fun rank(f: Found) = when {
            f.address == chosenAddress -> 0
            f.looksObd && f.bonded -> 1
            f.looksObd -> 2
            f.bonded -> 3
            else -> 4
        }
        return found.sortedWith(compareBy<Found>({ rank(it) }, { it.name == null }))
    }

    /** Busca desligada com o carro em movimento; velocidade desconhecida (OBD desconectado) pode. */
    fun canSearch(obdSpeedKmh: Float?): Boolean = obdSpeedKmh == null || ScanGate.allowed(obdSpeedKmh)
}
