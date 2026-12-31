package com.wakr.app.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.wakr.app.ui.WakrChip
import com.wakr.app.ui.WakrTonalButton
import com.wakr.app.data.*

@Composable
internal fun SampleBackdrop() {
    // Test contrast over light and dark without reading the user's wallpaper.
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(
        Color(0xFF172824), Color(0xFF727965), lerp(accent, Color.White, .56f),
        Color(0xFF525A41), Color(0xFF202B22)))))
}

@Composable
internal fun QuickWidgetStyle(config: WidgetConfig, update: (WidgetConfig) -> Unit) {
    val analog = config.type == WidgetType.ANALOG
    val options = listOf(ColourSource.FOLLOW_APP, ColourSource.FIRST_LIGHT,
        ColourSource.MONOCHROME, ColourSource.PALETTE)
    val custom = if (analog) config.analogPrimaryColor != null || config.analogSecondHandColor != null
        else listOfNotNull(config.digitalHourColor, config.digitalMinuteColor, config.digitalDateColor,
            config.digitalDayColor, config.digitalColonColor).isNotEmpty()
    val current = if (custom) ColourSource.PALETTE else config.colour
    SectionHeader("Style")
    options.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { option ->
                WakrChip(current == option, { update(config.withWidgetStyle(option)) },
                    { Text(option.label) }, Modifier.weight(1f))
            }
        }
    }
    if (current == ColourSource.PALETTE) {
        Text("Choose custom colours in Advanced options.", modifier = Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodySmall)
    }
    SectionHeader("Background")
    if (analog) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(FaceFill.CONTAINER, FaceFill.SMOKED, FaceFill.NONE).forEach { fill ->
                WakrChip(config.faceFill == fill, { update(config.copy(faceFill = fill)) }, { Text(fill.label) })
            }
        }
        ControlSwitchRow("Show date", config.date != DateMode.NONE) {
            update(config.copy(date = if (it) DateMode.DAY else DateMode.NONE))
        }
        WakrTonalButton(onClick = { update(config.withWorldDial()) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) { Text("Use World Clock face") }
    } else {
        OptionGroupSimple(config.digitalBackground, listOf(DigitalBackground.FILLED, DigitalBackground.NONE),
            { if (it == DigitalBackground.NONE) "Transparent" else "Filled" },
            { update(config.copy(digitalBackground = it)) })
        ControlSwitchRow("Show date", config.showDate) { update(config.copy(showDate = it)) }
    }
}
