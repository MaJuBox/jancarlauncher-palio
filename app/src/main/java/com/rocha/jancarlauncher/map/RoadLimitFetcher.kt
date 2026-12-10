package com.rocha.jancarlauncher.map

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder

/**
 * Limite da via no OpenStreetMap (Overpass API): a via mais próxima da posição, com `maxspeed` e `highway`.
 * Cobertura varia (onde não há dado, vale o fallback do CTB / o limite configurado). Sem internet = `null`, sem travar
 * nada; o aviso de velocidade continua com o limite configurado.
 */
class RoadLimitFetcher {
    /** `(maxspeed em km/h, tipo highway)` da via mais próxima; `null` = sem dado/sem internet. */
    suspend fun fetch(lat: Double, lon: Double): Pair<Int?, String?>? {
        val query = "[out:json];way(around:25,$lat,$lon)[highway];out tags 1;"
        val url = java.net.URI("https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(query, "UTF-8")).toURL()
        return runCatching {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "JancarLauncher-Palio/1.0")
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parse(body)
        }.getOrNull()
    }

    /** Puro, testável: 1º elemento da resposta → (`maxspeed`, `highway`). */
    fun parse(json: String): Pair<Int?, String?>? {
        val elements = runCatching { JSONObject(json).getJSONArray("elements") }.getOrNull() ?: return null
        if (elements.length() == 0) return null
        val tags = elements.getJSONObject(0).optJSONObject("tags") ?: return null
        return RoadLimit.parseMaxspeed(tags.optString("maxspeed").ifEmpty { null }) to
            tags.optString("highway").ifEmpty { null }
    }
}
