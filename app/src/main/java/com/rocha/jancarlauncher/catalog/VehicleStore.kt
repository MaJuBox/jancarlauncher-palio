package com.rocha.jancarlauncher.catalog

import com.rocha.jancarlauncher.settings.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Veículos da usuária, persistidos no [SettingsStore] existente (mesmo DataStore das outras preferências —
 * não há um segundo DataStore). A lista e o id do veículo ativo ficam guardados como JSON; o Palio padrão
 * ([VehicleCatalog.defaultVehicle]) vale quando nada foi salvo ainda, sem precisar gravar nada.
 */
class VehicleStore(private val settings: SettingsStore) {

    /** Veículos salvos, na ordem em que foram adicionados; vazia = nenhum salvo ainda. */
    val vehicles: Flow<List<SavedVehicle>> = settings.vehicles

    /** Id do veículo ativo; null = nunca escolheu (vale o primeiro salvo, ou o Palio padrão). */
    val activeVehicleId: Flow<String?> = settings.activeVehicleId

    /** Salva um veículo (novo ou edição do mesmo id) e deixa ele como ativo. */
    suspend fun saveVehicle(vehicle: SavedVehicle) {
        settings.saveVehicle(vehicle)
        settings.setActiveVehicle(vehicle.id)
    }

    /** Troca o veículo ativo (precisa existir na lista; id desconhecido é ignorado pelo [resolveActive]). */
    suspend fun setActiveVehicle(id: String) = settings.setActiveVehicle(id)

    /**
     * Troca a cor do veículo [vehicle] (nome de [CarPaint], ex. "Vermelho") e
     * persiste. Se o veículo ainda era o padrão não salvo (nada na lista),
     * ele é criado na lista com a cor nova — a troca nunca se perde. O
     * veículo continua sendo o ativo.
     */
    suspend fun updateColor(vehicle: SavedVehicle, colorName: String) {
        saveVehicle(vehicle.copy(color = colorName))
    }

    /** Exclui um veículo; se era o ativo, o ativo volta a ser o primeiro da lista (ou o Palio padrão). */
    suspend fun deleteVehicle(id: String) = settings.deleteVehicle(id)

    /**
     * Veículo em uso agora: o ativo, se existir na lista; senão o primeiro salvo; senão o Palio padrão.
     * Nunca retorna null — a tela do Carro sempre tem um veículo para mostrar.
     */
    fun resolveActive(vehicles: List<SavedVehicle>, activeId: String?): SavedVehicle =
        vehicles.firstOrNull { it.id == activeId }
            ?: vehicles.firstOrNull()
            ?: VehicleCatalog.defaultVehicle()

    /** Lista para mostrar na tela: os salvos, ou só o Palio padrão quando ainda não há nenhum. */
    fun displayList(vehicles: List<SavedVehicle>): List<SavedVehicle> =
        vehicles.ifEmpty { listOf(VehicleCatalog.defaultVehicle()) }

    /** Garante que o Palio padrão esteja salvo (migração: quem já usava o app sem a lista de veículos). */
    suspend fun ensureDefaultSaved() {
        if (vehicles.first().isEmpty()) {
            settings.saveVehicle(VehicleCatalog.defaultVehicle())
            settings.setActiveVehicle(VehicleCatalog.defaultVehicle().id)
        }
    }
}
