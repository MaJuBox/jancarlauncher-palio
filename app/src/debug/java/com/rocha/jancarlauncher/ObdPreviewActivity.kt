package com.rocha.jancarlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rocha.jancarlauncher.obd.MilStatus
import com.rocha.jancarlauncher.obd.ScanResult
import com.rocha.jancarlauncher.obd.TripRecord
import com.rocha.jancarlauncher.ui.obd.TripsTab
import com.rocha.jancarlauncher.ui.obd.FaultsTab
import com.rocha.jancarlauncher.ui.obd.ObdScreen
import com.rocha.jancarlauncher.ui.obd.ObdTab
import com.rocha.jancarlauncher.ui.theme.JancarTheme

/**
 * Só debug: tela OBD com uma leitura de falhas falsa (sem adaptador).
 * `adb shell am start -f 0x10008000 -n com.rocha.jancarlauncher/.ObdPreviewActivity [--ez moving true] [--ez light true]
 *  [--es tab Viagens]`
 */
class ObdPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val moving = intent.getBooleanExtra("moving", false)
        val light = intent.getBooleanExtra("light", false)
        val tab = ObdTab.entries.firstOrNull { it.name == intent.getStringExtra("tab") } ?: ObdTab.Falhas
        val app = application as JancarApp
        val now = System.currentTimeMillis()
        val fake = ScanResult(now, MilStatus(true, 2), listOf("P0301", "P0171"), listOf("P0420"), null)
        val old = listOf(
            fake,
            ScanResult(now - 86_400_000L * 3, MilStatus(false, 0), emptyList(), emptyList(), emptyList()),
        )
        val h = 3_600_000L
        val empty = intent.getBooleanExtra("empty", false)
        val currentTrip = if (empty) null else TripRecord(
            now - 25 * 60_000L, now, 21 * 60.0, 14.2, 1.02, 0.0, 87f,
            stoppedS = 4 * 60.0, rpmSum = 2350.0 * 600, rpmS = 600.0, maxCoolantC = 92f, minBatteryV = 13.6f,
            bestKml = 18.2, worstKml = 7.9, recentKmPerLiter = 14.1,
        )
        val trips = if (empty) emptyList() else listOf(
            TripRecord(
                now - 26 * h, now - 25 * h - 40 * 60_000L, 18 * 60.0, 12.4, 0.94, 0.0, 98f,
                stoppedS = 9 * 60.0, rpmSum = 2100.0 * 900, rpmS = 900.0, maxCoolantC = 95f, minBatteryV = 11.8f,
                bestKml = 16.0, worstKml = 9.0,
            ),
            TripRecord(now - 74 * h, now - 73 * h, 52 * 60.0, 61.8, 4.3, 4.3, 121f),
        )
        setContent {
            var result by remember { mutableStateOf<ScanResult?>(null) }
            JancarTheme(dark = !light) {
                ObdScreen(
                    onBack = { finish() },
                    connectionTab = {}, sensorsTab = {},
                    tripsTab = { TripsTab(currentTrip, trips, 619, 429) },
                    faultsTab = {
                        FaultsTab(
                            canScan = !moving, scanning = false, result = result, history = if (result == null) old.drop(1) else old,
                            catalog = app.dtcCatalog, onScan = { result = fake },
                        )
                    },
                    initialTab = tab,
                )
            }
        }
    }
}
