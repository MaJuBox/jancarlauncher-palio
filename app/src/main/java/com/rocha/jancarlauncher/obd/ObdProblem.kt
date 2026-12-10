package com.rocha.jancarlauncher.obd

/** Por que o OBD não conecta (mostrado na tela OBD Cliente e no Painel). */
enum class ObdProblem {
    BluetoothOff, NoPermission, NoAdapterChosen, NotPaired, Unreachable, Busy, NoAnswer;

    fun text(): String = when (this) {
        BluetoothOff -> "Bluetooth desligado"
        NoPermission -> "Sem permissão de Bluetooth"
        NoAdapterChosen -> "Nenhum adaptador OBD escolhido"
        NotPaired -> "Adaptador escolhido não está pareado"
        Unreachable -> "Adaptador fora de alcance (carro desligado?)"
        Busy -> "Adaptador ocupado por outro app"
        NoAnswer -> "O carro não respondeu (ignição desligada?)"
    }

    companion object {
        /** Falha da sessão: some (`null`) se foi o próprio "reconectar" que derrubou o socket. */
        fun afterFailure(e: Throwable, userRequested: Boolean): ObdProblem? = if (userRequested) null else fromError(e)

        fun fromError(e: Throwable): ObdProblem = when {
            e is SecurityException -> NoPermission
            e is IllegalStateException && e.message?.contains("sem resposta") == true -> NoAnswer
            e.message?.contains("busy", ignoreCase = true) == true -> Busy
            else -> Unreachable
        }
    }
}
