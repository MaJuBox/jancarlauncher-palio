package com.rocha.jancarlauncher.launch

sealed interface LaunchResult {
    data object Started : LaunchResult
    data object NotInstalled : LaunchResult
    data object Disabled : LaunchResult
    data object NotConfigured : LaunchResult
    data class Failed(val error: Throwable) : LaunchResult
}

interface PackageGateway {
    fun isInstalled(pkg: String): Boolean
    fun isEnabled(pkg: String): Boolean
}

interface ActivityStarter {
    /** Intent explícita para [pkg]/[activityClass]. Pode lançar (ActivityNotFound, Security...). */
    fun startComponent(pkg: String, activityClass: String)

    /** Abre a activity de lançamento do pacote; false se o pacote não tem uma. */
    fun startLaunchIntentFor(pkg: String): Boolean

    /** Abre [url] (ACTION_VIEW) no navegador [pkg]; [pkg] nulo = o que o sistema escolher. Pode lançar. */
    fun startView(url: String, pkg: String?)
}

/**
 * Único ponto do app que abre outros apps. Nunca propaga exceção: o launcher é a tela HOME,
 * um crash aqui deixaria a central sem interface.
 */
class AppLauncher(private val gateway: PackageGateway, private val starter: ActivityStarter) {
    fun launch(target: AppTarget): LaunchResult {
        val pkg = target.pkg ?: return LaunchResult.NotConfigured
        if (!gateway.isInstalled(pkg)) return LaunchResult.NotInstalled
        if (!gateway.isEnabled(pkg)) return LaunchResult.Disabled
        return try {
            val activity = target.activityClass
            when {
                activity != null -> { starter.startComponent(pkg, activity); LaunchResult.Started }
                starter.startLaunchIntentFor(pkg) -> LaunchResult.Started
                else -> LaunchResult.NotInstalled
            }
        } catch (e: RuntimeException) {
            // Cobre ActivityNotFoundException, SecurityException e demais falhas de runtime.
            LaunchResult.Failed(e)
        }
    }

    /** Abre [url] no primeiro navegador de [browsers] instalado e ativo; sem nenhum, o sistema escolhe. */
    fun openUrl(url: String, browsers: List<String> = PREFERRED_BROWSERS): LaunchResult {
        val pkg = browsers.firstOrNull { gateway.isInstalled(it) && gateway.isEnabled(it) }
        return try {
            starter.startView(url, pkg)
            LaunchResult.Started
        } catch (e: RuntimeException) {
            LaunchResult.Failed(e)
        }
    }

    /** Abre a página de [pkg] na Play Store (app `market://`, senão o site). Nunca propaga exceção. */
    fun openPlayStore(pkg: String): LaunchResult {
        return try {
            starter.startView("market://details?id=$pkg", null)
            LaunchResult.Started
        } catch (e: RuntimeException) {
            try {
                starter.startView("https://play.google.com/store/apps/details?id=$pkg", null)
                LaunchResult.Started
            } catch (e2: RuntimeException) {
                LaunchResult.Failed(e2)
            }
        }
    }

    /** Abre a busca da Play Store por [query] (app `market://`, senão o site). Nunca propaga exceção. */
    fun openPlayStoreSearch(query: String): LaunchResult {
        val encoded = android.net.Uri.encode(query)
        return try {
            starter.startView("market://search?q=$encoded", null)
            LaunchResult.Started
        } catch (e: RuntimeException) {
            try {
                starter.startView("https://play.google.com/store/search?q=$encoded", null)
                LaunchResult.Started
            } catch (e2: RuntimeException) {
                LaunchResult.Failed(e2)
            }
        }
    }
}

/** Navegadores preferidos para abrir links, em ordem: Chromium/Chrome primeiro, depois o Lightning da central. */
val PREFERRED_BROWSERS = listOf("org.chromium.chrome", "com.android.chrome", "acr.browser.lightning")
