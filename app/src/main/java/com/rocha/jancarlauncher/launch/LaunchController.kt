package com.rocha.jancarlauncher.launch

import android.content.Context

/** Fachada usada pela UI: abre um alvo, ou o "Auto" já resolvido para Android Auto/CarPlay. */
class LaunchController(
    private val launcher: AppLauncher,
    private val bondedPhones: () -> List<BondedPhone>,
    private val usbPhoneAttached: () -> Boolean,
) {
    fun open(target: AppTarget): LaunchResult = launcher.launch(target)

    /** Abre um pacote qualquer pela intent de lançamento dele (app escolhido em Ajustes › Atalhos). */
    fun openPackage(pkg: String, displayName: String = pkg): LaunchResult =
        launcher.launch(AppTarget("custom-app", displayName, Kind.App, pkg, null))

    /** Abre a página do pacote na Play Store. */
    fun openPlayStore(pkg: String): LaunchResult = launcher.openPlayStore(pkg)

    /** Abre a busca da Play Store. */
    fun openPlayStoreSearch(query: String): LaunchResult = launcher.openPlayStoreSearch(query)

    fun openUrl(url: String): LaunchResult = launcher.openUrl(url)

    fun openAuto(userOverride: Projection? = null): LaunchResult {
        val projection = ProjectionChooser.choose(
            ProjectionInput(bondedPhones(), usbPhoneAttached(), userOverride),
        )
        return open(targetFor(projection))
    }

    fun targetFor(projection: Projection): AppTarget = when (projection) {
        Projection.AndroidAuto -> AppTargets.ANDROID_AUTO
        Projection.CarPlay -> AppTargets.CARPLAY
    }

    companion object {
        fun create(context: Context): LaunchController {
            val app = context.applicationContext
            return LaunchController(
                launcher = AppLauncher(AndroidPackageGateway(app.packageManager), ContextActivityStarter(app)),
                bondedPhones = { readBondedPhones(app) },
                usbPhoneAttached = { usbPhoneAttached(app) },
            )
        }
    }
}
