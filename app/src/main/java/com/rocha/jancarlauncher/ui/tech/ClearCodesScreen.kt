package com.rocha.jancarlauncher.ui.tech

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rocha.jancarlauncher.obd.ClearOutcome
import com.rocha.jancarlauncher.obd.ClearResult
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.ScanResult
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.launch

/**
 * Limpeza controlada de códigos (modo 04), etapa 6 do PROJETO-MYA-CAR.md. Só apaga com confirmação explícita em
 * dois passos (tocar "APAGAR ERROS" e depois "Sim, apagar") e só com o carro parado — o [ObdClient.clearFaultCodes]
 * barra a limpeza com o carro em movimento. Depois de apagar, faz nova leitura e compara antes/depois.
 *
 * Apagar o código NÃO conserta o defeito: a tela avisa isso em destaque, e o diagnóstico anterior precisa estar
 * salvo (o [lastScan] vem da tela de diagnóstico). Sem leitura atual, não há nada para apagar.
 */
@Composable
fun ClearCodesRoute(obd: ObdClient, lastScan: ScanResult?, onBack: () -> Unit) {
    val c = JTheme.colors
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ClearResult?>(null) }

    val codes = lastScan?.let { it.confirmed + it.pending }?.distinct().orEmpty()
    val permanent = lastScan?.permanent.orEmpty()

    // Box raiz: o diálogo de confirmação (2º passo) cobre a tela por cima.
    Box(Modifier.fillMaxSize()) {
        TechScreen(title = "APAGAR ERROS", onBack = onBack) {
        // Aviso em destaque, antes de qualquer botão de apagar.
        TechCard {
            BasicText(
                "Apagar o código NÃO significa que o defeito foi consertado. Só apague depois do reparo, com o diagnóstico anterior salvo.",
                style = JancarType.body.copy(color = c.fg),
            )
            TechBody("A limpeza também reinicia os monitores de prontidão e apaga os dados congelados (freeze frame).")
        }

        when {
            lastScan == null -> TechCard {
                TechBody("Faça primeiro uma leitura em Diagnóstico OBD para ver os códigos atuais.", strong = true)
            }
            codes.isEmpty() && permanent.isEmpty() -> TechCard {
                TechBody("Nenhum código de falha no momento — não há nada para apagar.", strong = true)
            }
            else -> {
                TechCard {
                    TechCaption("CÓDIGOS ATUAIS")
                    codes.forEach { TechBody("• $it") }
                    permanent.forEach { TechBody("• $it (permanente)") }
                    TechBody("Carro parado e ignição ligada. A limpeza pede confirmação antes de enviar o comando à ECU.")
                }
                TechButton(
                    "APAGAR ERROS",
                    { confirming = true },
                    danger = true,
                    enabled = !clearing && result == null,
                )
            }
        }

        if (clearing) {
            TechCard { TechBody("Apagando e lendo de novo para conferir…") }
        }
        result?.let { r ->
            TechCard {
                TechCaption("RESULTADO")
                BasicText(outcomeText(r), style = JancarType.body.copy(color = c.fg))
                TechBody(r.message)
                val afterCodes = r.after?.let { it.confirmed + it.pending }?.distinct().orEmpty()
                TechBody("Antes: ${codes.ifEmpty { listOf("nenhum código") }.joinToString(", ")}")
                TechBody(
                    "Depois: " + when {
                        r.after == null -> "nova leitura não concluída"
                        afterCodes.isEmpty() -> "nenhum código"
                        else -> afterCodes.joinToString(", ")
                    },
                )
                r.after?.permanent?.takeIf { it.isNotEmpty() }?.let {
                    TechBody("Permanentes depois: ${it.joinToString(", ")}")
                }
                if (r.outcome == ClearOutcome.PERMANENT) {
                    TechBody("Código permanente só some quando o monitor completa o teste com o defeito resolvido — não adianta apagar de novo.")
                }
                if (r.outcome == ClearOutcome.STILL_PRESENT) {
                    TechBody("O defeito continua ativo: o código voltou na leitura seguinte. Confira o reparo antes de tentar de novo.")
                }
            }
        }
        } // TechScreen

        // Confirmação explícita (2º passo): diálogo por cima da tela, sem Material no projeto.
        if (confirming && lastScan != null) {
        Box(
            Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(Dimens.RadiusCard)
            Column(
                Modifier.fillMaxWidth(0.85f).clip(shape).background(c.surface)
                    .border(1.dp, TechDanger.copy(alpha = 0.6f), shape).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BasicText("APAGAR OS ERROS?", style = JancarType.panelTitle.copy(color = c.fg))
                BasicText(
                    "Isto envia o comando de limpeza à ECU e apaga ${codes.size} código(s). O defeito em si não é consertado — só faça isto depois do reparo.",
                    style = JancarType.body.copy(color = c.fg),
                )
                TechButton(
                    "SIM, APAGAR",
                    onClick = {
                        confirming = false
                        scope.launch {
                            clearing = true
                            result = obd.clearFaultCodes(lastScan)
                            clearing = false
                        }
                    },
                    danger = true,
                )
                TechButton("CANCELAR", onClick = { confirming = false })
            } // Column do diálogo
        } // Box do diálogo
    } // if (confirming)
    } // Box raiz
} // ClearCodesRoute

/** Texto do resultado da limpeza, por desfecho (o [ClearResult.message] traz o detalhe). */
private fun outcomeText(r: ClearResult): String = when (r.outcome) {
    ClearOutcome.CLEARED -> "Códigos apagados."
    ClearOutcome.STILL_PRESENT -> "Os códigos continuam presentes."
    ClearOutcome.RETURNED -> "Os códigos voltaram depois da limpeza."
    ClearOutcome.ECU_REFUSED -> "A ECU não permitiu apagar."
    ClearOutcome.ADAPTER_FAILED -> "O adaptador não conseguiu executar."
    ClearOutcome.PERMANENT -> "Código permanente."
}
