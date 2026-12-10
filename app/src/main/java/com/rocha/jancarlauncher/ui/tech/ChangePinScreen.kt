package com.rocha.jancarlauncher.ui.tech

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rocha.jancarlauncher.security.PinStore

/**
 * Troca do PIN da área técnica: PIN atual + novo PIN duas vezes. Nada aparece em texto claro
 * ([TechTextField] com `password = true`); o PIN nunca é registrado em log nem mostrado em tela.
 */
@Composable
fun ChangePinRoute(pinStore: PinStore, onBack: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf(false) }

    TechScreen(title = "ALTERAR PIN", onBack = onBack) {
        TechCard {
            TechCaption("PIN ATUAL")
            TechTextField(current, { current = it }, "PIN atual", password = true)
            TechCaption("NOVO PIN (4 A 8 CARACTERES)")
            TechTextField(newPin, { newPin = it }, "Novo PIN", password = true)
            TechCaption("CONFIRMAR O NOVO PIN")
            TechTextField(confirm, { confirm = it }, "Novo PIN de novo", password = true)
            message?.let { TechBody(it, strong = true) }
            TechButton(
                "TROCAR PIN",
                onClick = {
                    ok = false
                    message = when {
                        current.isEmpty() || newPin.isEmpty() || confirm.isEmpty() ->
                            "Preencha os três campos."
                        newPin.length !in PinStore.MIN_PIN_LEN..PinStore.MAX_PIN_LEN ->
                            "O novo PIN precisa ter de ${PinStore.MIN_PIN_LEN} a ${PinStore.MAX_PIN_LEN} caracteres."
                        newPin != confirm ->
                            "Os dois campos do novo PIN não são iguais."
                        pinStore.isLockedOut() ->
                            "Bloqueado por tentativas erradas — espere ${pinStore.remainingLockoutSeconds()} s para tentar de novo."
                        pinStore.changePin(current, newPin) -> {
                            ok = true
                            current = ""
                            newPin = ""
                            confirm = ""
                            "PIN trocado. Use o novo PIN na próxima entrada."
                        }
                        else -> "PIN atual errado. Confira e tente de novo."
                    }
                },
                accent = true,
                enabled = current.isNotEmpty() && newPin.isNotEmpty() && confirm.isNotEmpty(),
            )
            if (ok) TechBody("Anote o novo PIN num lugar seguro — sem ele, a área técnica fica trancada.")
        }
    }
}
