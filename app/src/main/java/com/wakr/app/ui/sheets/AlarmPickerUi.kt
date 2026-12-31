package com.wakr.app.ui.sheets

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrSwitch

import com.wakr.app.ui.responsive.persistentScrollEdges
import com.wakr.app.ui.screens.progressiveListEdgeMask
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.wakr.app.ui.elasticClickable
import com.wakr.app.ui.fullGlass
import com.wakr.app.ui.controlLens
import com.wakr.app.ui.controlSource
import com.wakr.app.data.GlassPart
import com.wakr.app.ui.glass
import com.wakr.app.ui.theme.ClockFace
import com.wakr.app.ui.theme.Numerals
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.DayOfWeek
import java.time.format.TextStyle as DayTextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs

/** Special sound URI value used when an alarm/timer is explicitly silent. */
internal const val SILENT = "silent"

/** Returns the locale/system-defined first day of the week. */
internal fun systemFirstDay(): DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek

internal val AlarmSheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
private val AlarmCardShape = RoundedCornerShape(22.dp)
private val AlarmControlShape = RoundedCornerShape(18.dp)
private val TickerItemHeight = 72.dp
private val TickerViewportHeight = 184.dp
private val TickerHighlightHeight = 58.dp
private val TickerFrameShape = RoundedCornerShape(26.dp)

@Composable
internal fun AlarmWheel(
    modifier: Modifier,
    values: List<Int>,
    selected: Int,
    format: (Int) -> String,
    inputLabel: String? = null,
    onSelected: (Int) -> Unit,
) {
    if (values.isEmpty()) return

    /*
     * Present the wheel as a very large repeating list rather than a finite 0..59 / 1..12 list.
     * This gives the picker the expected "infinite" feel in both directions. A minute wheel can
     * therefore go from 05 -> 59 with one short upward swipe instead of forcing the user to travel
     * all the way to the end of the list.
     *
     * We intentionally keep a generous number of cycles on either side of the starting point so
     * normal flings never reach an edge. Items are lightweight and LazyColumn only composes what is
     * visible, so this does not materially increase composition work.
     */
    val cycleCount = 1001
    val middleCycle = cycleCount / 2
    val selectedIndex = values.indexOf(selected).coerceAtLeast(0)
    val initialVirtualIndex = middleCycle * values.size + selectedIndex

    val state = rememberLazyListState(initialFirstVisibleItemIndex = initialVirtualIndex)
    val fling = rememberSnapFlingBehavior(state)
    val view = LocalView.current
    val selectCurrent by rememberUpdatedState(onSelected)
    var showNumberEntry by rememberSaveable { mutableStateOf(false) }
    var lastReportedIndex by remember(state) { mutableIntStateOf(initialVirtualIndex) }

    LaunchedEffect(state, values) {
        snapshotFlow {
            val viewportCenter =
                (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2
            state.layoutInfo.visibleItemsInfo
                .minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }
                ?.index
        }
            .distinctUntilChanged()
            .collect { centeredIndex ->
                if (centeredIndex == null || centeredIndex == lastReportedIndex) return@collect
                lastReportedIndex = centeredIndex
                selectCurrent(values[centeredIndex.floorMod(values.size)])
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
    }

    /*
     * Direct time entry sets both wheels in one step. A programmatic scroll that passes through
     * intermediate values can feed those values back into the editor and override the typed time.
     */
    LaunchedEffect(selected) {
        if (state.isScrollInProgress) return@LaunchedEffect

        val centeredIndex = state.layoutInfo.visibleItemsInfo
            .minByOrNull { item ->
                val viewportCenter =
                    (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2
                abs((item.offset + item.size / 2) - viewportCenter)
            }
            ?.index
            ?: return@LaunchedEffect

        val targetIndex = values.indexOf(selected)
        if (targetIndex < 0) return@LaunchedEffect

        val currentRemainder = centeredIndex.floorMod(values.size)
        var delta = targetIndex - currentRemainder
        val size = values.size
        if (delta > size / 2) delta -= size
        if (delta < -size / 2) delta += size

        if (delta != 0) {
            lastReportedIndex = centeredIndex + delta
            state.scrollToItem(lastReportedIndex)
        }
    }

    Box(
        modifier = modifier.height(TickerViewportHeight),
        contentAlignment = Alignment.Center,
    ) {
        // Stationary selection window. The wheel itself moves underneath this frame.
        Box(
            modifier = Modifier
                .fillMaxWidth(.82f)
                .height(TickerHighlightHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .92f))
                .align(Alignment.Center),
        )

        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(
                vertical = (TickerViewportHeight - TickerItemHeight) / 2,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxSize().progressiveListEdgeMask(1f, 1f),
        ) {
            items(
                count = values.size * cycleCount,
                key = { it },
            ) { virtualIndex ->
                val value = values[virtualIndex.floorMod(values.size)]
                val centered by remember(state, virtualIndex) {
                    derivedStateOf { virtualIndex == state.firstVisibleItemIndex }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TickerItemHeight)
                        .then(if (centered && inputLabel != null) {
                            Modifier.clickable(role = Role.Button, onClickLabel = "Type ${inputLabel.lowercase()}") {
                                showNumberEntry = true
                            }
                        } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Numerals(
                        text = format(value),
                        capHeight = 48.dp,
                        color = if (centered) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .52f)
                        },
                        width = ClockFace.CONDENSED,
                        weight = ClockFace.WEIGHT_ON,
                        tabular = true,
                        tracking = ClockFace.CONDENSED_TRACKING,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }

        // Fade the list into the sheet background at the top and bottom while leaving the fixed
        // selection frame untouched.
        Box(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0f to MaterialTheme.colorScheme.surface,
                        1f to MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                    )
                ),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                        1f to MaterialTheme.colorScheme.surface,
                    )
                ),
        )
    }

    if (showNumberEntry && inputLabel != null) {
        AlarmWheelNumberDialog(inputLabel, format(selected), values, onDismiss = { showNumberEntry = false }) {
            onSelected(it)
            showNumberEntry = false
        }
    }
}

@Composable
private fun AlarmWheelNumberDialog(
    label: String,
    initial: String,
    values: List<Int>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    var entry by rememberSaveable { mutableStateOf("") }
    val value = entry.toIntOrNull()?.takeIf { it in values }
    val focus = remember { FocusRequester() }
    WakrAlert(
        onDismissRequest = onDismiss,
        title = { Text("Type ${label.lowercase()}") },
        text = {
            OutlinedTextField(
                value = entry,
                onValueChange = { input ->
                    if (input.length <= 2 && input.all(Char::isDigit)) entry = input
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(label) },
                placeholder = { Text(initial) },
                supportingText = { Text("${values.first()}–${values.last()}") },
                isError = entry.isNotEmpty() && value == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { value?.let(onSelect) }),
            )
            LaunchedEffect(focus) { focus.requestFocus() }
        },
        confirmButton = { WakrTextButton(enabled = value != null, onClick = { value?.let(onSelect) }) { Text("Set") } },
        dismissButton = { WakrTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun Int.floorMod(mod: Int): Int = ((this % mod) + mod) % mod

@Composable
internal fun DayChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val motion = com.wakr.app.ui.theme.LocalWakrMotion.current
    val shapeRadius by animateDpAsState(
        targetValue = if (selected) 19.dp else 24.dp,
        animationSpec = tween(motion.duration(180)),
        label = "dayChipRadius",
    )
    val fill by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(motion.duration(180)),
        label = "dayChipFill",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(motion.duration(160)),
        label = "dayChipText",
    )

    Box(
        modifier = modifier
            .height(46.dp)
            .then(if (fullGlass(GlassPart.CONTROLS))
                Modifier.controlLens(controlSource(), RoundedCornerShape(shapeRadius), fill, solid = selected)
            else Modifier.clip(RoundedCornerShape(shapeRadius)).background(fill))
            .elasticClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = textColor,
        )
    }
}

@Composable
internal fun AlarmOptionDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .30f))
}

@Composable
internal fun AlarmOptionRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String? = null,
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    AlarmOptionLayout(title, icon, Modifier.fillMaxWidth().elasticClickable(onClick = onClick)) {
        if (value != null) Text(value, Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(when (expanded) { true -> "⌃"; false -> "⌄"; null -> "›" }, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AlarmOptionSwitchRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    AlarmOptionLayout(title, icon,
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    ) {
        WakrSwitch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun AlarmOptionLayout(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OptionIconBubble(icon)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        trailing()
    }
}

@Composable
internal fun AlarmEditorSection(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visibility = remember { MutableTransitionState(expanded) }
    val bringIntoView = remember { BringIntoViewRequester() }
    var sectionSize by remember { mutableStateOf(IntSize.Zero) }
    val leadingHeight = with(LocalDensity.current) { 196.dp.toPx() }
    val motion = com.wakr.app.ui.theme.LocalWakrMotion.current
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, animationSpec = tween(motion.duration(180)), label = "sectionChevron")
    val colors = MaterialTheme.colorScheme
    SideEffect { visibility.targetState = expanded }
    LaunchedEffect(expanded, leadingHeight) {
        if (expanded) {
            snapshotFlow { visibility.isIdle && visibility.currentState && sectionSize != IntSize.Zero }.first { it }
            // Reveal the header and first controls without forcing a long expanded section on screen.
            bringIntoView.bringIntoView(Rect(0f, 0f, sectionSize.width.toFloat(),
                minOf(leadingHeight, sectionSize.height.toFloat())))
        }
    }
    Surface(Modifier.fillMaxWidth(), shape = AlarmCardShape, color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface) {
        Column(Modifier.bringIntoViewRequester(bringIntoView).onSizeChanged { sectionSize = it }) {
            Row(Modifier.fillMaxWidth()
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                .elasticClickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OptionIconBubble(icon)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                        maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Icon(Icons.Outlined.KeyboardArrowDown, null, modifier = Modifier.rotate(rotation), tint = colors.onSurfaceVariant)
            }
            // Expand from the header. Avoid a second alpha layer over the whole editor group.
            AnimatedVisibility(
                visibleState = visibility,
                enter = expandVertically(expandFrom = Alignment.Top, animationSpec = tween(motion.duration(220))),
                exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(motion.duration(180))),
            ) {
                Column {
                    AlarmOptionDivider()
                    content()
                }
            }
        }
    }
}

@Composable
private fun OptionIconBubble(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun SheetHeaderButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Horizontal = Arrangement.Center,
    enabled: Boolean = true,
    opaque: Boolean = false,
) {
    val contentColor = if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant else if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
    Row(
        modifier = modifier
            .heightIn(min = 46.dp)
            .then(if (enabled && fullGlass(GlassPart.CONTROLS)) {
                Modifier.controlLens(controlSource(), CircleShape,
                    if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    solid = true)
            } else Modifier.clip(CircleShape).background(
                if (!enabled) MaterialTheme.colorScheme.surfaceVariant
                else if (primary) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (opaque) 1f else .70f)
            ))
            .elasticClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = arrangement,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = contentColor,
        )
    }
}
