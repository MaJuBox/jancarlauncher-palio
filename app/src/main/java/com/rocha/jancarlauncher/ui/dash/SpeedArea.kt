package com.rocha.jancarlauncher.ui.dash

/**
 * Tamanho da velocidade no Painel conforme a altura que sobra à faixa do meio ([areaDp]; sobra pouco no Tamanho Extra
 * com a faixa de aviso/SHIFT acesa). Com folga: 156 sp e "km/h" + marcha embaixo (como sempre foi). Sem folga para
 * os dois empilhados ([gearBeside]): o número encolhe até 56 sp e "km/h" + marcha ficam ao lado dele, para a faixa
 * não cobri-los. [cards] = modo de cartões (tema claro dos pacotes D e F), que soma 20 dp de margem vertical.
 */
class SpeedArea private constructor(val speedSp: Int, val gearBeside: Boolean) {
    companion object {
        private const val GEAR_DP = 64f
        private const val CARD_MARGIN_DP = 20f
        private const val FLOOR_STACKED_SP = 72f

        fun of(areaDp: Float, cards: Boolean): SpeedArea {
            val margin = if (cards) CARD_MARGIN_DP else 0f
            val beside = areaDp < FLOOR_STACKED_SP + GEAR_DP + margin
            val sp = if (beside) (areaDp - 8f - margin).coerceIn(56f, 156f) else (areaDp - GEAR_DP - margin).coerceIn(FLOOR_STACKED_SP, 156f)
            return SpeedArea(sp.toInt(), beside)
        }
    }
}
