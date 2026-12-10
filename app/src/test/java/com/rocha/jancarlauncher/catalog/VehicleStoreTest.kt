package com.rocha.jancarlauncher.catalog

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import com.rocha.jancarlauncher.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VehicleStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var scope: CoroutineScope
    private lateinit var settings: SettingsStore
    private lateinit var store: VehicleStore

    private val palio = VehicleCatalog.defaultVehicle()
    private val gol = SavedVehicle(
        id = "gol-2012", brandId = "volkswagen", brandName = "Volkswagen",
        modelId = "gol", modelName = "Gol", year = 2012, generation = "G5",
        version = "1.0", engine = "1.0 8V", fuel = "Flex", color = "Branco",
        bodyType = BodyType.HATCH,
    )

    @Before fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // Mesmo DataStore de teste do SettingsStoreTest (OkioStorage: o FileStorage do
        // ambiente de teste cai em File.renameTo, que nao sobrescreve na 2a gravacao).
        val storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) {
            File(tmp.root, "settings.preferences_pb").absolutePath.toPath()
        }
        val ds = PreferenceDataStoreFactory.create(storage = storage, scope = scope)
        settings = SettingsStore(ds)
        store = VehicleStore(settings)
    }

    @After fun tearDown() { scope.cancel() }

    @Test fun updateColor_persistsNewColorAndKeepsOtherFields() = runBlocking {
        store.saveVehicle(palio)
        store.updateColor(palio, "Vermelho")
        val saved = settings.vehicles.first()
        assertEquals(1, saved.size)
        assertEquals(palio.copy(color = "Vermelho"), saved[0])
        assertEquals("Vermelho", store.resolveActive(saved, "palio-2001").color)
    }

    @Test fun updateColor_unsavedDefaultVehicle_createsItInTheList() = runBlocking {
        // O Palio padrao vale sem nada salvo; trocar a cor dele nao pode se perder.
        assertTrue(settings.vehicles.first().isEmpty())
        store.updateColor(VehicleCatalog.defaultVehicle(), "Azul-claro")
        val saved = settings.vehicles.first()
        assertEquals(1, saved.size)
        assertEquals("palio-2001", saved[0].id)
        assertEquals("Azul-claro", saved[0].color)
    }

    @Test fun updateColor_doesNotDuplicateAndKeepsActive() = runBlocking {
        store.saveVehicle(palio)
        store.saveVehicle(gol) // saveVehicle deixa o Gol como ativo.
        store.updateColor(gol, "Preto")
        val saved = settings.vehicles.first()
        assertEquals(2, saved.size)
        assertEquals("Preto", saved.first { it.id == gol.id }.color)
        assertEquals(gol.id, settings.activeVehicleId.first())
        assertNull(saved.firstOrNull { it.color == "Branco" })
    }
}
