package com.rocha.jancarlauncher.ui.tech

import androidx.compose.runtime.Composable

/**
 * Menu da área técnica (depois do PIN certo). "Sair" chama [onExit], que bloqueia a sessão ([TechnicalSession.lock])
 * — o coordenador liga isso à navegação de volta.
 *
 * "Apagar erros" abre a tela de limpeza com a última leitura; sem [onOpenClear] (o coordenador ainda não ligou a
 * rota), cai no diagnóstico, onde a leitura atual é feita e a limpeza é oferecida.
 */
@Composable
fun TechnicalHomeRoute(
    vehicleLabel: String,
    onOpenDiagnosis: () -> Unit,
    onOpenHistory: () -> Unit,
    onChangePin: () -> Unit,
    onExit: () -> Unit,
    onOpenClear: (() -> Unit)? = null,
) {
    TechScreen(title = "MODO TÉCNICO", onBack = onExit) {
        TechCard {
            TechCaption("VEÍCULO")
            TechBody(vehicleLabel, strong = true)
            TechBody("Ferramenta de mecânico — os dados mostrados são só os que o veículo enviou.")
        }
        TechCard {
            TechMenuRow(
                "Diagnóstico OBD",
                "Ler falhas, freeze frame, prontidão e sensores",
                onOpenDiagnosis,
            )
            TechMenuRow(
                "Apagar erros",
                "Limpar códigos depois do reparo, com confirmação",
                onOpenClear ?: onOpenDiagnosis,
            )
            TechMenuRow(
                "Histórico",
                "Diagnósticos salvos e o que mudou depois do reparo",
                onOpenHistory,
            )
            TechMenuRow(
                "Alterar PIN",
                "Trocar o PIN de acesso à área técnica",
                onChangePin,
            )
        }
        TechButton("SAIR DA ÁREA TÉCNICA", onClick = onExit)
    }
}
