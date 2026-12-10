package com.rocha.jancarlauncher.catalog

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Tipo de carroceria. O 3D usa UM modelo genérico por tipo (ver PROJETO-MYA-CAR.md, item 3): não existe modelo
 * 3D exato de cada carro — a carroceria só diz qual modelo genérico mostrar. Os valores do JSON são estes 4,
 * em minúsculo: "hatch", "sedan", "suv", "pickup".
 */
enum class BodyType {
    HATCH, SEDAN, SUV, PICKUP;

    companion object {
        /** Nome do JSON (ex.: "hatch") → tipo; desconhecido ou nulo = null (o parse usa HATCH como padrão). */
        fun fromName(name: String?): BodyType? = when (name?.trim()?.lowercase()) {
            "hatch" -> HATCH
            "sedan" -> SEDAN
            "suv" -> SUV
            "pickup", "picape" -> PICKUP
            else -> null
        }
    }
}

/** Uma marca do catálogo (`assets/catalog/vehicles.json`). */
data class CatalogBrand(
    val id: String,
    val name: String,
    val models: List<CatalogModel>,
)

/** Um modelo do catálogo. Listas nunca vazias no arquivo válido (o parse descarta modelo sem nome). */
data class CatalogModel(
    val id: String,
    val name: String,
    val bodyType: BodyType,
    val years: List<Int>,
    val generations: List<String>,
    val versions: List<String>,
    val engines: List<String>,
    val fuels: List<String>,
    val colors: List<String>,
)

/**
 * Um veículo salvo pela usuária: marca/modelo do catálogo + as escolhas dela (ano, geração, versão, motor,
 * combustível, cor). O [id] é estável (UUID na criação) e identifica o veículo no [SettingsStore]; o
 * [bodyType] fica copiado aqui para o 3D não precisar consultar o catálogo toda hora.
 */
data class SavedVehicle(
    val id: String,
    val brandId: String,
    val brandName: String,
    val modelId: String,
    val modelName: String,
    val year: Int,
    val generation: String,
    val version: String,
    val engine: String,
    val fuel: String,
    val color: String,
    val bodyType: BodyType,
) {
    /** Nome de exibição, ex.: "Fiat Palio Fire 1.0 16V · 2001". */
    val displayName: String get() = "$brandName $modelName $version · $year"

    /** JSON de uma linha (org.json); ida e volta com [fromJson]. */
    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("brandId", brandId)
        put("brandName", brandName)
        put("modelId", modelId)
        put("modelName", modelName)
        put("year", year)
        put("generation", generation)
        put("version", version)
        put("engine", engine)
        put("fuel", fuel)
        put("color", color)
        put("bodyType", bodyType.name.lowercase())
    }.toString()

    companion object {
        /** Texto JSON → veículo; null = texto inválido ou sem os campos obrigatórios (nunca dá crash). */
        fun fromJson(json: String): SavedVehicle? = runCatching {
            val o = JSONObject(json)
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
            val brandId = o.optString("brandId").takeIf { it.isNotBlank() } ?: return null
            val modelId = o.optString("modelId").takeIf { it.isNotBlank() } ?: return null
            SavedVehicle(
                id = id,
                brandId = brandId,
                brandName = o.optString("brandName", ""),
                modelId = modelId,
                modelName = o.optString("modelName", ""),
                year = o.optInt("year", 0),
                generation = o.optString("generation", ""),
                version = o.optString("version", ""),
                engine = o.optString("engine", ""),
                fuel = o.optString("fuel", ""),
                color = o.optString("color", "Original"),
                bodyType = BodyType.fromName(o.optString("bodyType", "")) ?: BodyType.HATCH,
            )
        }.getOrNull()

        /** Lista de veículos → JSON (array); ida e volta com [listFromJson]. */
        fun listToJson(vehicles: List<SavedVehicle>): String =
            JSONArray(vehicles.map { JSONObject(it.toJson()) }).toString()

        /** Texto JSON (array) → lista; texto inválido ou item ruim = lista vazia / item ignorado. */
        fun listFromJson(json: String): List<SavedVehicle> = runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    fromJson(arr.optJSONObject(i)?.toString() ?: continue)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Catálogo de veículos (`assets/catalog/vehicles.json`). O arquivo é lido do asset a cada [load]; arquivo
 * ausente ou com erro = lista vazia, nunca crash — o app continua com o Palio padrão.
 */
object VehicleCatalog {
    private const val ASSET_PATH = "catalog/vehicles.json"

    /** Lê o catálogo do asset; qualquer falha (arquivo ausente, JSON ruim) = lista vazia. */
    fun load(context: Context): List<CatalogBrand> = runCatching {
        context.assets.open(ASSET_PATH).bufferedReader().use { parseCatalog(it.readText()) }
    }.getOrDefault(emptyList())

    /**
     * Texto JSON → marcas. Função pura (testável sem assets): marcas/modelos com erro são ignorados, o resto
     * continua. Chave "_doc" do arquivo (documentação) é ignorada.
     */
    fun parseCatalog(json: String): List<CatalogBrand> = runCatching {
        val root = JSONObject(json)
        val brands = root.optJSONArray("brands") ?: return emptyList()
        buildList {
            for (i in 0 until brands.length()) {
                parseBrand(brands.optJSONObject(i) ?: continue)?.let { add(it) }
            }
        }
    }.getOrDefault(emptyList())

    private fun parseBrand(o: JSONObject): CatalogBrand? {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        val name = o.optString("name").takeIf { it.isNotBlank() } ?: return null
        val modelsJson = o.optJSONArray("models") ?: return null
        val models = buildList {
            for (i in 0 until modelsJson.length()) {
                parseModel(modelsJson.optJSONObject(i) ?: continue)?.let { add(it) }
            }
        }
        if (models.isEmpty()) return null
        return CatalogBrand(id = id, name = name, models = models)
    }

    private fun parseModel(o: JSONObject): CatalogModel? {
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        val name = o.optString("name").takeIf { it.isNotBlank() } ?: return null
        return CatalogModel(
            id = id,
            name = name,
            bodyType = BodyType.fromName(o.optString("bodyType", "")) ?: BodyType.HATCH,
            years = o.optJSONArray("years")?.toIntList().orEmpty(),
            generations = o.optJSONArray("generations")?.toStringList().orEmpty(),
            versions = o.optJSONArray("versions")?.toStringList().orEmpty(),
            engines = o.optJSONArray("engines")?.toStringList().orEmpty(),
            fuels = o.optJSONArray("fuels")?.toStringList().orEmpty(),
            colors = o.optJSONArray("colors")?.toStringList().orEmpty(),
        )
    }

    private fun JSONArray.toIntList(): List<Int> = buildList {
        for (i in 0 until length()) {
            val v = optInt(i, Int.MIN_VALUE)
            if (v != Int.MIN_VALUE) add(v)
        }
    }

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) {
            optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
        }
    }

    /**
     * Veículo inicial do app: o Palio da Mayra (Fiat Palio Fire 1.0 16V, 2001, prata = cor "Original").
     * Vale quando nenhum veículo foi salvo ainda; o id é fixo para o padrão ser reconhecível.
     */
    fun defaultVehicle(): SavedVehicle = SavedVehicle(
        id = "palio-2001",
        brandId = "fiat",
        brandName = "Fiat",
        modelId = "palio",
        modelName = "Palio",
        year = 2001,
        generation = "G2",
        version = "Fire 1.0 16V",
        engine = "1.0 16V",
        fuel = "Flex",
        color = "Original",
        bodyType = BodyType.HATCH,
    )
}
