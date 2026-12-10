package com.rocha.jancarlauncher.obd

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Últimas [keep] viagens em `dir/trips.json`, a mais nova primeiro. Arquivo estragado = lista vazia. */
class TripStore(private val dir: File, private val keep: Int = 20) {
    private val file get() = File(dir, "trips.json")

    @Synchronized
    fun add(r: TripRecord) {
        val all = (listOf(r) + list()).take(keep)
        dir.mkdirs()
        file.writeText(JSONArray(all.map(::toJson)).toString())
    }

    @Synchronized
    fun list(): List<TripRecord> = runCatching {
        val a = JSONArray(file.readText())
        List(a.length()) { fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun toJson(r: TripRecord) = JSONObject().apply {
        put("s", r.startWallMs); put("e", r.endWallMs); put("m", r.movingS); put("km", r.km)
        put("l", r.liters); put("el", r.ethanolLiters); put("max", r.maxKmh.toDouble())
        put("st", r.stoppedS); put("rs", r.rpmSum); put("rn", r.rpmS)
        r.maxCoolantC?.let { put("cw", it.toDouble()) }
        r.minBatteryV?.let { put("bv", it.toDouble()) }
        r.bestKml?.let { put("bk", it) }
        r.worstKml?.let { put("wk", it) }
    }

    /** Campos novos (viagens antigas não os têm): ausentes ficam no padrão. */
    private fun fromJson(o: JSONObject) = TripRecord(
        startWallMs = o.getLong("s"), endWallMs = o.getLong("e"), movingS = o.getDouble("m"), km = o.getDouble("km"),
        liters = o.getDouble("l"), ethanolLiters = o.getDouble("el"), maxKmh = o.getDouble("max").toFloat(),
        stoppedS = o.optDouble("st", 0.0), rpmSum = o.optDouble("rs", 0.0), rpmS = o.optDouble("rn", 0.0),
        maxCoolantC = if (o.has("cw")) o.getDouble("cw").toFloat() else null,
        minBatteryV = if (o.has("bv")) o.getDouble("bv").toFloat() else null,
        bestKml = if (o.has("bk")) o.getDouble("bk") else null,
        worstKml = if (o.has("wk")) o.getDouble("wk") else null,
    )
}
