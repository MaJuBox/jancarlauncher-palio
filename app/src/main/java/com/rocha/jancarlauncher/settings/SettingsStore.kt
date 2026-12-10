package com.rocha.jancarlauncher.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.rocha.jancarlauncher.catalog.SavedVehicle
import com.rocha.jancarlauncher.launch.ShortcutMode
import com.rocha.jancarlauncher.media.RadioStation

/** Preferências do launcher (tema, brilho, contador de boot). Recebe o DataStore para ser testável. */
class SettingsStore(private val ds: DataStore<Preferences>) {
    private val darkKey = booleanPreferencesKey("dark_theme")
    private val userBrightnessKey = intPreferencesKey("user_brightness")
    private val bootCountKey = intPreferencesKey("last_boot_count")
    private val nightAppliedKey = booleanPreferencesKey("night_mode_applied")
    private val preNightDarkKey = booleanPreferencesKey("pre_night_dark")
    private val preNightBrightnessKey = intPreferencesKey("pre_night_brightness")

    private val driveModeKey = stringPreferencesKey("drive_mode")
    private val fuelBlendKey = stringPreferencesKey("fuel_blend")
    private val homeLayoutKey = stringPreferencesKey("home_layout")
    private val uiSizeKey = stringPreferencesKey("ui_size")

    /** Tamanho da interface (nome do `UiScale.Size`); null = nunca escolheu (o padrão). */
    val uiSize: Flow<String?> = ds.data.map { it[uiSizeKey] }
    suspend fun setUiSize(name: String) { ds.edit { it[uiSizeKey] = name } }

    /**
     * Versões das outras telas (aba da galeria): uma chave por tela, valor = nome da opção em `ScreenStyles`.
     * Ausente = a versão atual de cada tela.
     */
    val screenStyles: Flow<Map<String, String>> = ds.data.map { p ->
        STYLE_KEYS.mapNotNull { k -> p[stringPreferencesKey("style_$k")]?.let { k to it } }.toMap()
    }
    suspend fun setScreenStyle(key: String, value: String) { ds.edit { it[stringPreferencesKey("style_$key")] = value } }

    /** Tema (arranjo) da Home (nome do `HomeLayout`); null = nunca escolheu (A, o de sempre). */
    val homeLayout: Flow<String?> = ds.data.map { it[homeLayoutKey] }
    suspend fun setHomeLayout(name: String) { ds.edit { it[homeLayoutKey] = name } }

    private val presetsAppliedKey = booleanPreferencesKey("presets_applied")

    /** Se o pacote de tema já foi gravado ao menos uma vez (migração das escolhas soltas antigas). */
    val presetsApplied: Flow<Boolean> = ds.data.map { it[presetsAppliedKey] ?: false }

    /** Grava o pacote inteiro numa edição só: Home + as variações das outras telas (chave da tela → nome da opção). */
    suspend fun applyPreset(layoutName: String, styles: Map<String, String>) {
        ds.edit { p ->
            p[homeLayoutKey] = layoutName
            STYLE_KEYS.forEach { k ->
                val key = stringPreferencesKey("style_$k")
                styles[k]?.let { p[key] = it } ?: p.remove(key)
            }
            p[presetsAppliedKey] = true
        }
    }
    private val tripLitersKey = doublePreferencesKey("trip_liters")
    private val tripKmKey = doublePreferencesKey("trip_km")

    /** Mistura no tanque escolhida no Painel (nome do `FuelModel.Blend`); null = nunca escolheu (gasolina). */
    val fuelBlend: Flow<String?> = ds.data.map { it[fuelBlendKey] }
    suspend fun setFuelBlend(name: String) { ds.edit { it[fuelBlendKey] = name } }

    /** Média da viagem (OBD): litros, km e litros de etanol equivalentes somados desde o último "zerar". */
    val trip: Flow<Triple<Double, Double, Double>> = ds.data.map {
        Triple(it[tripLitersKey] ?: 0.0, it[tripKmKey] ?: 0.0, it[tripEthanolKey] ?: 0.0)
    }
    suspend fun setTrip(liters: Double, km: Double, ethanolLiters: Double = 0.0) {
        ds.edit { it[tripLitersKey] = liters; it[tripKmKey] = km; it[tripEthanolKey] = ethanolLiters }
    }
    private val tripEthanolKey = doublePreferencesKey("trip_ethanol_liters")

    private val obdAdapterAddressKey = stringPreferencesKey("obd_adapter_address")
    private val obdAdapterNameKey = stringPreferencesKey("obd_adapter_name")

    /** Adaptador OBD escolhido na tela OBD Cliente: (endereço, nome); `null` = sem escolha (vale o nome do aparelho). */
    val obdAdapter: Flow<Pair<String, String?>?> = ds.data.map { p ->
        p[obdAdapterAddressKey]?.let { it to p[obdAdapterNameKey] }
    }
    suspend fun setObdAdapter(address: String, name: String?) {
        ds.edit {
            it[obdAdapterAddressKey] = address
            if (name != null) it[obdAdapterNameKey] = name else it.remove(obdAdapterNameKey)
        }
    }
    suspend fun clearObdAdapter() { ds.edit { it.remove(obdAdapterAddressKey); it.remove(obdAdapterNameKey) } }

    /** Preço do litro (centavos) para o custo da viagem; null = nunca definido (o custo não aparece). */
    val gasPriceCents: Flow<Int?> = ds.data.map { it[gasPriceKey] }
    val ethanolPriceCents: Flow<Int?> = ds.data.map { it[ethanolPriceKey] }
    suspend fun setGasPriceCents(cents: Int) { ds.edit { it[gasPriceKey] = cents } }
    suspend fun setEthanolPriceCents(cents: Int) { ds.edit { it[ethanolPriceKey] = cents } }
    /** Cor do Fox na tela do Carro (nome do `CarPaint`), só por diversão; null = original (prata). */
    val carPaint: Flow<String?> = ds.data.map { it[carPaintKey] }
    suspend fun setCarPaint(name: String) { ds.edit { it[carPaintKey] = name } }
    private val carPaintKey = stringPreferencesKey("car_paint")

    /** Carro da biblioteca em uso (id de [CarLibrary] ou "custom"); null = Palio. */
    val carId: Flow<String?> = ds.data.map { it[carIdKey] }
    suspend fun setCarId(id: String) { ds.edit { it[carIdKey] = id } }
    private val carIdKey = stringPreferencesKey("car_id")

    /** Retomar a música ao ligar a central (Ajustes); desligado por padrão até o teste no carro. */
    val resumeMusic: Flow<Boolean> = ds.data.map { it[resumeMusicKey] ?: false }
    suspend fun setResumeMusic(on: Boolean) { ds.edit { it[resumeMusicKey] = on } }
    private val resumeMusicKey = booleanPreferencesKey("resume_music")

    /** Última fonte que estava tocando (`media/LastSource.encode`), para retomar ao ligar. */
    val lastSource: Flow<String?> = ds.data.map { it[lastSourceKey] }
    suspend fun setLastSource(encoded: String) { ds.edit { it[lastSourceKey] = encoded } }
    private val lastSourceKey = stringPreferencesKey("last_music_source")

    /** Limite do aviso sonoro de velocidade (km/h); null = desligado (o padrão). */
    val speedLimit: Flow<Int?> = ds.data.map { it[speedLimitKey] }
    suspend fun setSpeedLimit(kmh: Int?) { ds.edit { if (kmh == null) it.remove(speedLimitKey) else it[speedLimitKey] = kmh } }
    private val speedLimitKey = intPreferencesKey("speed_limit_kmh")

    /** Padrão 80 km/h aplicado uma vez (variante Palio): depois a usuária muda ou desliga à vontade. */
    val speedLimitDefaultApplied: Flow<Boolean> = ds.data.map { it[speedLimitDefaultAppliedKey] ?: false }
    suspend fun setSpeedLimitDefaultApplied() { ds.edit { it[speedLimitDefaultAppliedKey] = true } }
    private val speedLimitDefaultAppliedKey = booleanPreferencesKey("speed_limit_default_applied")

    private val gasPriceKey = intPreferencesKey("gas_price_cents")
    private val ethanolPriceKey = intPreferencesKey("ethanol_price_cents")

    val dark: Flow<Boolean> = ds.data.map { it[darkKey] ?: true }
    /** Modo do aviso de troca do Painel (nome do `DashModel.DriveMode`); null = nunca escolheu. */
    val driveMode: Flow<String?> = ds.data.map { it[driveModeKey] }
    suspend fun setDriveMode(name: String) { ds.edit { it[driveModeKey] = name } }
    /** Brilho (%) escolhido pelo usuário no launcher; null = nunca escolheu (não mexer no brilho da central). */
    val userBrightness: Flow<Int?> = ds.data.map { it[userBrightnessKey] }
    val lastBootCount: Flow<Int?> = ds.data.map { it[bootCountKey] }
    /** Se a automação de modo noturno está com o estado noturno aplicado agora. */
    val nightModeApplied: Flow<Boolean> = ds.data.map { it[nightAppliedKey] ?: false }
    /** Tema/brilho salvos de antes da última entrada na janela noturna, para restaurar na saída. */
    val preNightDark: Flow<Boolean> = ds.data.map { it[preNightDarkKey] ?: true }
    val preNightBrightness: Flow<Int?> = ds.data.map { it[preNightBrightnessKey] }

    suspend fun setDark(value: Boolean) { ds.edit { it[darkKey] = value } }

    // ---- Veículos (Mya Car MULTIMARCAS, etapa 2) ----
    private val savedVehiclesKey = stringPreferencesKey("saved_vehicles_json")
    private val activeVehicleIdKey = stringPreferencesKey("active_vehicle_id")

    /** Veículos salvos (JSON no DataStore); lista vazia = nenhum salvo ainda (vale o Palio padrão). */
    val vehicles: Flow<List<SavedVehicle>> = ds.data.map { p ->
        p[savedVehiclesKey]?.let { SavedVehicle.listFromJson(it) } ?: emptyList()
    }

    /** Id do veículo ativo; null = nunca escolheu (vale o primeiro salvo, ou o Palio padrão). */
    val activeVehicleId: Flow<String?> = ds.data.map { it[activeVehicleIdKey] }

    /** Salva um veículo (novo, ou substitui o de mesmo id, na edição). Não muda o veículo ativo. */
    suspend fun saveVehicle(vehicle: SavedVehicle) {
        ds.edit { p ->
            val current = p[savedVehiclesKey]?.let { SavedVehicle.listFromJson(it) } ?: emptyList()
            val updated = current.filterNot { it.id == vehicle.id } + vehicle
            p[savedVehiclesKey] = SavedVehicle.listToJson(updated)
        }
    }

    /** Troca o veículo ativo. */
    suspend fun setActiveVehicle(id: String) { ds.edit { it[activeVehicleIdKey] = id } }

    /** Exclui um veículo; se era o ativo, o ativo é limpo (vale o primeiro da lista, ou o Palio padrão). */
    suspend fun deleteVehicle(id: String) {
        ds.edit { p ->
            val current = p[savedVehiclesKey]?.let { SavedVehicle.listFromJson(it) } ?: emptyList()
            val updated = current.filterNot { it.id == id }
            if (updated.isEmpty()) p.remove(savedVehiclesKey)
            else p[savedVehiclesKey] = SavedVehicle.listToJson(updated)
            if (p[activeVehicleIdKey] == id) p.remove(activeVehicleIdKey)
        }
    }

    companion object {
        /** Telas com versões escolhíveis (aba da galeria). */
        val STYLE_KEYS = listOf("welcome", "drawer", "alert", "shift", "empty", "light_dash")
    }

    // ---- Rádio embutida (tablet): estações próprias da usuária ----
    // As estações prontas ficam no código (media/RadioStation.kt); aqui só as que a usuária adicionou.
    private val customStationsKey = stringPreferencesKey("radio_custom_stations_json")

    /** Estações de rádio adicionadas pela usuária (JSON no DataStore); lista vazia = nenhuma. */
    val customRadioStations: Flow<List<RadioStation>> = ds.data.map { p ->
        p[customStationsKey]?.let { RadioStation.listFromJson(it) } ?: emptyList()
    }

    /** Salva uma estação própria (nova, ou substitui a de mesmo id, na edição). */
    suspend fun saveRadioStation(station: RadioStation) {
        ds.edit { p ->
            val current = p[customStationsKey]?.let { RadioStation.listFromJson(it) } ?: emptyList()
            val updated = current.filterNot { it.id == station.id } + station
            p[customStationsKey] = RadioStation.listToJson(updated)
        }
    }

    /** Exclui uma estação própria. */
    suspend fun deleteRadioStation(id: String) {
        ds.edit { p ->
            val current = p[customStationsKey]?.let { RadioStation.listFromJson(it) } ?: emptyList()
            val updated = current.filterNot { it.id == id }
            if (updated.isEmpty()) p.remove(customStationsKey)
            else p[customStationsKey] = RadioStation.listToJson(updated)
        }
    }

    // ---- Atalhos configuráveis (Ajustes › Atalhos) ----
    // Formato salvo: "radio=embutido;music=app:com.spotify.music;eq=oculto" (id=modo, separado por ';').
    private val shortcutModesKey = stringPreferencesKey("shortcut_modes")

    /** Escolha por atalho (id → modo); ausente = embutido (o padrão). */
    val shortcutModes: Flow<Map<String, ShortcutMode>> = ds.data.map { p ->
        parseShortcutModes(p[shortcutModesKey]).mapValues { ShortcutMode.parse(it.value) }
    }

    /** Grava a escolha de um atalho. */
    suspend fun setShortcutMode(id: String, mode: ShortcutMode) {
        ds.edit { p ->
            val current = parseShortcutModes(p[shortcutModesKey]).toMutableMap()
            current[id] = ShortcutMode.encode(mode)
            p[shortcutModesKey] = current.entries.joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    private fun parseShortcutModes(raw: String?): Map<String, String> = raw?.split(';')?.mapNotNull { part ->
        val kv = part.split('=', limit = 2)
        if (kv.size == 2 && kv[0].isNotBlank() && kv[1].isNotBlank()) kv[0] to kv[1] else null
    }?.toMap() ?: emptyMap()
    suspend fun setUserBrightness(value: Int) { ds.edit { it[userBrightnessKey] = value } }
    suspend fun setLastBootCount(value: Int) { ds.edit { it[bootCountKey] = value } }

    suspend fun applyNightMode(previousDark: Boolean, previousBrightness: Int?) {
        ds.edit {
            it[nightAppliedKey] = true
            it[preNightDarkKey] = previousDark
            it[darkKey] = true
            // Só mexe no brilho se o usuário já tinha escolhido um — nunca aplica brilho não pedido.
            if (previousBrightness != null) {
                it[preNightBrightnessKey] = previousBrightness
                it[userBrightnessKey] = NightModePolicy.NIGHT_BRIGHTNESS
            }
        }
    }

    suspend fun restoreDayMode(dark: Boolean, brightness: Int?) {
        ds.edit {
            it[nightAppliedKey] = false
            it[darkKey] = dark
            if (brightness != null) it[userBrightnessKey] = brightness
        }
    }
}
