package com.rocha.jancarlauncher.launch

/** Tela embutida do Mya Car que substitui o app da central quando ele não está instalado (tablet). */
enum class Builtin { Radio, Music, Video, Gallery, Files, Eq }

/**
 * Função embutida de um destino da central. Só os destinos com função embutida entram aqui; Modo Auto
 * (Android Auto) e CarPlay não têm — projeção é impossível no tablet e continua dizendo "não instalado".
 */
object BuiltinFallback {
    fun forTarget(target: AppTarget): Builtin? = when (target.id) {
        AppTargets.RADIO.id -> Builtin.Radio
        AppTargets.MUSIC.id, AppTargets.BT_MUSIC.id -> Builtin.Music
        AppTargets.VIDEO.id -> Builtin.Video
        AppTargets.GALLERY.id -> Builtin.Gallery
        AppTargets.FILES.id -> Builtin.Files
        AppTargets.EQ.id -> Builtin.Eq
        else -> null
    }
}
