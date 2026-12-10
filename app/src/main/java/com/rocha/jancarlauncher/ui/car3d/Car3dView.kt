package com.rocha.jancarlauncher.ui.car3d

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.rocha.jancarlauncher.ui.components.focusRing
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import io.github.sceneview.Scene
import io.github.sceneview.material.setBaseColorFactor
import io.github.sceneview.math.Position
import io.github.sceneview.math.colorOf
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.model.materialInstances
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes

// =============================================================================
// Visor 3D compartilhado do carro (Painel + tela 3D). Mesma cena, dois usos:
//  - Painel: camera fixa, sem orbita (o toque abre a fileira de cores).
//  - Tela 3D: orbita por toque (arrastar gira, pinca = zoom).
//
// SUPOSICOES DE API DO SCENEVIEW 2.3.0 (io.github.sceneview:sceneview:2.3.0)
// Confirmadas no sources jar 2.3.0 do Maven Central (nao compiladas aqui:
// nao ha JDK/Gradle/Android SDK nesta VM; a compilacao de verdade so
// acontece no GitHub Actions):
//  - `Scene(...)` (io.github.sceneview.Scene): parametros usados: engine,
//    modelLoader, cameraNode, cameraManipulator, childNodes. Os demais
//    (mainLightNode, environment, view, renderer...) ficam no padrao da
//    biblioteca (luz direcional + IBL proprios). `cameraManipulator` e
//    anulavel e tem padrao (orbita); passar null = camera fixa, sem gesto.
//  - `rememberEngine()`, `rememberModelLoader(engine)`,
//    `rememberCameraNode(engine) { position = ... }`,
//    `rememberNodes()` (MutableStateList<Node>; no dispose destroi os nos),
//    `rememberCameraManipulator(orbitHomePosition, targetPosition)`.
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
//  - `Node.lookAt(targetWorldPosition, smooth)` (io.github.sceneview.node.Node):
//    gira o no para olhar o alvo; usado para mirar a camera do Painel
//    (sem ele a camera olha para -Z e o carro sai cortado do quadro).
//  - `Node.position` e gravavel; a posicao da camera e reaplicada quando
//    a carroceria muda (o remember do no nao recria o no).
//  - `Node.destroy()` destroi a entidade do no; o FilamentAsset fica no
//    ModelLoader ate sair da tela (o loader e destruido no dispose do
//    rememberModelLoader). Trocar de carroceria dentro da tela descarta o
//    no antigo, mas o asset antigo so sai da memoria ao sair da tela.
// =============================================================================

/** Nome do material da lataria nos GLBs de assets/models (ver tools/gen_glb.py). */
const val BODY_MATERIAL_NAME = "body"

/** Indice do material "body" no array de material instances (ver tools/gen_glb.py). */
const val BODY_MATERIAL_INDEX = 0

/** Prata padrao quando a cor nao corresponde a nenhum [CarPaint]. */
val DEFAULT_SILVER = Color(0xFFC0C4C9)

/**
 * Camera do Painel e da tela 3D: vista 3/4 da frente (a frente do carro e
 * +X nos GLBs), 33 graus para o lado e 14 graus acima, mirando o centro
 * do carro (0, 0.6, 0).
 *
 * A DISTANCIA FOI CALCULADA para cada carroceria (tools/render_car.py,
 * lente 28 mm do SceneView = 46,4 graus de FOV vertical): e a menor
 * distancia em que o modelo inteiro cabe no visor com margem (NDC 0,86).
 * Painel: proporcao 372x210 dp. Tela 3D (orbita): proporcao 1,6 (o pior
 * caso entre as proporcoes plausiveis; mais largo so precisa de menos
 * distancia). Um carro maior (pickup, 4,70 m) fica mais longe que o
 * hatch (3,90 m), para cada um encher o quadro sem cortar.
 *
 * ATENCAO: a posicao sozinha NAO mira a camera. Sem manipulador de
 * orbita, o `CameraNode` olha para -Z do mundo: com a camera em
 * (3, 1.5, 5) o carro aparecia deslocado para a esquerda e cortado ao
 * meio no Painel (print da Mayra no Appetize, 2026-12-10). Por isso o
 * [Car3dModel] chama `cameraNode.lookAt(alvo)` (API confirmada no
 * sources jar 2.3.0: `Node.lookAt(targetWorldPosition, smooth)`).
 */
val PANEL_TARGET = Position(0f, 0.6f, 0f)

/** Camera do Painel por tipo de carroceria (proporcao 372x210 dp). */
fun panelCameraForBodyType(bodyType: String): Position = when (bodyType.lowercase()) {
    "sedan" -> Position(2.23f, 1.62f, 3.44f)
    "suv" -> Position(2.15f, 1.58f, 3.31f)
    "pickup" -> Position(2.33f, 1.67f, 3.59f)
    else -> Position(2.03f, 1.53f, 3.12f) // hatch (e qualquer outro)
}

/** Camera inicial da tela 3D (orbita) por tipo de carroceria. */
fun orbitCameraForBodyType(bodyType: String): Position = when (bodyType.lowercase()) {
    "sedan" -> Position(2.44f, 1.72f, 3.76f)
    "suv" -> Position(2.35f, 1.68f, 3.62f)
    "pickup" -> Position(2.55f, 1.77f, 3.93f)
    else -> Position(2.13f, 1.58f, 3.29f) // hatch (e qualquer outro)
}

sealed interface CarModelLoad {
    data object Loading : CarModelLoad
    data class Loaded(val instance: ModelInstance) : CarModelLoad
    data object Failed : CarModelLoad
}

/** Tipos de carroceria aceitos; qualquer outro vira "hatch". */
private val BODY_TYPES = setOf("hatch", "sedan", "suv", "pickup")

/**
 * Asset do modelo 3D generico do tipo de carroceria [bodyType] ("hatch",
 * "sedan", "suv" ou "pickup", minusculo). Todo veiculo do catalogo tem um
 * tipo valido, entao todo veiculo ativo tem seu proprio 3D no Painel —
 * nenhum fica preso ao modelo do Palio.
 */
fun modelAssetForBodyType(bodyType: String): String {
    val safe = bodyType.lowercase().takeIf { it in BODY_TYPES } ?: "hatch"
    return "models/$safe.glb"
}

/** Cor Compose da lataria para um [CarPaint]; "Original" = prata. */
fun paintToColor(paint: CarPaint): Color = paint.swatch?.let { Color(it) } ?: DEFAULT_SILVER

/** [CarPaint] cuja amostra corresponde a [colorArgb]; qualquer outro vira Original. */
fun paintForArgb(colorArgb: Long): CarPaint =
    CarPaint.entries.firstOrNull { it.swatch == colorArgb } ?: CarPaint.Original

/**
 * Pinta a lataria alterando o `baseColorFactor` do material "body".
 * Devolve false quando nenhum material "body" foi encontrado (a cor fica
 * como estava no GLB e a tela avisa, em vez de recolorir pecas erradas).
 */
fun applyBodyColor(instance: ModelInstance, color: Color): Boolean {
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
    // light=4, tail=5, rim=6, cada peca tem uma primitiva e o no "body" e o
    // primeiro; o indice 0 e, por isso, sempre uma instancia do material
    // "body" — nunca "glass" nem "tire". (O fallback antigo usava o indice
    // de instancia renderizavel como indice do array e pintava o vidro.)
    return all.getOrNull(BODY_MATERIAL_INDEX)?.let { listOf(it) } ?: emptyList()
}

/**
 * Modelo 3D generico do carro, na cor [paint] (so a lataria — vidro, pneu
 * e roda nunca mudam de cor).
 *
 * [bodyType] e um de "hatch", "sedan", "suv" ou "pickup" (minusculo).
 * [orbitEnabled] = true gira com o dedo (tela 3D); false deixa a camera
 * fixa (Painel — o toque no modelo abre a fileira de cores).
 * [onColorApplied] recebe false quando a cor nao pode ser aplicada ao
 * modelo carregado (a tela avisa, em vez de recolorir pecas erradas).
 */
@Composable
fun Car3dModel(
    bodyType: String,
    paint: CarPaint,
    modifier: Modifier = Modifier,
    orbitEnabled: Boolean = false,
    /**
     * Posicao da camera. null = camera do Painel calculada para o tipo de
     * carroceria ([panelCameraForBodyType]); a tela 3D passa a dela
     * ([orbitCameraForBodyType]).
     */
    cameraPosition: Position? = null,
    targetPosition: Position = PANEL_TARGET,
    onColorApplied: (Boolean) -> Unit = {},
) {
    val assetPath = modelAssetForBodyType(bodyType)
    var loadState by remember { mutableStateOf<CarModelLoad>(CarModelLoad.Loading) }
    var loadAttempt by remember { mutableIntStateOf(0) }

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val childNodes = rememberNodes()
    val camPos = cameraPosition ?: panelCameraForBodyType(bodyType)
    val cameraNode = rememberCameraNode(engine) {
        position = camPos
    }
    // A camera precisa OLHAR para o alvo: sem manipulador de orbita ela
    // olha para -Z do mundo e o carro sai deslocado/cortado do quadro.
    // Com orbita o manipulador tambem mira o alvo; o lookAt inicial nao
    // atrapalha (mesma posicao, mesmo alvo).
    LaunchedEffect(camPos, targetPosition) {
        cameraNode.position = camPos
        cameraNode.lookAt(targetPosition, smooth = false)
    }
    // Sem orbita, o manipulador e null (camera fixa); com orbita, arrastar
    // gira, pinca = zoom. O parametro e estavel por uso (nunca troca em
    // tempo de execucao na mesma tela).
    val manipulator = if (orbitEnabled) {
        rememberCameraManipulator(
            orbitHomePosition = camPos,
            targetPosition = targetPosition,
        )
    } else {
        null
    }

    // Carrega o GLB de forma assincrona; null no callback = falha de carga.
    LaunchedEffect(assetPath, loadAttempt) {
        val attempt = loadAttempt
        loadState = CarModelLoad.Loading
        modelLoader.loadModelInstanceAsync(assetPath) { instance ->
            if (loadAttempt == attempt) {
                loadState = if (instance == null) CarModelLoad.Failed else CarModelLoad.Loaded(instance)
            }
        }
    }

    // Coloca o modelo carregado na cena (descarta o no anterior, se houver).
    LaunchedEffect(loadState) {
        childNodes.toList().forEach { it.destroy() }
        childNodes.clear()
        val loaded = loadState as? CarModelLoad.Loaded ?: return@LaunchedEffect
        childNodes += ModelNode(loaded.instance, autoAnimate = false)
    }

    // Troca a cor da lataria sempre que o modelo ou a cor muda.
    val paintColor = paintToColor(paint)
    LaunchedEffect(loadState, paintColor) {
        val loaded = loadState as? CarModelLoad.Loaded ?: return@LaunchedEffect
        onColorApplied(applyBodyColor(loaded.instance, paintColor))
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        when (loadState) {
            CarModelLoad.Loading -> BasicText(
                "Carregando modelo 3D…",
                style = JancarType.body.copy(color = JTheme.colors.faint),
            )
            CarModelLoad.Failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText(
                    "Não consegui carregar o modelo 3D.",
                    style = JancarType.body.copy(color = JTheme.colors.fg),
                )
                Box(
                    Modifier
                        .border(1.dp, JTheme.colors.surfaceBorder, RoundedCornerShape(14.dp))
                        .background(JTheme.colors.surface, RoundedCornerShape(14.dp))
                        .focusRing(RoundedCornerShape(14.dp))
                        .clickable(onClickLabel = "Tentar novamente") { loadAttempt++ }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        "Tentar novamente",
                        style = JancarType.chip.copy(color = JTheme.colors.fg),
                    )
                }
            }
            is CarModelLoad.Loaded -> Scene(
                modifier = Modifier.fillMaxSize(),
                engine = engine,
                modelLoader = modelLoader,
                cameraNode = cameraNode,
                cameraManipulator = manipulator,
                childNodes = childNodes,
            )
        }
    }
}
