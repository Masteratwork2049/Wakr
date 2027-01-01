package com.wakr.app.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.expand

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import kotlinx.coroutines.launch

internal val LocalGlass = compositionLocalOf { GlassSettings() }

/** Light retains the previous control finish. Liquid Glass also refracts the
 * controls, overlays and menu windows, with no effect in disabled sections. */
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
    val panel = part == GlassPart.DIALOG || part == GlassPart.SHEET
    if (fullGlass(part) && (part == GlassPart.CONTROLS || part == GlassPart.LABEL || panel ||
            part == GlassPart.ADD || (part == GlassPart.DOCK && bright))) {
        return controlLens(controlSource(separateWindow = panel), shape, base,
            solid = bright || edgeOnly, panel = panel,
            interactive = part != GlassPart.LABEL && part != GlassPart.DOCK && !panel)
    }
    val source = LocalGlassSource.current
    val large = when (part) {
        GlassPart.DOCK -> !bright // The moving selection sits on the dock.
        GlassPart.ADD, GlassPart.FACE, GlassPart.WORLD, GlassPart.ACTIVE,
        GlassPart.INACTIVE, GlassPart.NEXT -> true
        else -> false
    }
    if (large && source != null) return nativePane(source, part, glass, shape, base, edgeOnly)
    val accent = MaterialTheme.colorScheme.primary
    return drawWithCache {
        val frost = glass.frost / 100f
        val tint = if (bright || part == GlassPart.INACTIVE) 0f else glass.tint / 100f
        val ink = lerp(base.copy(alpha = 1f), accent, tint * .09f)
        val fill = ink.copy(alpha = when {
            large || panel -> .91f + .09f * frost
            bright -> .92f + .08f * frost
            else -> .62f + .36f * frost
        })
        val outline = shape.createOutline(size, layoutDirection, this)
        val glint = if (ink.luminance() < .45f) Color.White else Color.Black
        val rim = Brush.linearGradient(
            0f to glint.copy(alpha = .34f),
            .35f to glint.copy(alpha = .05f),
            .65f to Color.Transparent,
            1f to glint.copy(alpha = .18f),
            end = Offset(size.width, size.height))
        val sheen = Brush.verticalGradient(listOf(
            glint.copy(alpha = if (bright) .075f else .055f), Color.Transparent))
        val stroke = Stroke(.65.dp.toPx())
        onDrawWithContent {
            if (!edgeOnly) {
                drawOutline(outline, fill)
                drawOutline(outline, sheen)
            }
            drawContent()
            drawOutline(outline, rim, style = stroke)
        }
    }
}

@Composable
internal fun WakrSlider(
    value: Float, onValueChange: (Float) -> Unit, onValueChangeFinished: () -> Unit,
    range: ClosedFloatingPointRange<Float>, label: String, steps: Int = 0,
) {
    val modifier = Modifier.fillMaxWidth().semantics { contentDescription = label }
    if (fullGlass(GlassPart.CONTROLS)) {
        LiquidSlider(value, onValueChange, onValueChangeFinished, range, steps, modifier)
        return
    }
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
    if (!LocalGlass.current.applies(GlassPart.SHEET)) {
        ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState,
            modifier = modifier, shape = shape, containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface, dragHandle = dragHandle, content = content)
        return
    }

    val surface = MaterialTheme.colorScheme.surfaceContainer
    val outline = glassSheetShape(shape)
    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState,
        modifier = modifier, shape = outline, containerColor = surface,
        contentColor = MaterialTheme.colorScheme.onSurface, dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }) {
        // Keep the handle, scrolling body and bottom inset on one continuous pane.
        // Its bounds must move with the sheet, not with the dialog window.
        Box(Modifier.fillMaxWidth()) {
            Spacer(Modifier.matchParentSize().liquid(GlassPart.SHEET, outline, surface))
            Column(Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                if (dragHandle != null) {
                    GlassSheetHandle(sheetState, onDismissRequest, dragHandle)
                }
                content()
            }
        }
    }
}

// Kyant's lens reads corner radii on Android 13+. A plain RectangleShape throws at draw time.
internal fun glassSheetShape(shape: Shape): CornerBasedShape =
    shape as? CornerBasedShape ?: RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
private fun ColumnScope.GlassSheetHandle(
    state: SheetState, onDismiss: () -> Unit, handle: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    fun closeSheet() {
        scope.launch {
            state.hide()
            if (!state.isVisible) onDismiss()
        }
    }
    // Material still owns drag, nested scroll, scrim and Back. Retain handle taps and
    // accessibility actions when the handle is drawn inside the pane.
    Box(Modifier.align(Alignment.CenterHorizontally)
        .clickable {
            when (state.currentValue) {
                SheetValue.Expanded -> closeSheet()
                SheetValue.PartiallyExpanded -> scope.launch { state.expand() }
                SheetValue.Hidden -> scope.launch { state.show() }
            }
        }
        .semantics(mergeDescendants = true) {
            dismiss { closeSheet(); true }
            if (state.currentValue == SheetValue.PartiallyExpanded) {
                expand { scope.launch { state.expand() }; true }
            } else if (state.hasPartiallyExpandedState) {
                collapse { scope.launch { state.partialExpand() }; true }
            }
        }, contentAlignment = Alignment.Center) {
        handle()
    }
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
    val pressed = if (fullGlass(GlassPart.CONTROLS)) false else source.collectIsPressedAsState().value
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
    if (fullGlass(GlassPart.CONTROLS)) {
        val c = MaterialTheme.colorScheme
        FilterChip(selected, onClick, label, modifier = modifier.selectionLens(selected),
            shape = CircleShape, border = null, colors = FilterChipDefaults.filterChipColors(
                containerColor = Color.Transparent, selectedContainerColor = Color.Transparent,
                labelColor = c.onSurface, selectedLabelColor = c.onPrimary))
        return
    }
    val shape = FilterChipDefaults.shape
    FilterChip(selected, onClick, label, modifier = modifier.liquid(GlassPart.CONTROLS,
        shape, edgeOnly = selected), shape = shape,
        border = if (LocalGlass.current.applies(GlassPart.CONTROLS)) null else FilterChipDefaults.filterChipBorder(enabled = true, selected = selected))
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
        enabled = enabled, colors = colors,
        border = if (LocalGlass.current.applies(GlassPart.CONTROLS)) null else border, content = content)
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
    if (enabled && fullGlass(GlassPart.CONTROLS)) {
        val c = MaterialTheme.colorScheme
        FilledIconButton(onClick, modifier.liquid(GlassPart.CONTROLS, base = c.primary, bright = true),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Transparent,
                contentColor = c.onPrimary), content = content)
    } else FilledIconButton(onClick = onClick, modifier = modifier.liquid(GlassPart.CONTROLS, edgeOnly = true),
        enabled = enabled, content = content)
}
