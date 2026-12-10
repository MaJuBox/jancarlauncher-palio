package com.rocha.jancarlauncher.ui.home

/**
 * Temas da Home (pedido do dono, 2026-11-14: "ficar com esses 6 e mais 6, usar como tema; clica num botão e segura e
 * lá dá para escolher"). Cada tema é um **arranjo** da Home sobre a foto do carro, escolhido no Claude Design
 * (https://claude.ai/artifact/EoZN91ks7PscfjrNdFCiZA). As outras telas seguem só o estilo; a tela do Fox fica fiel ao
 * carro. Escolha salva em `SettingsStore.homeLayout`.
 *
 * [preview] = retângulos (fração 0..1 de x, y, largura, altura) da miniatura da galeria; `dark` = faixa escura
 * (coluna, trilho) em vez de bloco claro.
 */
enum class HomeLayout(val letter: String, val label: String, val preview: List<Block>) {
    Atual("A", "Atual", listOf(b(.06, .08, .30, .14), b(.60, .08, .34, .10), b(.06, .27, .50, .18), b(.06, .52, .50, .08), b(.06, .66, .88, .24))),
    Dock("B", "Dock", listOf(b(.06, .08, .26, .12), b(.06, .30, .50, .18), b(.64, .08, .30, .09), b(.04, .80, .92, .15))),
    Tocando("D", "Tocando", listOf(b(.06, .08, .26, .12), b(.06, .34, .56, .20), b(.06, .72, .88, .18))),
    Central("E", "Central", listOf(b(.35, .06, .30, .16), b(.27, .62, .47, .11), b(.18, .78, .64, .14))),
    Carro("F", "Carro", listOf(b(.06, .08, .28, .13), b(.06, .30, .42, .18), b(.58, .20, .36, .22), b(.06, .72, .88, .18))),
    Grade("G", "Grade", listOf(b(.04, .74, .34, .16), b(.60, .18, .36, .64), b(.03, .16, .41, .18)));

    data class Block(val x: Float, val y: Float, val w: Float, val h: Float, val dark: Boolean = false)

    companion object {
        /**
         * Tema que substitui um nome salvo que não existe mais (pedido do dono, 2026-12-06: "diminuir pra 6 temas";
         * Trilho e Oito saíram antes); `null` = o nome é válido, ausente ou desconhecido.
         */
        fun removedTarget(name: String?): HomeLayout? = when (name) {
            "Coluna" -> Dock
            "Widgets" -> Grade
            "Pilulas" -> Atual
            "Vitrine" -> Central
            "Trilho", "Oito" -> Atual
            else -> null
        }

        /** Tema salvo; tema removido = o parecido; ausente ou desconhecido = o de sempre (A). */
        fun fromName(name: String?): HomeLayout =
            removedTarget(name) ?: entries.firstOrNull { it.name == name } ?: Atual
    }
}

private fun b(x: Double, y: Double, w: Double, h: Double, dark: Boolean = false) =
    HomeLayout.Block(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), dark)
