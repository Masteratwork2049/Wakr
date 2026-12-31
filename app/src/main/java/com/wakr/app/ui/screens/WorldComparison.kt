package com.wakr.app.ui.screens

import com.wakr.app.data.GlassPart
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wakr.app.core.WorldCity
import com.wakr.app.core.previewInstant
import com.wakr.app.data.HourFormat
import com.wakr.app.data.WorldClockSettings
import com.wakr.app.ui.*
import com.wakr.app.ui.sheets.prettify
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

internal val LocalWorldOptions = compositionLocalOf { WorldClockSettings() }

@Composable
internal fun world24Hour(): Boolean = when (LocalWorldOptions.current.hourFormat) {
    HourFormat.SYSTEM -> rememberSystem24HourFormat()
    HourFormat.H24 -> true
    HourFormat.H12 -> false
}

@Composable
internal fun WorldComparison(cities: List<WorldCity>, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val use24 = world24Hour()
    val clock = remember(locale, use24) { DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a", locale) }
    val date = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM", locale) }
    val home = ZoneId.systemDefault()
    val local = remember(home) { prettify(home.id) }
    val c = MaterialTheme.colorScheme
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var anchor by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    val live = rememberWallTicker(60_000L)
    val at = if (offset == 0) live.value else previewInstant(anchor, offset)
    fun move(step: Int) {
        if (offset == 0) anchor = System.currentTimeMillis()
        offset = step.coerceIn(-96, 96)
    }
    val minutes = abs(offset) * 15
    val delta = if (offset == 0) "Now" else (if (offset > 0) "+" else "−") +
        listOfNotNull((minutes / 60).takeIf { it > 0 }?.let { "${it}h" },
            (minutes % 60).takeIf { it > 0 }?.let { "${it}m" }).joinToString(" ")
    LazyColumn(modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding()),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "preview") {
            Column(Modifier.fillMaxWidth().liquid(GlassPart.WORLD, RoundedCornerShape(28.dp), c.surfaceContainer, c.surfaceContainer).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val time = local.timeAt(at)
                Text(local.city + " · " + date.format(time), color = c.onSurface, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(clock.format(time), Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, color = c.primary)
                    Text(delta, color = c.onSurface, style = MaterialTheme.typography.titleMedium)
                }
                WakrSlider(offset.toFloat(), { move(it.roundToInt()) }, {}, -96f..96f, "Compare in 15 minute steps", steps = 191)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    WakrTonalButton({ move(offset - 1) }, enabled = offset > -96, contentPadding = PaddingValues(10.dp)) { Text("−15 min") }
                    WakrTextButton({ move(0) }, enabled = offset != 0,
                        colors = ButtonDefaults.textButtonColors(disabledContentColor = c.onSurfaceVariant)) { Text("Now") }
                    WakrTonalButton({ move(offset + 1) }, enabled = offset < 96, contentPadding = PaddingValues(10.dp)) { Text("+15 min") }
                }
            }
        }
        if (cities.isEmpty()) item { Text("Tap + to add a city to compare.") }
        items(cities, key = { it.id }) { city ->
            val time = city.timeAt(at)
            val coordinates = remember(city) { cityCoordinates(city) }
            val day = coordinates?.let { solarDaylight(at, it.latitude, it.longitude) } ?: !city.isNight(at)
            Row(Modifier.fillMaxWidth().liquid(GlassPart.WORLD, RoundedCornerShape(22.dp), c.surfaceContainer, c.surfaceContainer).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(if (day) Icons.Outlined.WbSunny else Icons.Outlined.DarkMode,
                    if (day) "Day" else "Night", tint = if (day) c.primary else c.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(city.city, color = c.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(date.format(time), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                Text(clock.format(time), color = c.onSurface, style = MaterialTheme.typography.headlineSmall)
            }
        }
    }
}
