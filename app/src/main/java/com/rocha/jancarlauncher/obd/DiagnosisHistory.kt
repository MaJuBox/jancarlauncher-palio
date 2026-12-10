package com.rocha.jancarlauncher.obd

import org.json.JSONArray
import java.io.File

/** Últimos [keep] diagnósticos do Modo Técnico em `dir/diagnoses.json`, o mais novo primeiro. Arquivo estragado = lista vazia. */
class DiagnosisHistory(private val dir: File, private val keep: Int = 50) {
    private val file get() = File(dir, "diagnoses.json")

    @Synchronized
    fun add(record: DiagnosisRecord) {
        val all = (listOf(record) + list()).take(keep)
        dir.mkdirs()
        file.writeText(JSONArray(all.map { it.toJson() }).toString())
    }

    @Synchronized
    fun list(): List<DiagnosisRecord> = runCatching {
        val a = JSONArray(file.readText())
        List(a.length()) { DiagnosisRecord.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    @Synchronized
    fun get(id: String): DiagnosisRecord? = list().firstOrNull { it.id == id }

    @Synchronized
    fun delete(id: String) {
        val all = list()
        val remaining = all.filter { it.id != id }
        if (remaining.size == all.size) return
        dir.mkdirs()
        file.writeText(JSONArray(remaining.map { it.toJson() }).toString())
    }
}
