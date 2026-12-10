package com.rocha.jancarlauncher.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.core.content.ContextCompat

/**
 * GPS do tablet (LocationManager): última posição conhecida e atualizações enquanto a tela do mapa está aberta.
 * Sem permissão de localização = sem posição (o mapa e o aviso continuam com o OBD). Sem serviço em segundo plano:
 * o GPS só é lido com o app na frente.
 */
class GpsTracker(context: Context) {
    private val appContext = context.applicationContext
    private val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private var listener: LocationListener? = null

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Última posição conhecida (GPS, senão rede); `null` = sem permissão ou sem posição. */
    fun lastLocation(): Location? {
        if (!hasPermission()) return null
        val manager = lm ?: return null
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    /** Velocidade do GPS (km/h), só se for fresca (< 15 s) e o aparelho informar velocidade. */
    fun lastSpeedKmh(): Float? {
        val loc = lastLocation() ?: return null
        if (System.currentTimeMillis() - loc.time > 15_000) return null
        return if (loc.hasSpeed()) loc.speed * 3.6f else null
    }

    /** Atualizações de posição (GPS, a cada 2 s ou 5 m); sem permissão = não faz nada. */
    fun start(onLocation: (Location) -> Unit) {
        if (!hasPermission()) return
        val manager = lm ?: return
        if (listener != null) return
        val l = object : LocationListener {
            override fun onLocationChanged(location: Location) = onLocation(location)
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        listener = l
        runCatching { manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2_000, 5f, l) }
    }

    fun stop() {
        listener?.let { runCatching { lm?.removeUpdates(it) } }
        listener = null
    }
}
