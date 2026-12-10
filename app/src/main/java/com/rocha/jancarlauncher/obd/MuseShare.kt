package com.rocha.jancarlauncher.obd

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.rocha.jancarlauncher.JancarApp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Grava o relatório em `cacheDir/muse/relatorio-muse.txt` e abre o compartilhamento do Android (`ACTION_SEND`): a
 * Mayra escolhe para onde mandar (WhatsApp, e-mail, salvar e mandar na conversa com a Muse). O app não envia nada
 * sozinho — é ela quem escolhe o destino. `false` = não consegui gravar nem abrir o compartilhamento.
 */
object MuseShare {
    private const val TAG = "MuseShare"

    suspend fun shareReport(context: Context, app: JancarApp): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val live = app.obd.live.value
            val trip = app.obd.trip.value
            val currentTrip = app.obd.currentTrip.value
            val trips = app.tripStore.list()
            val lastScan = app.scanHistory.list().firstOrNull()
            val gasCents = app.settings.gasPriceCents.first()
            val ethCents = app.settings.ethanolPriceCents.first()
            val text = MuseReport.build(
                MuseReportInput(
                    live = live,
                    trip = trip,
                    currentTrip = currentTrip,
                    trips = trips,
                    lastScan = lastScan,
                    gasCents = gasCents,
                    ethCents = ethCents,
                    extra = live.extra,
                    vin = live.vin,
                    freezeFrame = live.freezeFrame,
                ),
            )
            val file = File(File(context.cacheDir, "muse"), "relatorio-muse.txt").apply {
                parentFile?.mkdirs()
                writeText(text)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.update", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Relatório para a Muse — Palio")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Enviar relatório para a Muse").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) { context.startActivity(chooser) }
            true
        }.onFailure { Log.w(TAG, "não consegui compartilhar o relatório", it) }.getOrDefault(false)
    }
}
