package com.rocha.jancarlauncher.ui.tech

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.security.PinAttempts
import com.rocha.jancarlauncher.security.PinStore
import kotlinx.coroutines.delay

/**
 * Entrada do Modo Técnico: pede o PIN. Teclado numérico na tela (0–9 + apagar); o digitado só aparece como pontos —
 * o PIN nunca aparece em texto claro, nem aqui. Mostra as tentativas restantes e, bloqueado, a contagem até liberar.
 *
 * O PIN inicial tem letras (`mya123`, ver PROJETO-MYA-CAR.md §4) e o teclado numérico não as digita: por isso há
 * também um campo mascarado para digitar o PIN com o teclado do sistema. Depois que o mecânico troca o PIN por um
 * só de números, o teclado da tela basta.
 */
@Composable
fun TechnicalPinRoute(pinStore: PinStore, onUnlocked: () -> Unit, onBack: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var attemptsLeft by remember { mutableStateOf(pinStore.remainingAttempts()) }
    // Contagem do bloqueio, atualizada a cada segundo enquanto estiver bloqueado.
    var lockSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            lockSeconds = pinStore.remainingLockoutSeconds()
            delay(1_000)
        }
    }
    val locked = lockSeconds > 0

    fun tryUnlock() {
        if (pin.isEmpty() || locked) return
        if (pinStore.verify(pin)) {
            TechnicalSession.unlock()
            onUnlocked()
        } else {
            pin = ""
            attemptsLeft = pinStore.remainingAttempts()
            error = if (pinStore.isLockedOut()) {
                "Muitas tentativas erradas. Espere o bloqueio acabar para tentar de novo."
            } else {
                "PIN errado. Restam $attemptsLeft tentativa(s)."
            }
        }
    }

    TechScreen(title = "MODO TÉCNICO", onBack = onBack) {
        TechCard {
            TechCaption("PIN DE ACESSO")
            TechBody("Digite o PIN da área técnica. Só mecânicos autorizados entram aqui.")
            // Pontos no lugar dos caracteres: o PIN nunca aparece em texto claro.
            BasicText(
                text = if (pin.isEmpty()) "— — — —" else "● ".repeat(pin.length).trim(),
                style = com.rocha.jancarlauncher.ui.theme.JancarType.h1.copy(
                    color = com.rocha.jancarlauncher.ui.theme.JTheme.colors.fg,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            TechTextField(
                value = pin,
                onValueChange = { if (it.length <= PinStore.MAX_PIN_LEN) pin = it },
                placeholder = "ou digite o PIN com o teclado",
                password = true,
                keyboardType = KeyboardType.Password,
            )
            error?.let { TechBody(it, strong = true) }
            if (locked) {
                TechBody(
                    "Bloqueado por tentativas erradas — libera em ${formatLockSeconds(lockSeconds)}.",
                    strong = true,
                )
            } else if (attemptsLeft < PinAttempts.MAX_FAILURES) {
                TechBody("Restam $attemptsLeft tentativa(s) antes do bloqueio de 5 minutos.")
            }
        }
        TechCard {
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                keys.chunked(3).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { key ->
                            when {
                                key.isEmpty() -> TechButton("", {}, Modifier.weight(1f), enabled = false)
                                key == "⌫" -> TechButton("APAGAR", { pin = pin.dropLast(1) }, Modifier.weight(1f), enabled = pin.isNotEmpty() && !locked)
                                else -> TechButton(
                                    key,
                                    { if (pin.length < PinStore.MAX_PIN_LEN) pin += key },
                                    Modifier.weight(1f).heightIn(min = 64.dp),
                                    enabled = !locked,
                                )
                            }
                        }
                    }
                }
            }
            TechButton("ENTRAR", onClick = ::tryUnlock, accent = true, enabled = pin.isNotEmpty() && !locked)
        }
    }
}

/** Segundos restantes do bloqueio como "4:32". */
private fun formatLockSeconds(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)
