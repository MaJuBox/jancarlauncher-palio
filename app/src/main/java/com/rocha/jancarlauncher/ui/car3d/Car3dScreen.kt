package com.rocha.jancarlauncher.ui.car3d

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.android.filament.MaterialInstance
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.focusRing
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import io.github.sceneview.Scene
import io.github.sceneview.material.setBaseColorFactor
import io.github.sceneview.math.Position
import io.github.sceneview.math.colorOf
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.model.materialInstances
import io.github.sceneview.model.model
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes

// =============================================================================
// SUPOSICOES DE API DO SCENEVIEW 2.3.0 (io.github.sceneview:sceneview:2.3.0)
// Verificadas no sources jar 2.3.0 publicado no Maven Central (nao compiladas
// aqui: nao ha JDK/Gradle/Android SDK nesta VM; a compilacao de verdade so
// acontece no GitHub Actions). O coordenador deve revisar cada item:
//  - `Scene(...)` (io.github.sceneview.Scene): composable do viewport Filament.
//    Parametros usados: engine, modelLoader, cameraNode, cameraManipulator,
//    childNodes. Os demais (mainLightNode, environment, view, renderer...)
//    ficam no padrao da biblioteca (luz direcional + IBL proprios).
//  - `rememberEngine()`, `rememberModelLoader(engine)`,
//    `rememberCameraNode(engine) { position = ... }`,
//    `rememberNodes()` (MutableStateList<Node>; no dispose destroi os nos),
//    `rememberCameraManipulator(orbitHomePosition, targetPosition)`
//    (orbita por toque: arrastar gira, pinca = zoom, dois dedos = pan).
//  - `ModelLoader.loadModelInstanceAsync(fileLocation, onResult)`:
//    carrega de assets ("models/hatch.glb"); onResult recebe null se falhar.
//  - `ModelNode(modelInstance, autoAnimate = false)`: no imperativo
//    (io.github.sceneview.node.ModelNode); entra na cena via `childNodes`.
//  - Troca de cor: `ModelInstance.materialInstances`
//    (Array<MaterialInstance>, extensao em io.github.sceneview.model) +
//    `MaterialInstance.setBaseColorFactor(color)` (extensao em
//    io.github.sceneview.material; parametro "baseColorFactor" do material
//    PBR do glTF) com `colorOf(Color)` (io.github.sceneview.math).
//    O material da lataria e localizado pelo NOME "body":
//    `MaterialInstance.name` ou `MaterialInstance.material.name`
//    (ambos existem no Filament 1.56.0). Fallback: a instancia de indice 0
//    do array de material instances — em tools/gen_glb.py a ordem dos
//    materiais e body=0, glass=1, tire=2, trim=3, light=4, tail=5 e cada
//    peca tem uma primitiva, com o no "body" primeiro; o indice 0 e, por
//    isso, sempre uma instancia do material "body". NUNCA usar o indice
//    de instancia renderizavel (`renderableManager.getInstance`) como
//    indice do array: ele nao corresponde ao material certo e ja pintou
//    o vidro de vermelho ("nuvem vermelha sobre o carro todo"). Se nem
//    o nome nem o indice 0 acharem nada, a troca de cor so nao acontece
//    e a tela avisa (nao recolore pecas erradas).
//  - `Position` e typealias de Float3 (x, y, z em metros); os GLBs foram
//    gerados em metros, com a origem no centro do carro e o chao em y=0.
//  - `Node.destroy()` destroi a entidade do no; o FilamentAsset fica no
//    ModelLoader ate sair da tela (o loader e destruido no dispose do
//    rememberModelLoader). Trocar de carroceria dentro da tela descarta o
//    no antigo, mas o asset antigo so sai da memoria ao sair da tela.
// =============================================================================

/** Nome do material da lataria nos GLBs de assets/models (ver tools/gen_glb.py). */
private const val BODY_MATERIAL_NAME = "body"

/** Prata padrao quando a cor inicial nao corresponde a nenhum [CarPaint]. */
private val DEFAULT_SILVER = Color(0xFFC0C4C9)

/** Camera inicial: vista 3/4 da frente (a frente do carro e +X nos GLBs). */
private const val CAM_X = 3.2f
private const val CAM_Y = 1.6f
private const val CAM_Z = 5.4f
private const val TARGET_Y = 0.65f

private sealed interface ModelLoad {
    data object Loading : ModelLoad
    data class Loaded(val instance: ModelInstance) : ModelLoad
    data object Failed : ModelLoad
}

/** Tipos de carroceria aceitos por [Car3dRoute]; qualquer outro vira "hatch". */
private val BODY_TYPES = setOf("hatch", "sedan", "suv", "pickup")

/**
 * Visualizador 3D generico de veiculo (frente B, etapa 3 do PROJETO Mya Car).
 *
 * [bodyType] e um de "hatch", "sedan", "suv" ou "pickup" (minusculo);
 * [colorArgb] e a cor inicial da lataria (ARGB, ex. [CarPaint.swatch]);
 * [title] e o nome exibido no cabecalho. O modelo e GENERICO por tipo de
 * carroceria — nunca o modelo exato do veiculo — e a tela sempre avisa isso.
 */
@Composable
fun Car3dRoute(bodyType: String, colorArgb: Long, title: String, onBack: () -> Unit) {
    val safeBodyType = bodyType.lowercase().takeIf { it in BODY_TYPES } ?: "hatch"
    val assetPath = "models/$safeBodyType.glb"
    var paint by remember(colorArgb) { mutableStateOf(paintForArgb(colorArgb)) }
    var loadState by remember { mutableStateOf<ModelLoad>(ModelLoad.Loading) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var colorApplied by remember { mutableStateOf(true) }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val childNodes = rememberNodes()
    val cameraNode = rememberCameraNode(engine) {
        position = Position(CAM_X, CAM_Y, CAM_Z)
    }

    // Carrega o GLB de forma assincrona; null no callback = falha de carga.
    LaunchedEffect(assetPath, loadAttempt) {
        val attempt = loadAttempt
        loadState = ModelLoad.Loading
        modelLoader.loadModelInstanceAsync(assetPath) { instance ->
            if (loadAttempt == attempt) {
                loadState = if (instance == null) ModelLoad.Failed else ModelLoad.Loaded(instance)
            }
        }
    }

    // Coloca o modelo carregado na cena (descarta o no anterior, se houver).
    LaunchedEffect(loadState) {
        childNodes.toList().forEach { it.destroy() }
        childNodes.clear()
        val loaded = loadState as? ModelLoad.Loaded ?: return@LaunchedEffect
        childNodes += ModelNode(loaded.instance, autoAnimate = false)
    }

    // Troca a cor da lataria sempre que o modelo ou a cor muda.
    val paintColor = paint.toColor()
    LaunchedEffect(loadState, paintColor) {
        val loaded = loadState as? ModelLoad.Loaded ?: return@LaunchedEffect
        colorApplied = applyBodyColor(loaded.instance, paintColor)
    }

    JancarTheme(dark = true) {
        val c = JTheme.colors
        Column(
            Modifier.fillMaxSize().background(Color(0xFF060709))
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                JIconButton(JIcons.Back, "Voltar", onBack)
                Spacer(Modifier.width(16.dp))
                BasicText(title.uppercase(), style = JancarType.caption.copy(color = c.faint))
            }
            // Aviso obrigatorio: o modelo 3D e generico, nao e o carro exato.
            BasicText(
                "Representação genérica — não é o modelo exato do veículo.",
                style = JancarType.appTag.copy(color = c.muted),
                modifier = Modifier.padding(top = 10.dp),
            )
            Box(
                Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (loadState) {
                    ModelLoad.Loading -> BasicText(
                        "Carregando modelo 3D…",
                        style = JancarType.body.copy(color = c.faint),
                    )
                    ModelLoad.Failed -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        BasicText(
                            "Não consegui carregar o modelo 3D.",
                            style = JancarType.body.copy(color = c.fg),
                        )
                        Box(
                            Modifier
                                .border(1.dp, c.surfaceBorder, RoundedCornerShape(14.dp))
                                .background(c.surface, RoundedCornerShape(14.dp))
                                .focusRing(RoundedCornerShape(14.dp))
                                .clickable(onClickLabel = "Tentar novamente") { loadAttempt++ }
                                .padding(horizontal = 22.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                "Tentar novamente",
                                style = JancarType.chip.copy(color = c.fg),
                            )
                        }
                    }
                    is ModelLoad.Loaded -> Scene(
                        modifier = Modifier.fillMaxSize(),
                        engine = engine,
                        modelLoader = modelLoader,
                        cameraNode = cameraNode,
                        cameraManipulator = rememberCameraManipulator(
                            orbitHomePosition = Position(CAM_X, CAM_Y, CAM_Z),
                            targetPosition = Position(0f, TARGET_Y, 0f),
                        ),
                        childNodes = childNodes,
                    )
                }
            }
            if (loadState is ModelLoad.Loaded && !colorApplied) {
                BasicText(
                    "Não consegui trocar a cor deste modelo.",
                    style = JancarType.appTag.copy(color = c.muted),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            PaintPicker(
                current = paint,
                onPick = { paint = it },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
            )
        }
    }
}

/** Cor Compose da lataria para um [CarPaint]; "Original" = prata. */
private fun CarPaint.toColor(): Color = swatch?.let { Color(it) } ?: DEFAULT_SILVER

/** [CarPaint] cuja amostra corresponde a [colorArgb]; qualquer outro vira Original. */
private fun paintForArgb(colorArgb: Long): CarPaint =
    CarPaint.entries.firstOrNull { it.swatch == colorArgb } ?: CarPaint.Original

/**
 * Pinta a lataria alterando o `baseColorFactor` do material "body".
 * Devolve false quando nenhum material "body" foi encontrado (a cor fica
 * como estava no GLB e a tela avisa, em vez de recolorir pecas erradas).
 */
private fun applyBodyColor(instance: ModelInstance, color: Color): Boolean {
    val targets = bodyMaterialInstances(instance)
    if (targets.isEmpty()) return false
    val sceneColor = colorOf(color)
    targets.forEach { it.setBaseColorFactor(sceneColor) }
    return true
}

/** Instancias de material da lataria: por nome do material, ou pelo indice 0 (ver cabecalho). */
private fun bodyMaterialInstances(instance: ModelInstance): List<MaterialInstance> {
    val all = instance.materialInstances.toList()
    val byName = all.filter {
        it.name == BODY_MATERIAL_NAME || it.material.name == BODY_MATERIAL_NAME
    }
    if (byName.isNotEmpty()) return byName
    // Fallback deterministico: indice 0 do array de material instances.
    // Em tools/gen_glb.py os materiais sao body=0, glass=1, tire=2, trim=3,
    // light=4, tail=5, cada peca tem uma primitiva e o no "body" e o
    // primeiro; o indice 0 e, por isso, sempre uma instancia do material
    // "body" — nunca "glass" nem "tire". (O fallback antigo usava o indice
    // de instancia renderizavel como indice do array e pintava o vidro.)
    return all.getOrNull(BODY_MATERIAL_INDEX)?.let { listOf(it) } ?: emptyList()
}

/** Indice do material "body" no array de material instances (ver tools/gen_glb.py). */
private const val BODY_MATERIAL_INDEX = 0
