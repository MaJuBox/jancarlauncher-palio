package com.rocha.jancarlauncher.ui.tech

/**
 * Sessão do Modo Técnico: só em memória. [unlocked] = `true` depois do PIN certo; [lock] é chamado ao sair da área
 * técnica (o coordenador liga isso à navegação) e o PIN é pedido de novo na próxima entrada. Nada aqui vai para
 * disco — o bloqueio ao sair não depende de persistência.
 */
object TechnicalSession {
    @Volatile var unlocked: Boolean = false

    fun unlock() {
        unlocked = true
    }

    fun lock() {
        unlocked = false
    }
}
