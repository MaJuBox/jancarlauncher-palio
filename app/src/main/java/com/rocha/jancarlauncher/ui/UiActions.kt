package com.rocha.jancarlauncher.ui

import android.content.Context
import android.widget.Toast
import com.rocha.jancarlauncher.launch.AppTarget
import com.rocha.jancarlauncher.launch.Kind
import com.rocha.jancarlauncher.launch.LaunchController
import com.rocha.jancarlauncher.launch.LaunchResult
import com.rocha.jancarlauncher.launch.MUSE_URL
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

    fun open(target: AppTarget) = report(controller.open(target), target)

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
