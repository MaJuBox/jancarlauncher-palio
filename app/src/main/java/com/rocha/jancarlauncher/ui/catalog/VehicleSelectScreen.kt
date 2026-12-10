package com.rocha.jancarlauncher.ui.catalog

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.catalog.CatalogBrand
import com.rocha.jancarlauncher.catalog.CatalogModel
import com.rocha.jancarlauncher.catalog.SavedVehicle
import com.rocha.jancarlauncher.catalog.VehicleCatalog
import com.rocha.jancarlauncher.catalog.VehicleStore
import com.rocha.jancarlauncher.settings.SettingsStore
import com.rocha.jancarlauncher.ui.car3d.CarPaint
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Meus veículos (Mya Car MULTIMARCAS, etapa 2): lista dos veículos salvos, com o ativo marcado; tocar num
 * veículo troca o ativo; dá para adicionar um novo (formulário em etapas, só com opções do catálogo),
 * excluir (com confirmação) e ver o ativo em 3D. Sem veículo salvo, o ativo é o Palio 2001 prata.
 *
 * Recebe o [SettingsStore] como parâmetro (não lê o JancarApp diretamente) para a tela ser testável e
 * reutilizável. O catálogo (`assets/catalog/vehicles.json`) é carregado fora da thread da tela.
 */
@Composable
fun VehicleSelectRoute(
    settings: SettingsStore,
    onBack: () -> Unit,
    onOpen3d: (SavedVehicle) -> Unit,
) {
    val context = LocalContext.current
    val c = JTheme.colors
    val scope = rememberCoroutineScope()
    val store = remember(settings) { VehicleStore(settings) }

    var brands by remember { mutableStateOf<List<CatalogBrand>>(emptyList()) }
    var catalogFailed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { VehicleCatalog.load(context) }
        brands = loaded
        catalogFailed = loaded.isEmpty()
    }

    val saved by settings.vehicles.collectAsState(initial = emptyList())
    val activeId by settings.activeVehicleId.collectAsState(initial = null)
    val display = remember(saved) { store.displayList(saved) }
    val active = remember(saved, activeId) { store.resolveActive(saved, activeId) }
    var toDelete by remember { mutableStateOf<SavedVehicle?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(c.bg).verticalScroll(rememberScrollState())
            .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
            Spacer(Modifier.width(16.dp))
            BasicText("MEUS VEÍCULOS", style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
        }
        BasicText(
            "Toque num veículo para usar ele na tela do Carro. O 3D mostra um modelo genérico do tipo de " +
                "carroceria, na cor escolhida — não é o modelo exato do carro.",
            style = JancarType.body.copy(color = c.muted),
        )
        if (catalogFailed) {
            BasicText(
                "Não consegui carregar o catálogo de veículos (arquivo do catálogo com problema). " +
                    "Os veículos já salvos continuam funcionando.",
                style = JancarType.body.copy(color = c.muted),
            )
        }

        if (showForm) {
            AddVehicleForm(
                brands = brands,
                onCancel = { showForm = false },
                onSaved = { vehicle ->
                    scope.launch {
                        store.saveVehicle(vehicle)
                        showForm = false
                        Toast.makeText(context, "${vehicle.displayName} adicionado e em uso.", Toast.LENGTH_SHORT).show()
                    }
                },
            )
        } else {
            // Lista dos veículos salvos (ou só o Palio padrão, quando ainda não há nenhum).
            display.forEach { vehicle ->
                val isActive = vehicle.id == active.id
                val isSaved = saved.any { it.id == vehicle.id }
                VehicleCard(
                    vehicle = vehicle,
                    active = isActive,
                    onSelect = {
                        if (isSaved) scope.launch { store.setActiveVehicle(vehicle.id) }
                    },
                    onOpen3d = { onOpen3d(vehicle) },
                    onDelete = if (isSaved) ({ toDelete = vehicle }) else null,
                )
            }
            if (saved.isEmpty()) {
                BasicText(
                    "Este é o veículo inicial (Palio 2001 prata). Adicione o seu veículo abaixo para trocar.",
                    style = JancarType.appTag.copy(color = c.muted),
                )
            }
            VehicleButton(
                label = "Adicionar veículo",
                accent = true,
                enabled = brands.isNotEmpty(),
                onClick = { showForm = true },
            )
            if (brands.isEmpty() && !catalogFailed) {
                BasicText("Carregando o catálogo…", style = JancarType.appTag.copy(color = c.muted))
            }
        }

        // Confirmação de exclusão (em linha, sem diálogo do sistema).
        toDelete?.let { victim ->
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier.fillMaxWidth().clip(shape).background(c.surface)
                    .border(2.dp, c.accent, shape).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText(
                    "Excluir ${victim.displayName}?",
                    style = JancarType.panelTitle.copy(color = c.fg),
                )
                BasicText(
                    "O veículo some da lista. Se era o ativo, o primeiro da lista vira o ativo.",
                    style = JancarType.body.copy(color = c.muted),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VehicleButton(label = "Excluir", accent = true, onClick = {
                        scope.launch {
                            store.deleteVehicle(victim.id)
                            toDelete = null
                            Toast.makeText(context, "Veículo excluído.", Toast.LENGTH_SHORT).show()
                        }
                    })
                    VehicleButton(label = "Cancelar", onClick = { toDelete = null })
                }
            }
        }
    }
}

@Composable
private fun VehicleCard(
    vehicle: SavedVehicle,
    active: Boolean,
    onSelect: () -> Unit,
    onOpen3d: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val paint = CarPaint.fromName(vehicle.color)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface)
            .border(2.dp, if (active) c.accent else c.surfaceBorder, shape)
            .clickable(onClickLabel = "Usar ${vehicle.displayName}") { onSelect() }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(vehicle.displayName, style = JancarType.panelTitle.copy(color = c.fg), modifier = Modifier.weight(1f))
            if (active) BasicText("EM USO", style = JancarType.chip.copy(color = c.accent, fontWeight = FontWeight.W700))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(18.dp).clip(CircleShape)
                    .background(Color(paint.swatch ?: 0xFFC0C0C0)).border(1.dp, c.surfaceBorder, CircleShape),
            )
            BasicText(
                "${vehicle.generation} · ${vehicle.engine} · ${vehicle.fuel} · ${paint.label}",
                style = JancarType.appTag.copy(color = c.muted),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (active) VehicleButton(label = "Ver em 3D", accent = true, onClick = onOpen3d)
            if (onDelete != null) VehicleButton(label = "Excluir", onClick = onDelete)
        }
    }
}

/** Passos do formulário de novo veículo, na ordem: marca → modelo → ano → geração → versão → motor → combustível → cor. */
private val FORM_STEPS = listOf("Marca", "Modelo", "Ano", "Geração", "Versão", "Motor", "Combustível", "Cor")

@Composable
private fun AddVehicleForm(
    brands: List<CatalogBrand>,
    onCancel: () -> Unit,
    onSaved: (SavedVehicle) -> Unit,
) {
    val c = JTheme.colors
    var step by remember { mutableIntStateOf(0) }
    var brand by remember { mutableStateOf<CatalogBrand?>(null) }
    var model by remember { mutableStateOf<CatalogModel?>(null) }
    var year by remember { mutableIntStateOf(0) }
    var generation by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf("") }
    var fuel by remember { mutableStateOf("") }

    // Opções do passo atual — só as do catálogo, e só as do que já foi escolhido (ex.: modelos da marca).
    val options: List<String> = when (step) {
        0 -> brands.map { it.name }
        1 -> brand?.models?.map { it.name }.orEmpty()
        2 -> model?.years?.map { it.toString() }.orEmpty()
        3 -> model?.generations.orEmpty()
        4 -> model?.versions.orEmpty()
        5 -> model?.engines.orEmpty()
        6 -> model?.fuels.orEmpty()
        7 -> model?.colors.orEmpty()
        else -> emptyList()
    }
    // Resumo do que já foi escolhido, para a usuária não se perder no meio do formulário.
    val summary = listOfNotNull(
        brand?.name,
        model?.name,
        year.takeIf { it != 0 }?.toString(),
        generation.takeIf { it.isNotBlank() },
        version.takeIf { it.isNotBlank() },
        engine.takeIf { it.isNotBlank() },
        fuel.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    fun choose(option: String) {
        when (step) {
            0 -> {
                brand = brands.firstOrNull { it.name == option }
                // Trocar a marca invalida tudo o que dependia dela.
                model = null; year = 0; generation = ""; version = ""; engine = ""; fuel = ""
            }
            1 -> {
                model = brand?.models?.firstOrNull { it.name == option }
                // Trocar o modelo invalida ano, geração, versão, motor e combustível.
                year = 0; generation = ""; version = ""; engine = ""; fuel = ""
            }
            2 -> year = option.toIntOrNull() ?: 0
            3 -> generation = option
            4 -> version = option
            5 -> engine = option
            6 -> fuel = option
            7 -> {
                // Último passo: a cor fecha o veículo e salva.
                val b = brand ?: return
                val m = model ?: return
                onSaved(
                    SavedVehicle(
                        id = UUID.randomUUID().toString(),
                        brandId = b.id,
                        brandName = b.name,
                        modelId = m.id,
                        modelName = m.name,
                        year = year,
                        generation = generation,
                        version = version,
                        engine = engine,
                        fuel = fuel,
                        color = option,
                        bodyType = m.bodyType,
                    ),
                )
                return
            }
        }
        if (step < FORM_STEPS.size - 1) step++
    }

    fun back() {
        if (step > 0) step-- else onCancel()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                "NOVO VEÍCULO",
                style = JancarType.panelTitle.copy(color = c.fg),
                modifier = Modifier.weight(1f),
            )
            BasicText(
                "Passo ${step + 1} de ${FORM_STEPS.size}",
                style = JancarType.chip.copy(color = c.muted),
            )
        }
        if (summary.isNotBlank()) {
            BasicText(summary, style = JancarType.body.copy(color = c.muted))
        }
        BasicText(
            "Escolha ${FORM_STEPS[step].lowercase()}:",
            style = JancarType.panelTitle.copy(color = c.fg),
        )
        if (options.isEmpty()) {
            BasicText(
                "Sem opções neste passo — volte e escolha outra opção.",
                style = JancarType.body.copy(color = c.muted),
            )
        } else if (step == 2) {
            // Anos em grade de 4 por linha (a lista é longa).
            options.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { option ->
                        OptionChip(option, Modifier.weight(1f), selected = option == year.toString()) { choose(option) }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            options.forEach { option ->
                OptionRow(option, step == 7, selected = false) { choose(option) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VehicleButton(label = if (step == 0) "Cancelar" else "Voltar", onClick = ::back)
        }
    }
}

@Composable
private fun OptionRow(label: String, withSwatch: Boolean, selected: Boolean, onClick: () -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) c.accent.copy(alpha = 0.22f) else c.surface)
            .border(1.dp, c.surfaceBorder, shape)
            .clickable(onClickLabel = "Escolher $label") { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (withSwatch) {
            val paint = CarPaint.fromName(label)
            Box(
                Modifier.size(18.dp).clip(CircleShape)
                    .background(Color(paint.swatch ?: 0xFFC0C0C0)).border(1.dp, c.surfaceBorder, CircleShape),
            )
        }
        BasicText(label, style = JancarType.chip.copy(color = c.fg))
    }
}

@Composable
private fun OptionChip(label: String, modifier: Modifier = Modifier, selected: Boolean, onClick: () -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.clip(shape).background(if (selected) c.accent.copy(alpha = 0.22f) else c.surface)
            .border(1.dp, if (selected) c.accent else c.surfaceBorder, shape)
            .clickable(onClickLabel = "Escolher $label") { onClick() }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = c.fg))
    }
}

@Composable
private fun VehicleButton(
    label: String,
    onClick: () -> Unit,
    accent: Boolean = false,
    enabled: Boolean = true,
) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.clip(shape)
            .background(if (accent) c.accent.copy(alpha = 0.22f) else c.surfaceHover)
            .clickable(enabled = enabled, onClickLabel = label) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = if (enabled) c.fg else c.muted))
    }
}
