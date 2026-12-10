package com.rocha.jancarlauncher.ui.builtin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rocha.jancarlauncher.ui.components.CircuitBackdrop
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.OnPhotoSurfaces
import com.rocha.jancarlauncher.ui.components.focusRing
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/** Vermelho de alerta (mesmo tom da aba Falhas): avisos e ações destrutivas. */
internal val BuiltinDanger = Color(0xFFEF4444)

/** Moldura das telas embutidas do tablet: fundo de circuito, cartões translúcidos (mesmo estilo do Modo Técnico). */
@Composable
fun BuiltinScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = JTheme.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        CircuitBackdrop()
        OnPhotoSurfaces {
            Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 28.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JIconButton(JIcons.Back, "Voltar", onBack, size = 52.dp, iconSize = 22.dp)
                    Spacer(Modifier.width(16.dp))
                    BasicText(title, style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
                }
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 18.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    content = content,
                )
            }
        }
    }
}

/** Cartão de uma seção (mesmo formato da área técnica). */
@Composable
fun BuiltinCard(content: @Composable ColumnScope.() -> Unit) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(Dimens.RadiusCard)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.surfaceBorder, shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Título pequeno de seção dentro de um cartão. */
@Composable
fun BuiltinCaption(text: String) {
    BasicText(text, style = JancarType.caption.copy(color = JTheme.colors.muted))
}

/** Linha de texto simples dentro de um cartão. */
@Composable
fun BuiltinBody(text: String, strong: Boolean = false) {
    val c = JTheme.colors
    BasicText(text, style = JancarType.body.copy(color = if (strong) c.fg else c.muted))
}

/** Botão de texto; [accent] = ação principal, [danger] = ação destrutiva (excluir). */
@Composable
fun BuiltinButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    val c = JTheme.colors
    val bg = when {
        !enabled -> c.surfaceHover
        danger -> BuiltinDanger.copy(alpha = 0.28f)
        accent -> c.accent.copy(alpha = 0.28f)
        else -> c.surfaceHover
    }
    Box(
        modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(bg)
            .focusRing().clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 26.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = if (enabled) c.fg else c.faint, letterSpacing = 1.sp))
    }
}

/** Linha de lista: título + descrição opcional, ocupa a largura toda. */
@Composable
fun BuiltinRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    selected: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = JTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(if (selected) c.accent.copy(alpha = 0.22f) else c.surfaceHover)
            .focusRing().clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(title, style = JancarType.panelTitle.copy(color = c.fg))
            if (subtitle != null) BasicText(subtitle, style = JancarType.body.copy(color = c.muted, fontSize = 15.sp))
        }
        trailing?.invoke()
    }
}

/** Botão pequeno de linha (Editar/Excluir dentro de uma lista). */
@Composable
fun BuiltinMiniButton(
    label: String,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = JTheme.colors
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(Dimens.RadiusButton))
            .background(if (danger) BuiltinDanger.copy(alpha = 0.28f) else c.surfaceHover)
            .focusRing().clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = JancarType.chip.copy(color = if (enabled) c.fg else c.faint))
    }
}

/**
 * Campo de texto (sem Material no projeto: [BasicTextField] com borda própria).
 * [singleLine] = false vira campo de várias linhas.
 */
@Composable
fun BuiltinTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    val c = JTheme.colors
    val shape = RoundedCornerShape(Dimens.RadiusButton)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surfaceHover)
            .border(1.dp, c.surfaceBorder, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        textStyle = JancarType.body.copy(color = c.fg),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = singleLine,
        cursorBrush = SolidColor(c.fg),
        decorationBox = { inner ->
            if (value.isEmpty()) {
                BasicText(placeholder, style = JancarType.body.copy(color = c.faint))
            }
            inner()
        },
    )
}
