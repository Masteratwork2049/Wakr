package com.wakr.app.ui.screens

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import com.wakr.app.data.GlassPreset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wakr.app.data.GlassPart
import com.wakr.app.data.GlassSettings
import com.wakr.app.ui.*
import com.wakr.app.ui.theme.ClockFace
import com.wakr.app.widget.ClockWidgetProvider
import com.wakr.app.widget.DigitalClockWidgetProvider
import com.wakr.app.widget.WidgetEntryPoints
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun StylePreview(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val tile = RoundedCornerShape(22.dp)
    com.wakr.app.ui.GlassStage(
        modifier.fillMaxWidth().clearAndSetSemantics { }
            .clip(RoundedCornerShape(26.dp)).background(c.background),
        content = {
            Column(Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().liquid(GlassPart.ACTIVE, tile, c.surfaceContainerHigh, c.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("07:15", color = c.onSurface, fontSize = 38.sp, maxLines = 1,
                        fontFamily = ClockFace.family(48f, width = 47f, weight = 570))
                    Box(Modifier.weight(1f)) { AlarmNamePill("College") }
                    var sampleOn by remember { mutableStateOf(true) }
                    WakrSwitch(sampleOn, { sampleOn = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f).liquid(GlassPart.DOCK, CircleShape, c.surfaceContainerHigh, c.surfaceContainerHigh)
                        .padding(5.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically) {
                        listOf(Icons.Outlined.Alarm, Icons.Outlined.Public, Icons.Outlined.HourglassEmpty,
                            Icons.Outlined.Timer, Icons.Outlined.WbSunny).forEachIndexed { index, icon ->
                            Icon(icon, null, tint = if (index == 0) c.onPrimary else c.onSurface,
                                modifier = Modifier.size(32.dp).then(if (index == 0)
                                    Modifier.background(c.primary, CircleShape) else Modifier).padding(6.dp))
                        }
                    }
                    Icon(Icons.Outlined.Add, null, tint = c.onPrimary,
                        modifier = Modifier.size(42.dp).liquid(GlassPart.ADD, CircleShape, c.primary, c.primary, bright = true).padding(9.dp))
                }
            }
        },
    )
}

@Composable
internal fun SurfaceSelector(glass: GlassSettings, choose: (GlassPreset?) -> Unit, customize: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val selection = glass.preset.takeIf { glass.enabled }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 8.dp)) {
        Text("Surface style", color = c.onSurface, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stack = maxWidth < 256.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale
            val shape = if (stack) RoundedCornerShape(24.dp) else CircleShape
            val track = Modifier.fillMaxWidth().selectableGroup()
                .background(c.surfaceContainerHighest.copy(alpha = .65f), shape).padding(4.dp)
            val option: @Composable (GlassPreset?, String, Modifier) -> Unit = { preset, title, layout ->
                val active = preset == selection
                val glassSelection = fullGlass(GlassPart.CONTROLS)
                val face = if (!active) Modifier else if (glassSelection)
                    Modifier.selectionLens(selected = true)
                else Modifier.background(c.primaryContainer, CircleShape)
                Box(layout.heightIn(min = 48.dp).then(face).clip(CircleShape)
                    .selectable(active, role = Role.RadioButton, onClick = { if (!active) choose(preset) })
                    .padding(horizontal = 4.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Text(title, color = when {
                        !active -> c.onSurface
                        glassSelection -> c.onPrimary
                        else -> c.onPrimaryContainer
                    },
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
            if (stack) {
                Column(track) {
                    option(null, "Classic", Modifier.fillMaxWidth())
                    option(GlassPreset.LIGHT, "Light", Modifier.fillMaxWidth())
                    option(GlassPreset.LIQUID, "Liquid Glass", Modifier.fillMaxWidth())
                }
            } else {
                Row(track, verticalAlignment = Alignment.CenterVertically) {
                    option(null, "Classic", Modifier.weight(.95f))
                    option(GlassPreset.LIGHT, "Light", Modifier.weight(.80f))
                    option(GlassPreset.LIQUID, "Liquid Glass", Modifier.weight(1.35f))
                }
            }
        }
        if (glass.enabled) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = customize).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Tune, null, tint = c.primary)
                Text("Customize glass", Modifier.weight(1f), color = c.onSurface,
                    style = MaterialTheme.typography.titleMedium)
                Icon(Icons.Outlined.ChevronRight, null, tint = c.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun GlassPreferences(
    saved: GlassSettings, modifier: Modifier,
    change: ((GlassSettings) -> GlassSettings) -> Unit,
) {
    // Drag locally. Only commit once on release, avoiding writes and an app-wide
    // settings change for every pointer move. Never overwrite another field.
    var tint by remember(saved.tint) { mutableFloatStateOf(saved.tint.toFloat()) }
    var frost by remember(saved.frost) { mutableFloatStateOf(saved.frost.toFloat()) }
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (saved.preset == GlassPreset.LIQUID) "Liquid Glass" else "Light",
            style = MaterialTheme.typography.titleLarge, color = c.onSurface)
        Text(when {
            android.os.Build.VERSION.SDK_INT < 31 -> "This device uses a matte finish."
            android.os.Build.VERSION.SDK_INT < 33 -> "This version of Android supports blur without refraction."
            saved.preset == GlassPreset.LIQUID -> "Hold a key to lift it. Slide across the dock to preview a tab."
            else -> "Glass on large surfaces with a softer finish on controls."
        }, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        CompositionLocalProvider(LocalGlass provides saved.copy(tint = tint.roundToInt(), frost = frost.roundToInt())) {
            StylePreview()
        }
        Column(Modifier.background(c.surfaceContainer, RoundedCornerShape(26.dp)).padding(16.dp)) {
            Text("Tint strength · ${tint.roundToInt()}%", style = MaterialTheme.typography.titleMedium)
            WakrSlider(tint, { tint = it }, {
                val value = tint.roundToInt()
                change { it.copy(tint = value) }
            }, 0f..100f, "Tint strength")
            Text("Frost · ${frost.roundToInt()}%", style = MaterialTheme.typography.titleMedium)
            WakrSlider(frost, { frost = it }, {
                val value = frost.roundToInt()
                change { it.copy(frost = value) }
            }, 0f..100f, "Frost")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Clear", style = MaterialTheme.typography.labelMedium)
                Text("Frosted", style = MaterialTheme.typography.labelMedium)
            }
        }
        Column(Modifier.background(c.surfaceContainer, RoundedCornerShape(26.dp)).padding(vertical = 6.dp)) {
            GlassPart.entries.forEach { part ->
                val on = saved.applies(part)
                Row(Modifier.fillMaxWidth().switchAction(on) { next -> change { it.withPart(part, next) } }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(part.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    WakrSwitch(on, { next -> change { it.withPart(part, next) } }, rowHandlesTap = true)
                }
            }
        }
        WakrTextButton(onClick = { change { GlassSettings(enabled = true, preset = it.preset) } }, modifier = Modifier.fillMaxWidth()) {
            Text("Reset glass settings")
        }
    }
}

@Composable
internal fun WidgetShortcuts() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    var widgets by remember { mutableStateOf(emptyList<Pair<Int, String>>()) }
    var canPin by remember { mutableStateOf(false) }
    LifecycleResumeEffect(context) {
        val job = scope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val analog = manager.getAppWidgetIds(ClockWidgetProvider.component(context))
                val digital = manager.getAppWidgetIds(DigitalClockWidgetProvider.component(context))
                WidgetEntryPoints.canPin(context) to
                    (analog.map { it to "Analog" } + digital.map { it to "Digital" })
            }
            canPin = result.first
            widgets = result.second
        }
        onPauseOrDispose { job.cancel() }
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canPin) {
            listOf(false, true).forEach { digital ->
                WakrTonalButton(onClick = { WidgetEntryPoints.requestPin(context, isDigital = digital) },
                    modifier = Modifier.fillMaxWidth()) {
                    Icon(if (digital) Icons.Outlined.Schedule else Icons.Outlined.AccessTime, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (digital) "Add digital clock" else "Add analog clock")
                }
            }
        } else Text("Long-press the home screen, open Widgets, then choose Wakr.")
        if (widgets.isNotEmpty()) Text("On your home screen", style = MaterialTheme.typography.titleMedium)
        widgets.forEachIndexed { index, (id, name) ->
            WakrTextButton(onClick = { WidgetEntryPoints.reconfigure(context, id) }, modifier = Modifier.fillMaxWidth()) {
                Text("Edit $name clock" + if (widgets.size > 1) " · ${index + 1}" else "")
            }
        }
    }
}
