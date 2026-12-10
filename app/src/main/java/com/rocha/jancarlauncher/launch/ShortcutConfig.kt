package com.rocha.jancarlauncher.launch

/** O que um atalho faz quando tocado (Ajustes › Atalhos, configurável pela usuária). */
sealed interface ShortcutMode {
    /** Função embutida do Mya Car (ou o app da central, se ele estiver instalado). */
    data object Builtin : ShortcutMode
    /** O botão não aparece na Gaveta nem na Home. */
    data object Hidden : ShortcutMode
    /** Abre o app escolhido; se ele não estiver instalado, abre a página dele na Play Store. */
    data class App(val pkg: String) : ShortcutMode

    companion object {
        /** Texto salvo no DataStore → modo; texto ausente ou desconhecido = embutido (o padrão). */
        fun parse(raw: String?): ShortcutMode = when {
            raw == null || raw == "embutido" -> Builtin
            raw == "oculto" -> Hidden
            raw.startsWith("app:") && raw.length > 4 -> App(raw.removePrefix("app:"))
            else -> Builtin
        }

        /** Modo → texto salvo no DataStore. */
        fun encode(mode: ShortcutMode): String = when (mode) {
            Builtin -> "embutido"
            Hidden -> "oculto"
            is App -> "app:${mode.pkg}"
        }
    }
}

/** Um atalho configurável: destino da central + função embutida que o substitui no tablet. */
data class ShortcutDef(
    val id: String,
    val name: String,
    val target: AppTarget,
    val builtin: Builtin,
)

object ShortcutCatalog {
    val all: List<ShortcutDef> = listOf(
        ShortcutDef("radio", "Rádio", AppTargets.RADIO, Builtin.Radio),
        ShortcutDef("music", "Música", AppTargets.MUSIC, Builtin.Music),
        ShortcutDef("video", "Vídeo", AppTargets.VIDEO, Builtin.Video),
        ShortcutDef("gallery", "Galeria", AppTargets.GALLERY, Builtin.Gallery),
        ShortcutDef("files", "Arquivos", AppTargets.FILES, Builtin.Files),
        ShortcutDef("eq", "EQ", AppTargets.EQ, Builtin.Eq),
    )

    fun byId(id: String): ShortcutDef? = all.firstOrNull { it.id == id }

    /** Atalho de um destino da central ("bt_music" cai no mesmo atalho de "music"). */
    fun forTarget(target: AppTarget): ShortcutDef? = when (target.id) {
        AppTargets.BT_MUSIC.id -> byId("music")
        else -> all.firstOrNull { it.target.id == target.id }
    }
}
