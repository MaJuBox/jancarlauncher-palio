package com.rocha.jancarlauncher.ui.home

import com.rocha.jancarlauncher.ui.components.noFocus
import com.rocha.jancarlauncher.ui.components.focusRing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.R
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType
import com.rocha.jancarlauncher.ui.theme.ScreenStyles

/**
 * Galeria "Escolher tema": abre segurando o botão de tema da Home ou pelo painel de brilho. São 6 **pacotes** prontos
 * (pedido do dono, 2026-12-05: "no máximo 10 combinações pré-setadas, não quero ficar mudando cada tela"): cada um traz o
 * Home e as variações de Boas-vindas, Gaveta, Painel combinando. Miniatura = o fundo de circuito com o esquema do Home por
 * cima; toque aplica tudo na hora e fica salvo.
 */
@Composable
fun ThemePicker(
    current: ThemePreset,
    onPick: (ThemePreset) -> Unit,
    onClose: () -> Unit,
) {
    val c = JTheme.colors
    val backdrop = painterResource(R.drawable.bg_circuito)
    // D-pad: ao abrir, o foco vai para o cartão do tema atual (sem isso nenhum elemento ficava focado).
    val currentFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { currentFocus.requestFocus() }
    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            // Engole os toques: nada da Home por baixo reage com a galeria aberta.
            .noFocus().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Image(backdrop, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.88f)))
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JIconButton(JIcons.Close, "Fechar", onClose, size = 52.dp, iconSize = 22.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    BasicText("Escolher tema", style = JancarType.panelTitle.copy(color = c.fg, fontSize = 24.sp))
                    BasicText(
                        "Cada tema já traz Home, Boas-vindas, Gaveta e Painel combinando. Toque para aplicar. Claro / escuro troca no botão de sol e lua, no topo da Home.",
                        style = JancarType.appTag.copy(color = c.muted, fontSize = 14.sp),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            // 6 pacotes em 2 fileiras de 3 (2026-12-06): as fileiras dividem a altura que sobra, então a miniatura
            // cresce ou encolhe com a tela e com o Tamanho da interface, sem estourar.
            ThemePreset.entries.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { preset ->
                        ChoiceCard(
                            preset.layout.letter, preset.layout.label,
                            preset.layout.preview.map { ScreenStyles.Block(it.x, it.y, it.w, it.h, it.dark) },
                            preset == current, true, backdrop,
                            Modifier.weight(1f).fillMaxHeight().then(if (preset == current) Modifier.focusRequester(currentFocus) else Modifier),
                        ) { onPick(preset) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                BasicText("Tema: ", style = JancarType.appTag.copy(color = c.muted, fontSize = 14.sp))
                BasicText("${current.layout.letter} · ${current.layout.label}", style = JancarType.appTag.copy(color = c.accent, fontSize = 14.sp, fontWeight = FontWeight.W600))
                Spacer(Modifier.weight(1f))
                BasicText("A tela do Palio fica fiel ao carro em qualquer tema.", style = JancarType.appTag.copy(color = c.faint, fontSize = 14.sp))
            }
        }
    }
}


/** Cartão de uma opção: miniatura (foto + esquema) e o nome; borda de acento na escolhida. */
@Composable
private fun ChoiceCard(
    letter: String?,
    label: String,
    preview: List<ScreenStyles.Block>,
    selected: Boolean,
    ready: Boolean,
    backdrop: Painter,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .background(c.surface)
            .border(2.dp, if (selected) c.accent else c.fg.copy(alpha = 0.08f), shape)
            .focusRing(shape, c.fg).clickable(enabled = ready, role = Role.Button, onClickLabel = "Usar: $label", onClick = onClick)
            .alpha(if (ready) 1f else 0.45f),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Image(backdrop, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x730A0B0F)))
            Canvas(Modifier.fillMaxSize()) {
                for (b in preview) {
                    drawRoundRect(
                        color = when {
                            b.accent -> Color(0xE6EF4444)
                            b.dark -> Color(0xD90A0B0F)
                            else -> Color(0xD9EEF0F2)
                        },
                        topLeft = Offset(b.x * size.width, b.y * size.height),
                        size = Size(b.w * size.width, b.h * size.height),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
            }
        }
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (letter != null) {
                BasicText(letter, style = JancarType.body.copy(color = c.fg, fontWeight = FontWeight.W600))
                Spacer(Modifier.width(6.dp))
            }
            BasicText(label, style = JancarType.appTag.copy(color = if (selected) c.fg else c.muted), maxLines = 1)
        }
    }
}
