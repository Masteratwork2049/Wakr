package com.wakr.app.ui.screens

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.fullGlass
import com.wakr.app.ui.controlLens
import com.wakr.app.ui.controlSource
import com.wakr.app.data.GlassPart
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.switchAction
import com.wakr.app.ui.WakrSwitch
import com.wakr.app.ui.WakrIconButton
import com.wakr.app.ui.WakrRadio

import com.wakr.app.data.editPreset

import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close

import com.wakr.app.ui.sheets.missedAlarmCountLabel

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.outlined.ChevronRight
import kotlinx.coroutines.launch
import android.app.Activity
import android.content.Intent
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Timer
import com.wakr.app.ui.theme.Palette
import com.wakr.app.ui.theme.wakrScheme
import com.wakr.app.data.WakrStyle
import com.wakr.app.data.WakrMotion
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.outlined.Home
import com.wakr.app.data.DefaultStartupPage
import com.wakr.app.data.SILENT
import com.wakr.app.data.formatPresetLabel
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wakr.app.data.ClockSettings
import com.wakr.app.data.normalizedTimerPresets
import com.wakr.app.data.DarkMode
import com.wakr.app.data.WeekStart
import com.wakr.app.ui.elasticClickable
import com.wakr.app.ui.responsive.LocalAppWindowSizeInfo
import com.wakr.app.ui.responsive.TwoPaneLayout

@Composable
fun SettingsScreen(
    settings: ClockSettings,
    onChange: ((ClockSettings) -> ClockSettings) -> Unit,
    onBack: () -> Unit,
    onReopenOnboarding: () -> Unit = {},
    onHealth: () -> Unit = {},
) {
    val context = LocalContext.current
    var picker by remember { mutableStateOf<SettingsPicker?>(null) }
    val expanded = LocalAppWindowSizeInfo.current.isExpanded
    var page by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
    var customizing by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val back: () -> Unit = {
        when {
            customizing -> customizing = false
            !expanded && page != null -> page = null
            query.isNotBlank() -> query = ""
            else -> onBack()
        }
    }
    androidx.activity.compose.BackHandler(customizing || (!expanded && page != null) || query.isNotBlank(), back)

    val timerSoundLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val picked: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val uriString = picked?.toString() ?: SILENT
            onChange { it.copy(timers = it.timers.copy(soundUri = uriString)) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Keep the app's edge-to-edge behaviour, while giving the title enough breathing room
        // below the status bar on every device.
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .then(if (fullGlass(GlassPart.CONTROLS))
                        Modifier.controlLens(controlSource(), color = MaterialTheme.colorScheme.primaryContainer, solid = true)
                    else Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer))
                    .elasticClickable(onClick = back),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(18.dp))
            Text(
                if (customizing) "Liquid Glass" else if (!expanded) page?.title ?: "Settings" else "Settings",
                style = MaterialTheme.typography.headlineLargeEmphasized,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        val motion = com.wakr.app.ui.theme.LocalWakrMotion.current
        AnimatedContent(targetState = customizing, modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (fadeIn(tween(motion.duration(150))) + slideInVertically(tween(motion.duration(190))) { it / 36 })
                    .togetherWith(fadeOut(tween(motion.duration(95)))).using(null)
            }, label = "Glass settings") { showGlass ->
        if (showGlass) {
            GlassPreferences(settings.theme.glass, Modifier.fillMaxSize()) { edit ->
                onChange { it.copy(theme = it.theme.copy(glass = edit(it.theme.glass))) }
            }
        } else SettingsContentLayout(
            modifier = Modifier.fillMaxSize(), page = page, select = { page = it },
            query = query, setQuery = { query = it }, onHealth = onHealth,
        ) { category ->
            if (category == SettingsCategory.APPEARANCE) SettingsCard(title = "Appearance") {
                StylePreview(Modifier.padding(horizontal = 12.dp))
                SurfaceSelector(settings.theme.glass, choose = { value ->
                    onChange { it.copy(theme = it.theme.copy(glass = it.theme.glass.choose(value))) }
                }, customize = { customizing = true })
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.SettingsBrightness,
                    title = "Theme",
                    subtitle = settings.theme.darkMode.label,
                    trailing = settings.theme.darkMode.label,
                    onClick = { picker = SettingsPicker.THEME },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Outlined.Contrast,
                    title = "Pure black",
                    subtitle = "Use true black surfaces in dark mode",
                    checked = settings.theme.amoledBlack,
                    onCheckedChange = { value ->
                        onChange { it.copy(theme = it.theme.copy(amoledBlack = value)) }
                    },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.SettingsBrightness,
                    title = "Motion",
                    subtitle = "Transitions and animation intensity",
                    trailing = settings.theme.motion.label,
                    onClick = { picker = SettingsPicker.MOTION },
                )
                SettingsDivider()
                PalettePickerRow(
                    dark = when (settings.theme.darkMode) {
                        DarkMode.SYSTEM -> isSystemInDarkTheme()
                        DarkMode.LIGHT -> false
                        DarkMode.DARK -> true
                    },
                    style = settings.theme.style,
                onStyle = { value -> onChange { it.copy(theme = it.theme.copy(style = value, dynamicColor = false)) } },
                dynamic = settings.theme.dynamicColor,
                    selected = settings.theme.palette,
                    onDynamic = {
                        onChange { it.copy(theme = it.theme.copy(dynamicColor = true, style = WakrStyle.PALETTE)) }
                    },
                    onSelect = { value ->
                        onChange {
                            it.copy(theme = it.theme.copy(palette = value, dynamicColor = false, style = WakrStyle.PALETTE))
                        }
                    },
                )
            }

            if (category == SettingsCategory.ALARMS) SettingsCard(title = "Alarms") {
                SettingsNavigateRow(
                    icon = Icons.Outlined.Schedule,
                    title = "Alarm card time format",
                    subtitle = if (settings.alarms.cards24Hour) "24-hour" else "12-hour",
                    onClick = { picker = SettingsPicker.ALARM_CARD_FORMAT },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.Schedule,
                    title = "Alarm layout",
                    subtitle = settings.alarms.layout.label,
                    onClick = { picker = SettingsPicker.ALARM_LAYOUT },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.NotificationsNone,
                    title = "Default silence after",
                    subtitle = minutesLabel(settings.alarms.silenceAfterMinutes),
                    onClick = { picker = SettingsPicker.SILENCE },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.NotificationsNone,
                    title = "Default missed-alarm repeats",
                    subtitle = missedAlarmCountLabel(settings.alarms.defaultMissedAlarmRepeats),
                    onClick = { picker = SettingsPicker.MISSED_ALARMS },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.Snooze,
                    title = "Snooze length",
                    subtitle = minutesLabel(settings.alarms.snoozeMinutes),
                    onClick = { picker = SettingsPicker.SNOOZE },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Start week on",
                    subtitle = settings.alarms.weekStart.label,
                    onClick = { picker = SettingsPicker.WEEK_START },
                )


            }

            if (category == SettingsCategory.TIMERS) SettingsCard(title = "Clock tools") {
                SettingsNavigateRow(Icons.Outlined.Schedule, "World clock time format", settings.world.hourFormat.label,
                    onClick = { picker = SettingsPicker.WORLD_FORMAT })
                SettingsDivider()
                SettingsSwitchRow(Icons.Outlined.Schedule, "Show seconds", "World clock digital time",
                    checked = settings.world.showSeconds, onCheckedChange = { value ->
                        onChange { it.copy(world = it.world.copy(showSeconds = value)) }
                    })
                SettingsDivider()
                val timerSoundSubtitle by androidx.compose.runtime.produceState("Default alarm sound", settings.timers.soundUri) {
                    val uri = settings.timers.soundUri
                    value = when (uri) {
                        null -> "Default alarm sound"
                        SILENT -> "Silent"
                        else -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri))?.getTitle(context) }
                                .getOrNull() ?: "Default alarm sound"
                        }
                    }
                }
                SettingsNavigateRow(
                    icon = Icons.Outlined.MusicNote,
                    title = "Timer sound",
                    subtitle = timerSoundSubtitle,
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Timer sound")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                            val currentUri = settings.timers.soundUri
                            if (currentUri != SILENT) {
                                val uriToPass = currentUri?.let(Uri::parse)
                                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uriToPass)
                            }
                        }
                        timerSoundLauncher.launch(intent)
                    },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.Timer,
                    title = "Timer presets",
                    subtitle = settings.timers.presets.mapIndexed { i, seconds ->
                        settings.timers.names.getOrNull(i).orEmpty().ifBlank { formatPresetLabel(seconds) }
                    }.joinToString(", "),
                    onClick = { picker = SettingsPicker.PRESETS },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Outlined.HourglassEmpty,
                    title = "Timer vibration",
                    subtitle = "Vibrate when a timer finishes",
                    checked = settings.timers.vibrate,
                    onCheckedChange = { value ->
                        onChange { it.copy(timers = it.timers.copy(vibrate = value)) }
                    },
                )
            }

            if (category == SettingsCategory.WIDGETS) SettingsCard(title = "Widgets") {
                WidgetShortcuts()
            }
            if (category == SettingsCategory.MISCELLANEOUS) SettingsCard(title = "General") {
                SettingsNavigateRow(
                    icon = Icons.Outlined.Home,
                    title = "Default startup page",
                    subtitle = settings.defaultStartupPage.label,
                    onClick = { picker = SettingsPicker.STARTUP_PAGE },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.HourglassEmpty,
                    title = "Show setup again",
                    subtitle = "Reopen the first-launch permissions setup",
                    onClick = onReopenOnboarding,
                )
            }

            if (category == SettingsCategory.ABOUT) SettingsCard(title = "About") {
                SettingsNavigateRow(
                    icon = Icons.Outlined.PrivacyTip,
                    title = "Privacy",
                    subtitle = "No accounts, no telemetry, no network",
                    onClick = { picker = SettingsPicker.PRIVACY },
                )
                SettingsDivider()
                SettingsNavigateRow(
                    icon = Icons.Outlined.Info,
                    title = "App version",
                    subtitle = "Wakr ${com.wakr.app.BuildConfig.VERSION_NAME}",
                    onClick = {},
                )
                Text(
                    "World Clock city data from GeoNames (geonames.org) · CC BY 4.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            Spacer(Modifier.height(4.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
        }
    }

    picker?.let { current ->
        when (current) {
            SettingsPicker.WORLD_FORMAT -> ChoicePickerDialog(
                title = "World clock time format", value = settings.world.hourFormat,
                options = com.wakr.app.data.HourFormat.entries, label = { it.label },
                onDismiss = { picker = null }, onSelect = { value ->
                    onChange { it.copy(world = it.world.copy(hourFormat = value)) }
                    picker = null
                })
            SettingsPicker.MOTION -> ChoicePickerDialog(
                title = "Motion", value = settings.theme.motion, options = WakrMotion.entries, label = { it.label },
                onDismiss = { picker = null },
                onSelect = { mode ->
                    onChange { it.copy(theme = it.theme.copy(motion = mode)) }
                    picker = null
                },
            )
            SettingsPicker.THEME -> ThemePickerDialog(
                value = settings.theme.darkMode,
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(theme = it.theme.copy(darkMode = value)) }
                    picker = null
                },
            )
            SettingsPicker.ALARM_CARD_FORMAT -> ChoicePickerDialog(
                title = "Alarm card time format",
                value = settings.alarms.cards24Hour,
                options = listOf(false, true),
                label = { if (it) "24-hour" else "12-hour" },
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(cards24Hour = value)) }
                    picker = null
                },
            )
            SettingsPicker.ALARM_LAYOUT -> ChoicePickerDialog(
                title = "Alarm layout",
                value = settings.alarms.layout,
                options = com.wakr.app.data.AlarmLayout.entries,
                label = { it.label },
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(layout = value)) }
                    picker = null
                },
            )
            SettingsPicker.MISSED_ALARMS -> ChoicePickerDialog(
                title = "Default missed-alarm repeats",
                value = settings.alarms.defaultMissedAlarmRepeats,
                options = listOf(0, 1, 2, 3, 4, 5, -1),
                label = ::missedAlarmCountLabel,
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(defaultMissedAlarmRepeats = value)) }
                    picker = null
                },
            )
            SettingsPicker.SILENCE -> ChoicePickerDialog(
                title = "Default silence after",
                value = settings.alarms.silenceAfterMinutes,
                options = listOf(1, 5, 10, 15, 20, 25, 30, 0),
                label = ::minutesLabel,
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(silenceAfterMinutes = value)) }
                    picker = null
                },
            )
            SettingsPicker.SNOOZE -> ChoicePickerDialog(
                title = "Snooze length",
                value = settings.alarms.snoozeMinutes,
                options = listOf(1, 5, 10, 15, 20, 30),
                label = ::minutesLabel,
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(snoozeMinutes = value)) }
                    picker = null
                },
            )
            SettingsPicker.WEEK_START -> ChoicePickerDialog(
                title = "Start week on",
                value = settings.alarms.weekStart,
                options = WeekStart.entries,
                label = { it.label },
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(weekStart = value)) }
                    picker = null
                },
            )
            SettingsPicker.PRESETS -> TimerPresetsDialog(
                presets = settings.timers,
                onDismiss = { picker = null },
                onSave = { newPresets ->
                    onChange { it.copy(timers = it.timers.copy(presets = newPresets.presets, names = newPresets.names)) }
                    picker = null
                },
            )
            SettingsPicker.STARTUP_PAGE -> DefaultStartupPageDialog(
                current = settings.defaultStartupPage,
                onDismiss = { picker = null },
                onSelect = { selected ->
                    onChange { it.copy(defaultStartupPage = selected) }
                    picker = null
                },
            )
            SettingsPicker.PRIVACY -> PrivacyDialog(onDismiss = { picker = null })
        }
    }

}

private enum class SettingsCategory(
    val title: String, val subtitle: String, val icon: ImageVector, val terms: String,
) {
    APPEARANCE("Appearance", "Colour, Liquid Glass and motion", Icons.Outlined.Palette,
        "theme color palette tint frost clear surface style classic glass controls pure black dark light first light monochrome wallpaper reduced motion navigation dock switches sliders"),
    ALARMS("Alarms", "Layout, snooze and defaults", Icons.Outlined.NotificationsNone,
        "alarm card time format grid list adaptive silence missed repeats week start snooze length 12 hour 24 hour"),
    TIMERS("Clock tools", "Timers and world clock", Icons.Outlined.HourglassEmpty,
        "timer sound ringtone presets name vibration show seconds time format 12 hour 24 hour"),
    WIDGETS("Widgets", "Home screen clocks", Icons.Outlined.Widgets,
        "analog analogue digital add edit clock translucent background"),
    MISCELLANEOUS("General", "Opening tab and setup", Icons.Outlined.Home,
        "default startup page first launch permissions"),
    ABOUT("About & privacy", "Version and city data", Icons.Outlined.Info, "license city data telemetry"),
    ;
    fun matches(query: String): Boolean = query.trim().split(" ").all { word ->
        "$title $subtitle $terms".contains(word, ignoreCase = true)
    }
}

// Only the expanded presentation changes; the same controls and callbacks serve both layouts.
private val LocalSettingsCategory = staticCompositionLocalOf<SettingsCategory?> { null }

@Composable
private fun SettingsContentLayout(
    page: SettingsCategory?, select: (SettingsCategory) -> Unit,
    query: String, setQuery: (String) -> Unit, onHealth: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (SettingsCategory?) -> Unit,
) {
    val motion = com.wakr.app.ui.theme.LocalWakrMotion.current
    val matches = remember(query) { SettingsCategory.entries.filter { it.matches(query) } }
    val health = "Alarm health test volume battery notifications full screen permissions".contains(query.trim(), true)
    val search: @Composable () -> Unit = {
        OutlinedTextField(value = query, onValueChange = setQuery,
            placeholder = { Text("Search settings") }, singleLine = true,
            shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = if (query.isEmpty()) null else ({
                WakrIconButton(onClick = { setQuery("") }) {
                    Icon(Icons.Outlined.Close, "Clear search")
                }
            }))
        if (matches.isEmpty() && !health) Text("No settings found", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val healthRow: @Composable () -> Unit = {
        if (health) SettingsNavigateRow(Icons.Outlined.HealthAndSafety, "Alarm health",
            "Check access or ring a test alarm", onClick = onHealth)
    }
    if (!LocalAppWindowSizeInfo.current.isExpanded) {
        AnimatedContent(targetState = page, modifier = modifier.fillMaxWidth(), transitionSpec = {
            (fadeIn(tween(motion.duration(155))) + slideInVertically(tween(motion.duration(195))) { it / 40 })
                .togetherWith(fadeOut(tween(motion.duration(105)))).using(null)
        }, label = "Settings page") { screen ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (screen == null) {
                    search()
                    matches.forEach { category ->
                        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer,
                            RoundedCornerShape(22.dp))) {
                            SettingsNavigateRow(category.icon, category.title, category.subtitle, onClick = { select(category) })
                        }
                    }
                    healthRow()
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                } else content(screen)
            }
        }
        return
    }
    val selected = page ?: SettingsCategory.APPEARANCE
    val categoryScrolls = SettingsCategory.entries.associateWith { category ->
        androidx.compose.runtime.key(category) { rememberScrollState() }
    }
    val panelShape = RoundedCornerShape(28.dp)
    val panelBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f)
    val panelBottomInset = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    val titleStyle = MaterialTheme.typography.titleMediumEmphasized
    val textMeasurer = rememberTextMeasurer()
    val titleWidth = with(LocalDensity.current) {
        SettingsCategory.entries.maxOf {
            textMeasurer.measure(it.title, style = titleStyle, softWrap = false, maxLines = 1).size.width
        }.toDp()
    }
    BoxWithConstraints(modifier) {
    // Reserve a complete title plus compact icon, chevron, padding and gaps on narrow windows.
    val availableWidth = (maxWidth - 48.dp).coerceAtLeast(1.dp)
    val navigationFraction = maxOf(.35f, (titleWidth + 110.dp) / availableWidth).coerceAtMost(.65f)
    TwoPaneLayout(
        modifier = Modifier.padding(bottom = 16.dp),
        leftWeight = navigationFraction,
        rightWeight = 1f - navigationFraction,
        paneSpacing = 16.dp,
        contentPaddingDp = 16.dp,
        leftPane = {
            BoxWithConstraints(Modifier.fillMaxSize()) {
            val compactMenu = maxWidth < titleWidth + 140.dp
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(panelBottomInset)
                    .clip(panelShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, panelBorder, panelShape)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                search()
                healthRow()
                matches.forEach { category ->
                    val active = category == selected
                    val background by animateColorAsState(
                        if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                        animationSpec = tween(240), label = "settingsCategoryHighlight",
                    )
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                            .background(background)
                            .border(1.dp, panelBorder, RoundedCornerShape(22.dp))
                            .selectable(active, role = Role.Tab, onClick = { select(category) })
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compactMenu) 8.dp else 12.dp),
                    ) {
                        if (compactMenu) {
                            Icon(category.icon, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        } else {
                            SettingIcon(category.icon)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(category.title, style = titleStyle, maxLines = 1, softWrap = false,
                                color = MaterialTheme.colorScheme.onSurface)
                            Text(category.subtitle, style = MaterialTheme.typography.bodySmall.copy(
                                lineBreak = LineBreak.Paragraph, hyphens = Hyphens.None),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
            }
        },
        rightPane = {
            // Keep the panel outline outside AnimatedContent's transition and clipping layers.
            Box(
                modifier = Modifier.fillMaxSize()
                    .windowInsetsPadding(panelBottomInset)
                    .clip(panelShape)
                    .border(1.dp, panelBorder, panelShape),
            ) {
            AnimatedContent(
                targetState = selected,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 24 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 32 })
                },
                label = "settingsCategoryContent",
            ) { category ->
                val scroll = categoryScrolls.getValue(category)
                CompositionLocalProvider(LocalSettingsCategory provides category) {
                    Column(
                        Modifier.fillMaxSize()
                            .verticalScroll(scroll).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) { content(category) }
                }
            }
            }
        },
    )
    }
}

@Composable
private fun Modifier.expandedSettingsTile(): Modifier = if (LocalSettingsCategory.current != null) {
    clip(RoundedCornerShape(22.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLow)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .25f), RoundedCornerShape(22.dp))
} else this

private enum class SettingsPicker {
    MOTION, WORLD_FORMAT, ALARM_CARD_FORMAT, ALARM_LAYOUT, MISSED_ALARMS, THEME, SILENCE, SNOOZE, WEEK_START, PRIVACY, PRESETS, STARTUP_PAGE,
}

@Composable
private fun DefaultStartupPageDialog(
    current: DefaultStartupPage,
    onDismiss: () -> Unit,
    onSelect: (DefaultStartupPage) -> Unit,
) {
    WakrAlert(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text("Default startup page") },
        confirmButton = {},
        dismissButton = {
            WakrTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        text = {
            Column {
                DefaultStartupPage.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (option == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        WakrRadio(
                            selected = option == current,
                            onClick = { onSelect(option) },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val category = LocalSettingsCategory.current
    if (category != null) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(category.icon, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Text(category.title, style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface)
            }
            content()
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (isSystemInDarkTheme()) {
                    MaterialTheme.colorScheme.surfaceContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            )
            .padding(top = 18.dp, bottom = 8.dp),
    ) {
        content()
    }
}

@Composable
private fun SettingsNavigateRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .expandedSettingsTile()
            .clip(RoundedCornerShape(20.dp))
            .elasticClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Box(
                modifier = Modifier
                    .then(if (fullGlass(GlassPart.CONTROLS))
                        Modifier.controlLens(controlSource(), RoundedCornerShape(18.dp),
                            MaterialTheme.colorScheme.primaryContainer, solid = true)
                    else Modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primaryContainer))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        } else {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .expandedSettingsTile()
            .clip(RoundedCornerShape(20.dp))
            .switchAction(checked, onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        WakrSwitch(checked = checked, onCheckedChange = onCheckedChange, rowHandlesTap = true)
    }
}

@Composable
private fun SettingIcon(icon: ImageVector) {
    val dark = LocalSettingsCategory.current == null && isSystemInDarkTheme()
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                if (dark) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primaryContainer,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (dark) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(23.dp),
        )
    }
}

@Composable
private fun SettingsDivider() {
    if (LocalSettingsCategory.current != null) return
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 76.dp, end = 20.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    )
}

@Composable
private fun PalettePickerRow(
    dark: Boolean,
    dynamic: Boolean,
    style: WakrStyle,
    onStyle: (WakrStyle) -> Unit,
    selected: Palette,
    onDynamic: () -> Unit,
    onSelect: (Palette) -> Unit,
) {
    val context = LocalContext.current
    val wallpaper = remember(dark, context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) androidx.compose.material3.dynamicDarkColorScheme(context)
            else androidx.compose.material3.dynamicLightColorScheme(context)
        } else null
    }

    Column(Modifier.fillMaxWidth().expandedSettingsTile().padding(vertical = 12.dp)) {
        Row(
            Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingIcon(Icons.Outlined.Palette)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Colour theme",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "Personalise the look of the app",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(listOf(WakrStyle.FIRST_LIGHT, WakrStyle.MONOCHROME)) { option ->
                PaletteSwatch(option.label, wakrScheme(option, dark).primary,
                    !dynamic && style == option) { onStyle(option) }
            }
            if (wallpaper != null) item {
                PaletteSwatch(
                    name = "Wallpaper",
                    color = wallpaper.primary,
                    selected = dynamic,
                    onClick = onDynamic,
                )
            }
            items(Palette.entries) { palette ->
                PaletteSwatch(
                    name = palette.displayName,
                    color = paletteSwatchColor(palette, dark),
                    selected = !dynamic && style == WakrStyle.PALETTE && palette == selected,
                    onClick = { onSelect(palette) },
                )
            }
        }
    }
}

@Composable
private fun PaletteSwatch(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(min = 74.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 3.dp else 0.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                    shape = CircleShape,
                )
                .elasticClickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Selected $name theme",
                    tint = if (color.luminance() > .42f) Color.Black else Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

private fun paletteSwatchColor(palette: Palette, dark: Boolean): Color {
    // These are deliberately distinct preview colours. The underlying Palette still controls
    // the complete Material color scheme; the swatch is simply a recognisable visual sample.
    val light = when (palette) {
        Palette.CONCEPT -> Color(0xFF006874)
        Palette.VIOLET -> Color(0xFF7D5260)
        Palette.CORAL -> Color(0xFFBA1A1A)
        Palette.EMBER -> Color(0xFF9B4620)
        Palette.CITRON -> Color(0xFF6B6F00)
        Palette.FOREST -> Color(0xFF356859)
        Palette.LAGOON -> Color(0xFF006A6A)
        Palette.AZURE -> Color(0xFF0061A4)
        Palette.FUCHSIA -> Color(0xFFA80078)
    }
    return if (!dark) light else when (palette) {
        Palette.CONCEPT -> Color(0xFF4FD8EB)
        Palette.VIOLET -> Color(0xFFEFB8C8)
        Palette.CORAL -> Color(0xFFFFB4AB)
        Palette.EMBER -> Color(0xFFFFB594)
        Palette.CITRON -> Color(0xFFE0E68A)
        Palette.FOREST -> Color(0xFF9AD0BC)
        Palette.LAGOON -> Color(0xFF80E0E0)
        Palette.AZURE -> Color(0xFFA8C7FA)
        Palette.FUCHSIA -> Color(0xFFFFA9E8)
    }
}

@Composable
private fun <T> ChoicePickerDialog(
    title: String,
    value: T,
    options: List<T>,
    label: (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    WakrAlert(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { WakrTextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = { onSelect(option) })
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WakrRadio(selected = option == value, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
    )
}

@Composable
private fun ThemePickerDialog(
    value: DarkMode,
    onDismiss: () -> Unit,
    onSelect: (DarkMode) -> Unit,
) {
    ChoicePickerDialog(
        title = "Theme",
        value = value,
        options = DarkMode.entries,
        label = { it.label },
        onDismiss = onDismiss,
        onSelect = onSelect,
    )
}

@Composable
private fun PrivacyDialog(onDismiss: () -> Unit) {
    WakrAlert(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text("Privacy") },
        confirmButton = { WakrTextButton(onClick = onDismiss) { Text("Close") } },
        text = {
            Text(
                "No accounts, analytics, crash reporting or advertising ID. The app has no " +
                    "INTERNET permission, so it cannot make network connections. Your alarms, " +
                    "timers, world clocks and preferences remain on your device.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
    )
}

private fun minutesLabel(minutes: Int): String = when (minutes) {
    0 -> "Never"
    1 -> "1 minute"
    else -> "$minutes minutes"
}

@Composable
fun TimerPresetsDialog(
    presets: com.wakr.app.data.TimerSettings,
    onDismiss: () -> Unit,
    onSave: (com.wakr.app.data.TimerSettings) -> Unit,
) {
    var currentPresets by remember(presets) {
        mutableStateOf(presets.copy(presets = normalizedTimerPresets(presets.presets)))
    }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    WakrAlert(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text("Timer presets") },
        confirmButton = {
            WakrTextButton(onClick = { onSave(currentPresets) }) {
                Text("Save")
            }
        },
        dismissButton = {
            WakrTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                currentPresets.presets.forEachIndexed { index, seconds ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { editingIndex = index }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            currentPresets.names.getOrNull(index).orEmpty().ifBlank { "Preset ${index + 1}" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                formatPresetLabel(seconds),
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        },
    )

    editingIndex?.let { index ->
        SinglePresetEditDialog(
            title = "Preset ${index + 1}",
            initialSeconds = currentPresets.presets[index],
            initialName = currentPresets.names.getOrNull(index).orEmpty(),
            onDismiss = { editingIndex = null },
            onConfirm = { newSeconds, name ->
                currentPresets = currentPresets.editPreset(index, newSeconds, name)
                editingIndex = null
            },
        )
    }
}

@Composable
internal fun SinglePresetEditDialog(
    title: String,
    initialSeconds: Int,
    onDismiss: () -> Unit,
    initialName: String,
    onConfirm: (Int, String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var minText by remember { mutableStateOf((initialSeconds / 60).toString()) }
    var secText by remember { mutableStateOf((initialSeconds % 60).toString()) }

    val quickOptions = remember {
        listOf(
            15 to "15s",
            30 to "30s",
            60 to "1 min",
            120 to "2 min",
            180 to "3 min",
            300 to "5 min",
            600 to "10 min",
            900 to "15 min",
            1200 to "20 min",
            1800 to "30 min",
            2700 to "45 min",
            3600 to "1 hour",
        )
    }

    WakrAlert(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {
            WakrTextButton(
                onClick = {
                    val m = minText.toIntOrNull() ?: 0
                    val s = secText.toIntOrNull() ?: 0
                    val total = (m * 60 + s).coerceIn(1, 86399)
                    onConfirm(total, name.trim())
                },
            ) {
                Text("Set")
            }
        },
        dismissButton = {
            WakrTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(30) },
                    singleLine = true, label = { Text("Name (optional)") }, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = secText,
                        onValueChange = { secText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Seconds") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    "Quick options",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(quickOptions) { (secs, label) ->
                        val currentSecs = (minText.toIntOrNull() ?: 0) * 60 + (secText.toIntOrNull() ?: 0)
                        val isSelected = currentSecs == secs
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                .clickable {
                                    minText = (secs / 60).toString()
                                    secText = (secs % 60).toString()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
    )
}

/** Material's minimum dialog width must yield to real side gutters in compact windows. */
@Composable
private fun compactSettingsDialog(): Boolean =
    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale > 1.1f
