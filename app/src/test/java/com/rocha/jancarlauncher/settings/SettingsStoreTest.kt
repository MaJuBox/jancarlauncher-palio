package com.rocha.jancarlauncher.settings

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import com.rocha.jancarlauncher.catalog.VehicleCatalog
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var scope: CoroutineScope
    private lateinit var store: SettingsStore

    @Before fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // OkioStorage em vez de create(File): no teste de JVM o SDK_INT do stub android.jar é 0, e o
        // FileStorage cai em File.renameTo, que no Windows não sobrescreve o arquivo na 2ª gravação.
        // O Okio usa Files.move(REPLACE_EXISTING) independente do SDK_INT. (No aparelho, API ≥ 26,
        // o FileStorage já usa Files.move — o problema é só do ambiente de teste.)
        val storage = OkioStorage(FileSystem.SYSTEM, PreferencesSerializer) {
            File(tmp.root, "settings.preferences_pb").absolutePath.toPath()
        }
        val ds = PreferenceDataStoreFactory.create(storage = storage, scope = scope)
        store = SettingsStore(ds)
    }

    @After fun tearDown() { scope.cancel() }

    @Test fun driveMode_defaultsToNull_andPersists() = runBlocking {
        assertNull(store.driveMode.first())
        store.setDriveMode("Sport")
        assertEquals("Sport", store.driveMode.first())
    }

    @Test fun darkTheme_defaultsToTrue() = runBlocking {
        assertTrue(store.dark.first())
    }

    @Test fun darkTheme_persistsLightChoice() = runBlocking {
        store.setDark(false)
        assertFalse(store.dark.first())
    }

    @Test fun darkTheme_canReturnToDark() = runBlocking {
        store.setDark(false)
        store.setDark(true)
        assertTrue(store.dark.first())
    }

    @Test fun userBrightness_isNullUntilUserChoosesOne() = runBlocking {
        // Sem escolha do usuário o launcher não mexe no brilho da central.
        assertNull(store.userBrightness.first())
    }

    @Test fun userBrightness_persistsValue() = runBlocking {
        store.setUserBrightness(35)
        assertEquals(35, store.userBrightness.first())
    }

    @Test fun lastBootCount_isNullUntilSet() = runBlocking {
        assertNull(store.lastBootCount.first())
        store.setLastBootCount(12)
        assertEquals(12, store.lastBootCount.first())
    }

    @Test fun nightMode_defaultsToNotApplied() = runBlocking {
        assertFalse(store.nightModeApplied.first())
    }

    @Test fun nightMode_applyGuardsPreviousStateAndSwitchesToNight() = runBlocking {
        store.setDark(false)
        store.setUserBrightness(80)
        store.applyNightMode(previousDark = false, previousBrightness = 80)

        assertTrue(store.nightModeApplied.first())
        assertTrue(store.dark.first())
        assertEquals(NightModePolicy.NIGHT_BRIGHTNESS, store.userBrightness.first())
        assertFalse(store.preNightDark.first())
        assertEquals(80, store.preNightBrightness.first())
    }

    @Test fun nightMode_applyNeverTouchesBrightnessTheUserNeverChose() = runBlocking {
        store.applyNightMode(previousDark = false, previousBrightness = null)
        assertNull(store.userBrightness.first())
    }

    @Test fun nightMode_restoreBringsBackThePreviousState() = runBlocking {
        store.applyNightMode(previousDark = false, previousBrightness = 80)
        store.restoreDayMode(dark = false, brightness = 80)

        assertFalse(store.nightModeApplied.first())
        assertFalse(store.dark.first())
        assertEquals(80, store.userBrightness.first())
    }

    @Test fun fuelPrices_defaultNull_andPersist() = runBlocking {
        assertNull(store.gasPriceCents.first())
        assertNull(store.ethanolPriceCents.first())
        store.setGasPriceCents(619)
        store.setEthanolPriceCents(429)
        assertEquals(619, store.gasPriceCents.first())
        assertEquals(429, store.ethanolPriceCents.first())
    }

    @Test fun trip_keepsEthanolLiters() = runBlocking {
        store.setTrip(3.0, 40.0, 1.5)
        assertEquals(Triple(3.0, 40.0, 1.5), store.trip.first())
    }

    @Test fun speedLimit_defaultOff_setAndTurnOff() = runBlocking {
        assertNull(store.speedLimit.first())
        store.setSpeedLimit(110)
        assertEquals(110, store.speedLimit.first())
        store.setSpeedLimit(null)
        assertNull(store.speedLimit.first())
    }

    @Test fun resumeMusic_defaultOff_andLastSourcePersists() = runBlocking {
        assertFalse(store.resumeMusic.first())
        assertNull(store.lastSource.first())
        store.setResumeMusic(true)
        store.setLastSource("jancar")
        assertTrue(store.resumeMusic.first())
        assertEquals("jancar", store.lastSource.first())
    }

    @Test fun carPaint_defaultNull_andPersists() = runBlocking {
        assertNull(store.carPaint.first())
        store.setCarPaint("Vermelho")
        assertEquals("Vermelho", store.carPaint.first())
    }

    @Test fun applyPreset_writesHomeAndAllStylesTogether() = runBlocking {
        val styles = mapOf(
            "welcome" to "Canto", "drawer" to "Grade", "alert" to "Faixa",
            "shift" to "Faixa", "empty" to "Atual", "light_dash" to "Foto",
        )
        store.applyPreset("Grade", styles)
        assertEquals("Grade", store.homeLayout.first())
        assertEquals(styles, store.screenStyles.first())
    }

    @Test fun presetsApplied_falseUntilApplied() = runBlocking {
        assertFalse(store.presetsApplied.first())
        store.applyPreset("Atual", emptyMap())
        assertTrue(store.presetsApplied.first())
    }

    // ---- Veículos (Mya Car MULTIMARCAS, etapa 2) ----

    private val palio = VehicleCatalog.defaultVehicle()
    private val gol = palio.copy(
        id = "gol-2012", brandId = "volkswagen", brandName = "Volkswagen",
        modelId = "gol", modelName = "Gol", year = 2012, generation = "G5",
        version = "1.0", engine = "1.0 8V", color = "Branco",
    )

    @Test fun vehicles_defaultEmpty_andActiveIdNull() = runBlocking {
        assertTrue(store.vehicles.first().isEmpty())
        assertNull(store.activeVehicleId.first())
    }

    @Test fun vehicles_saveListsAndActivePersists() = runBlocking {
        store.saveVehicle(palio)
        store.saveVehicle(gol)
        assertEquals(listOf(palio, gol), store.vehicles.first())
        store.setActiveVehicle(gol.id)
        assertEquals(gol.id, store.activeVehicleId.first())
        // Salvar de novo o mesmo id substitui, não duplica.
        store.saveVehicle(gol.copy(color = "Vermelho"))
        assertEquals(2, store.vehicles.first().size)
        assertEquals("Vermelho", store.vehicles.first().last().color)
    }

    @Test fun vehicles_deleteRemovesAndClearsActiveWhenItWasActive() = runBlocking {
        store.saveVehicle(palio)
        store.saveVehicle(gol)
        store.setActiveVehicle(gol.id)
        store.deleteVehicle(gol.id)
        assertEquals(listOf(palio), store.vehicles.first())
        assertNull(store.activeVehicleId.first())
        store.deleteVehicle(palio.id)
        assertTrue(store.vehicles.first().isEmpty())
    }
}
