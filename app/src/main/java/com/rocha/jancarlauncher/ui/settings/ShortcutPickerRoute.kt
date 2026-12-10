package com.rocha.jancarlauncher.ui.settings

import androidx.compose.ui.unit.dp

import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.launch.LaunchResult
import com.rocha.jancarlauncher.launch.ShortcutCatalog
import com.rocha.jancarlauncher.launch.ShortcutMode
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.ui.builtin.BuiltinBody
import com.rocha.jancarlauncher.ui.builtin.BuiltinButton
import com.rocha.jancarlauncher.ui.builtin.BuiltinCaption
import com.rocha.jancarlauncher.ui.builtin.BuiltinCard
import com.rocha.jancarlauncher.ui.builtin.BuiltinRow
import com.rocha.jancarlauncher.ui.builtin.BuiltinScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Um app instalado com launcher (nome + pacote + ícone). */
data class LauncherApp(val label: String, val pkg: String, val icon: Drawable?)

/** Apps instalados com launcher, por nome. A consulta usa o bloco <queries> do manifest (Android 11+). */
fun queryLauncherApps(pm: PackageManager): List<LauncherApp> = runCatching {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    resolveInfos
        .mapNotNull { info ->
            val activity = info.activityInfo ?: return@mapNotNull null
            val pkg = activity.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            LauncherApp(label, pkg, runCatching { info.loadIcon(pm) }.getOrNull())
        }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}.getOrDefault(emptyList())

/**
 * Escolher app de um atalho: lista os apps instalados; tocar salva o pacote no atalho. Também dá para
 * buscar na Play Store e voltar à função do Mya Car.
 */
@Composable
fun ShortcutPickerRoute(settings: SettingsStore, shortcutId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as JancarApp
    val scope = rememberCoroutineScope()
    val def = ShortcutCatalog.byId(shortcutId)
    val modes by settings.shortcutModes.collectAsState(initial = emptyMap())
    val currentMode = modes[shortcutId]
    val apps by produceState<List<LauncherApp>>(emptyList()) {
        value = withContext(Dispatchers.IO) { queryLauncherApps(context.packageManager) }
    }
    var error by remember { mutableStateOf<String?>(null) }

    BuiltinScreen("ESCOLHER APP — ${def?.name ?: shortcutId}", onBack) {
        BuiltinCard {
            BuiltinCaption("ATALHO “${def?.name ?: shortcutId}”")
            BuiltinBody(
                "Escolha o app que esse botão vai abrir. Se o app não estiver instalado depois, " +
                    "o botão abre a página dele na Play Store.",
            )
            error?.let { BuiltinBody(it, strong = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltinButton("Buscar na Play Store", accent = true, onClick = {
                    val result = app.launchController.openPlayStoreSearch(def?.name ?: shortcutId)
                    error = if (result == LaunchResult.Started) null else "Não consegui abrir a Play Store."
                })
                BuiltinButton("Voltar ao Mya Car", onClick = {
                    scope.launch {
                        settings.setShortcutMode(shortcutId, ShortcutMode.Builtin)
                        onBack()
                    }
                })
            }
        }
        BuiltinCard {
            BuiltinCaption("APPS INSTALADOS (${apps.size})")
            if (apps.isEmpty()) {
                BuiltinBody("Nenhum app encontrado (ou a lista ainda está carregando).")
            }
            apps.forEach { launcherApp ->
                BuiltinRow(
                    title = launcherApp.label,
                    subtitle = launcherApp.pkg,
                    onClick = {
                        scope.launch {
                            settings.setShortcutMode(shortcutId, ShortcutMode.App(launcherApp.pkg))
                            onBack()
                        }
                    },
                    selected = currentMode is ShortcutMode.App && currentMode.pkg == launcherApp.pkg,
                )
            }
        }
    }
}
