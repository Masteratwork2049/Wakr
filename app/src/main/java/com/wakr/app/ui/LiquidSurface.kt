package com.wakr.app.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.wakr.app.data.GlassPart
import com.wakr.app.data.GlassSettings
import com.wakr.app.ui.theme.LocalWakrMotion

internal val LocalGlass = compositionLocalOf { GlassSettings() }

/**
 * Native interpretation of Liquid Glass Easy's lite path. The two brushes and outline
 * depend on size and style only. No backdrop capture, blur pass, or idle animation.
 * The fill is drawn before content, so highlights never refract glyphs.
 */
@Composable
internal fun Modifier.liquid(
    part: GlassPart,
    shape: Shape = CircleShape,
    base: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    classic: Color? = null,
    edgeOnly: Boolean = false,
    bright: Boolean = false,
): Modifier {
    val glass = LocalGlass.current
    if (!glass.applies(part)) return if (classic == null) this else background(classic, shape)
    val accent = MaterialTheme.colorScheme.primary
    return drawWithCache {
        val inactive = part == GlassPart.INACTIVE
        val card = inactive || part == GlassPart.ACTIVE || part == GlassPart.FACE
        val panel = part == GlassPart.DIALOG || part == GlassPart.SHEET
        val dark = base.luminance() < .45f
        val frost = glass.frost / 100f
        val chroma = if (inactive) 0f else glass.tint / 100f
        val ink = if (inactive) {
            val gray = (base.red + base.green + base.blue) / 3
            Color(gray, gray, gray)
        } else lerp(base, accent, chroma * if (card || panel) .20f else .32f)
        // Panels and nav float above text. Keep their least opaque point readable.
        val alpha = when {
            panel -> .86f + .14f * frost
            part == GlassPart.DOCK -> .77f + .22f * frost
            bright -> .84f + .16f * frost
            else -> .50f + .49f * frost
        }
        val strength = when {
            inactive -> .31f
            card -> .47f
            panel -> .65f
            else -> 1f
        }
        val white = Color.White
        val light = lerp(white, accent, chroma * .36f)
        val outline = shape.createOutline(size, layoutDirection, this)
        val rim = Brush.linearGradient(
            0f to light.copy(alpha = .93f * strength),
            .24f to light.copy(alpha = .17f * strength),
            .49f to accent.copy(alpha = chroma * .24f * strength),
            .73f to (if (dark) light else Color.Black).copy(alpha = .16f * strength),
            1f to light.copy(alpha = .86f * strength),
            end = Offset(size.width, size.height),
        )
        val core = ink.copy(alpha = alpha)
        val sheen = if (edgeOnly) Brush.verticalGradient(
            0f to light.copy(alpha = .17f * strength),
            .36f to Color.Transparent,
            .83f to Color.Transparent,
            1f to light.copy(alpha = .08f * strength),
        ) else Brush.linearGradient(
            0f to lerp(core, light, .23f * strength),
            .29f to lerp(core, white, .035f * strength),
            .74f to core,
            1f to lerp(core, light, .13f * strength),
            end = Offset(size.width * .40f, size.height),
        )
        val stroke = Stroke(if (card) 1.25.dp.toPx() else 2.dp.toPx())
        onDrawWithContent {
            if (!edgeOnly) drawOutline(outline, sheen)
            drawContent()
            if (edgeOnly) drawOutline(outline, sheen)
            drawOutline(outline, rim, style = stroke)
        }
    }
}

// Preserve Material's click/focus semantics and minimum target, including row-owned switches.
@Composable
internal fun WakrSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
) {
    if (!LocalGlass.current.applies(GlassPart.CONTROLS)) {
        Switch(checked, onCheckedChange, modifier = modifier, enabled = enabled, colors = colors)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val down by interaction.collectIsPressedAsState()
    val shift = animateFloatAsState(if (down) 1.12f else 1f, tween(LocalWakrMotion.current.duration(130)), label = "Glass switch")
    val track = if (checked) scheme.primary else scheme.surfaceContainerHighest
    val thumb = if (checked) scheme.onPrimary else scheme.onSurface
    Box(modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
    Box(Modifier.size(52.dp, 32.dp).liquid(GlassPart.CONTROLS, base = track, bright = checked))
    Switch(checked, onCheckedChange, enabled = enabled, interactionSource = interaction,
        colors = SwitchDefaults.colors(
            checkedTrackColor = Color.Transparent, uncheckedTrackColor = Color.Transparent,
            checkedBorderColor = Color.Transparent, uncheckedBorderColor = Color.Transparent,
            checkedThumbColor = Color.Transparent, uncheckedThumbColor = Color.Transparent),
        thumbContent = {
            Box(Modifier.size(22.dp).graphicsLayer { scaleX = shift.value; scaleY = shift.value }
                .liquid(GlassPart.CONTROLS, base = thumb, bright = true))
        },
    )
    }
}

@Composable
internal fun WakrSlider(
    value: Float, onValueChange: (Float) -> Unit, onValueChangeFinished: () -> Unit,
    range: ClosedFloatingPointRange<Float>, label: String, steps: Int = 0,
) {
    val modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }
    if (!LocalGlass.current.applies(GlassPart.CONTROLS)) {
        Slider(value, onValueChange, modifier = modifier, valueRange = range,
            onValueChangeFinished = onValueChangeFinished, steps = steps)
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dragged by interaction.collectIsDraggedAsState()
    val lift = animateFloatAsState(if (pressed || dragged) 1f else 0f,
        tween(LocalWakrMotion.current.duration(135)), label = "Glass thumb lift")
    Slider(value = value, onValueChange = onValueChange, modifier = modifier,
        valueRange = range, steps = steps, interactionSource = interaction,
        onValueChangeFinished = onValueChangeFinished,
        thumb = {
            Box(Modifier.size(36.dp, 26.dp).graphicsLayer {
                scaleX = 1f + .17f * lift.value
                scaleY = 1f + .11f * lift.value
                translationY = -2.dp.toPx() * lift.value
            }.liquid(GlassPart.CONTROLS, base = MaterialTheme.colorScheme.primary, bright = true))
        })
}

@Composable
internal fun WakrAlert(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
    shape: Shape = AlertDialogDefaults.shape,
) {
    val glass = LocalGlass.current.applies(GlassPart.DIALOG)
    AlertDialog(onDismissRequest = onDismissRequest, confirmButton = confirmButton,
        modifier = modifier.liquid(GlassPart.DIALOG, shape), shape = shape,
        containerColor = if (glass) Color.Transparent else AlertDialogDefaults.containerColor,
        properties = properties, dismissButton = dismissButton, icon = icon, title = title, text = text)
}

@Composable
internal fun WakrSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlass.current.applies(GlassPart.SHEET)
    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState,
        modifier = modifier.liquid(GlassPart.SHEET, shape, base = containerColor), shape = shape,
        containerColor = if (glass) Color.Transparent else containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = dragHandle, content = content)
}

@Composable
internal fun WakrButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape, colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val glass = enabled && LocalGlass.current.applies(GlassPart.CONTROLS)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val stretch = animateFloatAsState(if (pressed && glass) .965f else 1f,
        tween(LocalWakrMotion.current.duration(115)), label = "Key contact")
    val surface = if (!glass) modifier else modifier.graphicsLayer {
        scaleX = stretch.value
        scaleY = stretch.value
    }.liquid(GlassPart.CONTROLS, shape, colors.containerColor, bright = true)
    Button(onClick = onClick, modifier = surface, enabled = enabled, shape = shape,
        interactionSource = source, elevation = if (glass) null else ButtonDefaults.buttonElevation(),
        colors = if (glass) colors.copy(containerColor = Color.Transparent) else colors,
        contentPadding = contentPadding, content = content)
}

@Composable
internal fun WakrTonalButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape, colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalGlass.current.applies(GlassPart.CONTROLS))
        WakrButton(onClick, modifier, enabled, shape, colors, contentPadding, content)
    else FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled,
        shape = shape, colors = colors, contentPadding = contentPadding, content = content)
}

@Composable
internal fun WakrChip(
    selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = FilterChipDefaults.shape
    FilterChip(selected, onClick, label, modifier = modifier.liquid(GlassPart.CONTROLS,
        shape, edgeOnly = selected), shape = shape)
}

@Composable
internal fun WakrTextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(onClick = onClick, modifier = if (enabled) modifier.liquid(GlassPart.CONTROLS) else modifier,
        colors = colors, enabled = enabled, contentPadding = contentPadding, content = content)
}
@Composable
internal fun WakrIconButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        if (enabled && LocalGlass.current.applies(GlassPart.CONTROLS)) {
            Box(Modifier.size(38.dp).liquid(GlassPart.CONTROLS),
                contentAlignment = androidx.compose.ui.Alignment.Center) { content() }
        } else content()
    }
}

@Composable
internal fun WakrOutline(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: androidx.compose.foundation.BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = modifier.liquid(GlassPart.CONTROLS, ButtonDefaults.outlinedShape),
        enabled = enabled, colors = colors, border = border, content = content)
}

@Composable
internal fun WakrRadio(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    RadioButton(selected, onClick, modifier.liquid(GlassPart.CONTROLS))
}

@Composable
internal fun WakrCheck(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    Checkbox(checked, onCheckedChange, modifier.liquid(GlassPart.CONTROLS, RoundedCornerShape(6.dp)))
}

@Composable
internal fun WakrFilledIcon(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    FilledIconButton(onClick = onClick, modifier = modifier.liquid(GlassPart.CONTROLS, edgeOnly = true),
        enabled = enabled, content = content)
}
