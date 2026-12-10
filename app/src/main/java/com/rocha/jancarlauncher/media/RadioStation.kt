package com.rocha.jancarlauncher.media

import org.json.JSONArray
import org.json.JSONObject

/**
 * Uma estação da rádio embutida (internet; o tablet não tem sintonizador FM).
 * [builtin] = estação pronta do app (não pode ser apagada, só as próprias somem); as próprias da usuária
 * ficam no DataStore (ver SettingsStore) com [builtin] = false.
 */
data class RadioStation(
    val id: String,
    val name: String,
    val url: String,
    val builtin: Boolean = false,
) {
    /** JSON de uma linha (org.json); ida e volta com [fromJson]. */
    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("url", url)
        put("builtin", builtin)
    }.toString()

    companion object {
        /** Texto JSON → estação; null = texto inválido ou sem os campos obrigatórios (nunca dá crash). */
        fun fromJson(json: String): RadioStation? = runCatching {
            val o = JSONObject(json)
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
            val name = o.optString("name").takeIf { it.isNotBlank() } ?: return null
            val url = o.optString("url").takeIf { it.isNotBlank() } ?: return null
            RadioStation(id = id, name = name, url = url, builtin = o.optBoolean("builtin", false))
        }.getOrNull()

        /** Lista de estações → JSON (array); ida e volta com [listFromJson]. */
        fun listToJson(stations: List<RadioStation>): String =
            JSONArray(stations.map { JSONObject(it.toJson()) }).toString()

        /** Texto JSON (array) → lista; texto inválido ou item ruim = lista vazia / item ignorado. */
        fun listFromJson(json: String): List<RadioStation> = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    fromJson(arr.optJSONObject(i)?.toString() ?: continue)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())

        /**
         * Estações prontas do app. Todas verificadas em 2026-12-10 (curl: HTTP 200 e Content-Type de
         * áudio — audio/aac, audio/aacp ou audio/mpeg; BandNews é HLS, application/vnd.apple.mpegurl).
         * A Band FM ficou FORA: o stream dela é FLV, que o ExoPlayer não toca. Streams mudam com o
         * tempo — se uma estação parar, a usuária apaga e adiciona a URL nova na tela da rádio.
         */
        val DEFAULT_STATIONS: List<RadioStation> = listOf(
            RadioStation("jovempan", "Jovem Pan FM", "https://stream.zeno.fm/c45wbq2us3buv", builtin = true),
            RadioStation("jovempan-news", "Jovem Pan News", "https://stream.zeno.fm/vlcraijc6yiuv", builtin = true),
            RadioStation("jovempan-bh", "Jovem Pan FM BH", "https://8062.brasilstream.com.br/stream?origem=task_site", builtin = true),
            RadioStation("antena1", "Antena 1", "https://antenaone.crossradio.com.br/stream/1", builtin = true),
            RadioStation("mix", "Mix FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/MIXFM_SAOPAULOAAC.aac", builtin = true),
            RadioStation("89fm", "89 FM — A Rádio Rock", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_89FM_ADP.aac", builtin = true),
            RadioStation("kiss", "Kiss FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_KISSFM_ADP.aac", builtin = true),
            RadioStation("alpha", "Alpha FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_ALPHAFM_ADP.aac", builtin = true),
            RadioStation("alpha-mpb", "Alpha MPB", "https://playerservices.streamtheworld.com/api/livestream-redirect/ALPHAMPBAAC.aac", builtin = true),
            RadioStation("transamerica", "Transamérica", "https://playerservices.streamtheworld.com/api/livestream-redirect/RT_SPAAC.aac", builtin = true),
            RadioStation("cbn", "CBN São Paulo", "https://playerservices.streamtheworld.com/api/livestream-redirect/CBN_SPAAC.aac", builtin = true),
            RadioStation("bandnews", "BandNews FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/BANDNEWSFM_SPAAC.m3u8", builtin = true),
            RadioStation("energia97", "Energia 97 FM", "https://26683.live.streamtheworld.com/ENERGIA_97_FM.mp3?dist=site", builtin = true),
            RadioStation("metropolitana", "Metropolitana FM", "https://ice.fabricahost.com.br/metropolitana985sp", builtin = true),
            RadioStation("disney", "Rádio Disney", "https://playerservices.streamtheworld.com/api/livestream-redirect/DISNEY_BRA_SP.mp3", builtin = true),
            RadioStation("bhfm", "BH FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/BHFMAAC.aac", builtin = true),
            RadioStation("tupi", "Super Rádio Tupi", "https://8923.brasilstream.com.br/stream", builtin = true),
        )
    }
}
