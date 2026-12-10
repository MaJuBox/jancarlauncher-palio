package com.rocha.jancarlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.rocha.jancarlauncher.obd.AdapterFinder
import com.rocha.jancarlauncher.obd.Found
import com.rocha.jancarlauncher.obd.ObdClient
import com.rocha.jancarlauncher.obd.ObdProblem
import com.rocha.jancarlauncher.ui.obd.ObdScreen
import com.rocha.jancarlauncher.ui.obd.ObdTab
import com.rocha.jancarlauncher.ui.obdclient.ObdConnectionBody
import com.rocha.jancarlauncher.ui.obdclient.ObdSensorsBody
import com.rocha.jancarlauncher.ui.theme.JancarTheme

/**
 * Só debug: tela OBD Cliente com estados falsos (sem Bluetooth).
 * `adb shell am start -f 0x10008000 -n com.rocha.jancarlauncher/.ObdClientPreviewActivity
 *  [--es state connected|connecting|notpaired|btoff|noperm] [--ez found true] [--ez light true]`
 */
class ObdClientPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = intent.getStringExtra("state") ?: "connected"
        val light = intent.getBooleanExtra("light", false)
        val vlink = Found("V-LINK", "00:1D:A5:68:98:8B", true)
        val phone = Found("Celular do Felipe", "A4:50:46:11:22:33", true)
        val live = when (state) {
            "connecting" -> ObdClient.Live(ObdClient.Status.Connecting, "V-LINK", problem = ObdProblem.Unreachable)
            "notpaired" -> ObdClient.Live(ObdClient.Status.NoAdapter, problem = ObdProblem.NotPaired)
            "btoff" -> ObdClient.Live(ObdClient.Status.NoAdapter, problem = ObdProblem.BluetoothOff)
            "noperm" -> ObdClient.Live(ObdClient.Status.NoAdapter, problem = ObdProblem.NoPermission)
            else -> ObdClient.Live(
                ObdClient.Status.Connected, "V-LINK", batteryV = 14.1f, speedKmh = 0f,
                supported = setOf(0x0C, 0x0D, 0x10, 0x05),
            )
        }
        val bonded = if (state == "notpaired" || state == "btoff") listOf(phone) else listOf(vlink, phone)
        val found = if (intent.getBooleanExtra("found", false)) {
            listOf(Found("ELM327", "00:0D:18:AA:BB:CC", false), Found(null, "5C:AA:11:22:33:44", false))
        } else emptyList()
        val log = listOf(
            "20:41:02 obd: conectado em V-LINK",
            "20:41:30 obd: tensão 14.1 V",
            "20:52:11 obd: caiu: IOException: read failed (Adaptador fora de alcance (carro desligado?))",
            "20:52:21 obd: reconectar agora",
        )
        setContent {
            com.rocha.jancarlauncher.ui.theme.UiScaleProvider(com.rocha.jancarlauncher.ui.theme.UiScale.Size.fromName(intent.getStringExtra("size"))) {
            JancarTheme(dark = !light) {
                ObdScreen(
                    onBack = { finish() },
                    initialTab = ObdTab.entries.firstOrNull { it.name == intent.getStringExtra("tab") } ?: ObdTab.Conexao,
                    connectionTab = {
                        ObdConnectionBody(
                            live = live,
                            chosenAddress = if (state == "connected") vlink.address else null,
                            bonded = bonded,
                            finder = AdapterFinder.State(found = found, message = if (state == "noperm") "Sem permissão de localização: veja docs/INSTALL.md §5.1" else null),
                            canSearch = true,
                            logLines = if (state == "connected" || state == "connecting") log else emptyList(),
                            onReconnect = {}, onForget = {}, onChoose = {}, onSearch = {},
                            onPair = {}, onBluetoothSettings = {},
                        )
                    },
                    sensorsTab = {
                        val connected = live.status == ObdClient.Status.Connected || live.status == ObdClient.Status.NoFuelData
                        ObdSensorsBody(live, connected, emptyList(), emptyList(), emptyMap())
                    },
                    tripsTab = {}, faultsTab = {},
                )
            }
            }
        }
    }
}
