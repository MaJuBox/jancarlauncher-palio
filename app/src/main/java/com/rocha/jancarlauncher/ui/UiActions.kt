package com.rocha.jancarlauncher.ui

import android.content.Context
import android.widget.Toast
import com.rocha.jancarlauncher.launch.AppTarget
import com.rocha.jancarlauncher.launch.Builtin
import com.rocha.jancarlauncher.launch.BuiltinFallback
import com.rocha.jancarlauncher.launch.Kind
import com.rocha.jancarlauncher.launch.LaunchController
import com.rocha.jancarlauncher.launch.LaunchResult
import com.rocha.jancarlauncher.launch.MUSE_URL
import com.rocha.jancarlauncher.launch.ShortcutCatalog
import com.rocha.jancarlauncher.launch.ShortcutMode
import com.rocha.jancarlauncher.launch.SystemSettingsOpener
import com.rocha.jancarlauncher.launch.userMessage
import com.rocha.jancarlauncher.ui.drawer.DrawerEntry

/** Tudo que a UI dispara para fora do app. Toda falha vira toast curto; nada propaga exceção. */
class UiActions(
    private val context: Context,
    private val controller: LaunchController,
    private val settings: SystemSettingsOpener,
) {
    private val autoLabel = AppTarget.unconfigured("auto", "Auto", Kind.System)

    /** Para onde vai o toque num atalho com função embutida; null = abrir como antes (toast se falhar). */
    var onBuiltin: ((Builtin) -> Unit)? = null

    /** Escolha da usuária por atalho (Ajustes › Atalhos); vazio = tudo embutido (o padrão). */
    var shortcutModes: Map<String, ShortcutMode> = emptyMap()

    /**
     * Abre um destino da central, respeitando a escolha do atalho (Ajustes › Atalhos):
     * OCULTO não chega aqui (o item não aparece); APP abre o pacote escolhido — ou a página dele na
     * Play Store, se não estiver instalado; EMBUTIDO abre o app da central se ele existir, senão a
     * função embutida do Mya Car (quando houver; Modo Auto e CarPlay não têm e continuam avisando).
     */
    fun open(target: AppTarget) {
        val def = ShortcutCatalog.forTarget(target)
        when (val mode = def?.let { shortcutModes[it.id] } ?: ShortcutMode.Builtin) {
            ShortcutMode.Hidden -> return
            is ShortcutMode.App -> {
                val appTarget = AppTarget.unconfigured(mode.pkg, def?.name ?: mode.pkg, Kind.App)
                val result = controller.openPackage(mode.pkg, appTarget.displayName)
                if (result is LaunchResult.NotInstalled) {
                    report(controller.openPlayStore(mode.pkg), AppTarget.unconfigured("play-store", "Play Store", Kind.App))
                } else {
                    report(result, appTarget)
                }
            }
            ShortcutMode.Builtin -> {
                val result = controller.open(target)
                if (result is LaunchResult.NotInstalled) {
                    val builtin = BuiltinFallback.forTarget(target)
                    if (builtin != null && onBuiltin != null) {
                        onBuiltin?.invoke(builtin)
                        return
                    }
                }
                report(result, target)
            }
        }
    }

    fun openAuto() = report(controller.openAuto(), autoLabel)

    /** Abre um link no navegador (Chromium/Lightning). Falha vira toast curto. */
    fun openUrl(url: String, name: String) {
        if (controller.openUrl(url) !is LaunchResult.Started) toast("Não foi possível abrir $name")
    }

    /**
     * Falar com a Muse: liga o modo (a bolha com o avatar aparece por cima do navegador) e abre
     * https://muse.ai no navegador do tablet. A conversa é no navegador; a bolha some ao voltar ao launcher.
     */
    fun openMuse() {
        (context.applicationContext as? com.rocha.jancarlauncher.JancarApp)?.museMode?.activate()
        openUrl(MUSE_URL, "Muse")
    }

    fun openSettings(action: String) {
        if (!settings.open(action)) toast("Não foi possível abrir os ajustes")
    }

    fun openDrawerEntry(entry: DrawerEntry) {
        when {
            entry.id == "muse" -> openMuse()
            entry.settingsAction != null -> openSettings(entry.settingsAction)
            entry.url != null -> openUrl(entry.url, entry.name)
            entry.target != null -> open(entry.target)
            else -> report(LaunchResult.NotConfigured, AppTarget.unconfigured(entry.id, entry.name, entry.tag))
        }
    }

    private fun report(result: LaunchResult, target: AppTarget) {
        result.userMessage(target)?.let(::toast)
    }

    private fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
