package com.rocha.jancarlauncher.map

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.rocha.jancarlauncher.JancarApp
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * Mapa com GPS (pedido da Mayra, 2026-12-09): posição, velocidade e o LIMITE DA VIA (OpenStreetMap, `maxspeed` quando
 * existe; senão o tipo da via pelo CTB; senão o limite configurado — a placa sempre prevalece, ver README). O aviso
 * sonoro/falado continua funcionando com o mapa aberto (o `SpeedAlarm` roda no escopo do app, não nesta tela).
 * Navegação curva a curva NÃO é daqui: os botões abrem o Waze ou o Google Maps, que navegam e têm limites mais
 * confiáveis. Sem internet, o mapa fica sem carregar as peças — a posição e o aviso continuam pelo OBD/GPS.
 */
@Composable
fun MapRoute(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as JancarApp
    val context = LocalContext.current
    val c = JTheme.colors
    val scope = rememberCoroutineScope()
    val tracker = remember { GpsTracker(context) }
    val fetcher = remember { RoadLimitFetcher() }
    val obdLive by app.obd.live.collectAsState()
    val userLimit by app.settings.speedLimit.collectAsState(initial = null)
    val roadLimit by app.roadLimit.collectAsState()
    var position by remember { mutableStateOf(tracker.lastLocation()?.let { GeoPoint(it.latitude, it.longitude) }) }
    var hasPermission by remember { mutableStateOf(tracker.hasPermission()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) Toast.makeText(context, "Sem permissão de localização, o mapa não mostra a posição.", Toast.LENGTH_LONG).show()
    }
    // GPS + limite da via enquanto a tela está aberta; busca nova só se andou > 150 m ou passou 60 s.
    DisposableEffect(Unit) {
        if (!tracker.hasPermission()) permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        var lastFetchAt = 0L
        var lastFetchPoint: GeoPoint? = null
        tracker.start { loc ->
            val point = GeoPoint(loc.latitude, loc.longitude)
            position = point
            val moved = lastFetchPoint?.distanceToAsDouble(point) ?: Double.MAX_VALUE
            if (System.currentTimeMillis() - lastFetchAt > 60_000 || moved > 150.0) {
                lastFetchAt = System.currentTimeMillis()
                lastFetchPoint = point
                scope.launch {
                    val (maxspeed, highway) = fetcher.fetch(point.latitude, point.longitude) ?: return@launch
                    app.roadLimit.value = RoadLimit.effective(maxspeed, highway, userLimit)
                }
            }
        }
        onDispose { tracker.stop() }
    }
    val speed = obdLive.speedKmh ?: position?.let { tracker.lastSpeedKmh() }
    // Cópia local: `roadLimit` é propriedade delegada e o smart cast não vale dentro do `when`.
    val limit = roadLimit
    val mapView = remember {
        Configuration.getInstance().userAgentValue = "JancarLauncher-Palio/1.0"
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(17.0)
            position?.let { controller.setCenter(it) }
        }
    }
    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }
    val marker = remember(mapView) { Marker(mapView).apply { title = "Você" } }
    val currentPosition = position
    if (currentPosition != null) {
        marker.position = currentPosition
        if (!mapView.overlays.contains(marker)) mapView.overlays.add(marker)
        mapView.controller.animateTo(currentPosition)
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
            Spacer(Modifier.width(16.dp))
            BasicText("MAPA", style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
            Spacer(Modifier.weight(1f))
            // Velocidade (OBD, senão GPS) + limite da via que vale.
            Column(horizontalAlignment = Alignment.End) {
                BasicText(
                    "${speed?.let { "%.0f".format(it) } ?: "—"} km/h",
                    style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp),
                )
                BasicText(
                    when {
                        limit != null -> "Limite ${limit.limit} km/h · ${RoadLimit.sourceLabel(limit.source)}"
                        userLimit != null -> "Limite $userLimit km/h · configurado"
                        else -> "Sem limite conhecido"
                    },
                    style = JancarType.appTag.copy(color = c.muted),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 48.dp)) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            if (!hasPermission) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        "Permita a localização para ver a posição no mapa.",
                        style = JancarType.body.copy(color = Color.White),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MapButton("Abrir no Waze", modifier = Modifier.weight(1f)) {
                openNav(context, "https://waze.com/ul?ll=${position?.latitude},${position?.longitude}&navigate=yes", "com.waze")
            }
            MapButton("Abrir no Google Maps", modifier = Modifier.weight(1f)) {
                openNav(context, "https://www.google.com/maps/dir/?api=1&destination=${position?.latitude},${position?.longitude}", "com.google.android.apps.maps")
            }
        }
    }
}

@Composable
private fun MapButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = JTheme.colors
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(c.accent.copy(alpha = 0.22f))
            .clickable(onClickLabel = label) { onClick() }.padding(horizontal = 16.dp, vertical = 14.dp)
            .then(modifier),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = c.fg, fontWeight = FontWeight.W700))
    }
}

/** Abre o app de navegação, se instalado; senão, o mesmo destino no navegador. */
private fun openNav(context: android.content.Context, url: String, packageName: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(packageName)
    runCatching { context.startActivity(intent) }.onFailure {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
}
