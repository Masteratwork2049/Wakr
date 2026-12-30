package com.wakr.app.ui.screens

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
) {
    val context = LocalContext.current
    var picker by remember { mutableStateOf<SettingsPicker?>(null) }
    val scrollState = rememberScrollState()
    val fadeDistance = with(LocalDensity.current) { 32.dp.toPx() }
    val headerFalloff by animateFloatAsState(
        targetValue = (scrollState.value / fadeDistance).coerceIn(0f, 1f),
        label = "settingsHeaderFalloff",
    )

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
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .elasticClickable(onClick = onBack),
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
                "Settings",
                style = MaterialTheme.typography.headlineLargeEmphasized,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        SettingsContentLayout(
            modifier = Modifier.weight(1f),
            foldedScroll = scrollState,
            foldedFalloff = headerFalloff,
        ) { category ->
            if (category == null || category == SettingsCategory.APPEARANCE) SettingsCard(title = "Appearance") {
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

            if (category == null || category == SettingsCategory.ALARMS) SettingsCard(title = "Alarms") {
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
                    subtitle = if (settings.alarms.listLayout) "List" else "Grid",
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

            if (category == null || category == SettingsCategory.TIMERS) SettingsCard(title = "Timers") {
                val timerSoundSubtitle = remember(settings.timers.soundUri) {
                    when (val u = settings.timers.soundUri) {
                        null -> "Default alarm sound"
                        SILENT -> "Silent"
                        else -> runCatching {
                            RingtoneManager.getRingtone(context, Uri.parse(u))?.getTitle(context)
                        }.getOrNull() ?: "Default alarm sound"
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
                    subtitle = settings.timers.presets.joinToString(", ") { formatPresetLabel(it) },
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

            if (category == null || category == SettingsCategory.MISCELLANEOUS) SettingsCard(title = "MISCELLANEOUS") {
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

            if (category == null || category == SettingsCategory.ABOUT) SettingsCard(title = "About") {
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

    picker?.let { current ->
        when (current) {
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
                value = settings.alarms.listLayout,
                options = listOf(false, true),
                label = { if (it) "List" else "Grid" },
                onDismiss = { picker = null },
                onSelect = { value ->
                    onChange { it.copy(alarms = it.alarms.copy(listLayout = value)) }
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
                presets = settings.timers.presets,
                onDismiss = { picker = null },
                onSave = { newPresets ->
                    onChange { it.copy(timers = it.timers.copy(presets = newPresets)) }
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

private enum class SettingsCategory(val title: String, val subtitle: String, val icon: ImageVector) {
    APPEARANCE("Appearance", "Theme, colours and display", Icons.Outlined.Palette),
    ALARMS("Alarms", "Silence, snooze and calendar", Icons.Outlined.NotificationsNone),
    TIMERS("Timers", "Sounds, presets and vibration", Icons.Outlined.HourglassEmpty),
    MISCELLANEOUS("Miscellaneous", "Startup page and setup", Icons.Outlined.Home),
    ABOUT("About", "Version and privacy", Icons.Outlined.Info),
}

// Only the expanded presentation changes; the same controls and callbacks serve both layouts.
private val LocalSettingsCategory = staticCompositionLocalOf<SettingsCategory?> { null }

@Composable
private fun SettingsContentLayout(
    foldedScroll: ScrollState,
    foldedFalloff: Float,
    modifier: Modifier = Modifier,
    content: @Composable (SettingsCategory?) -> Unit,
) {
    if (!LocalAppWindowSizeInfo.current.isExpanded) {
        Column(
            modifier.fillMaxWidth()
                .progressiveListEdgeMask(topStrength = foldedFalloff, bottomStrength = 0f)
                .verticalScroll(foldedScroll)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content(null) }
        return
    }

    var selected by rememberSaveable { mutableStateOf(SettingsCategory.APPEARANCE) }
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
                SettingsCategory.entries.forEach { category ->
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
                            .selectable(active, role = Role.Tab, onClick = { selected = category })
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
                val falloffDistance = with(LocalDensity.current) { 32.dp.toPx() }
                val falloff by animateFloatAsState(
                    (scroll.value / falloffDistance).coerceIn(0f, 1f),
                    label = "settingsCategoryFalloff",
                )
                CompositionLocalProvider(LocalSettingsCategory provides category) {
                    Column(
                        Modifier.fillMaxSize()
                            .progressiveListEdgeMask(topStrength = falloff, bottomStrength = 0f)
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
    MOTION, ALARM_CARD_FORMAT, ALARM_LAYOUT, MISSED_ALARMS, THEME, SILENCE, SNOOZE, WEEK_START, PRIVACY, PRESETS, STARTUP_PAGE,
}

@Composable
private fun DefaultStartupPageDialog(
    current: DefaultStartupPage,
    onDismiss: () -> Unit,
    onSelect: (DefaultStartupPage) -> Unit,
) {
    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text("Default startup page") },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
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
                        RadioButton(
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
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(4.dp))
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
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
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
            .elasticClickable(onClick = { onCheckedChange(!checked) })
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
    val wallpaper = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) androidx.compose.material3.dynamicDarkColorScheme(context)
        else androidx.compose.material3.dynamicLightColorScheme(context)
    } else null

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(WakrStyle.FIRST_LIGHT, WakrStyle.MONOCHROME).forEach { option ->
                PaletteSwatch(option.label, wakrScheme(option, dark).primary,
                    !dynamic && style == option) { onStyle(option) }
            }
            if (wallpaper != null) {
                PaletteSwatch(
                    name = "Wallpaper",
                    color = wallpaper.primary,
                    selected = dynamic,
                    onClick = onDynamic,
                )
            }
            Palette.entries.forEach { palette ->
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
    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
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
                        RadioButton(selected = option == value, onClick = null)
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
    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text("Privacy") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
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
    presets: List<Int>,
    onDismiss: () -> Unit,
    onSave: (List<Int>) -> Unit,
) {
    var currentPresets by remember(presets) {
        mutableStateOf(normalizedTimerPresets(presets))
    }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text("Timer presets") },
        confirmButton = {
            TextButton(onClick = { onSave(currentPresets) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                currentPresets.forEachIndexed { index, seconds ->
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
                            "Preset ${index + 1}",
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
            initialSeconds = currentPresets[index],
            onDismiss = { editingIndex = null },
            onConfirm = { newSeconds ->
                val updated = currentPresets.toMutableList()
                updated[index] = newSeconds
                currentPresets = updated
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
    onConfirm: (Int) -> Unit,
) {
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

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = !compactSettingsDialog()),
        modifier = if (compactSettingsDialog()) Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp).fillMaxWidth() else Modifier,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {
            TextButton(
                onClick = {
                    val m = minText.toIntOrNull() ?: 0
                    val s = secText.toIntOrNull() ?: 0
                    val total = (m * 60 + s).coerceIn(1, 86399)
                    onConfirm(total)
                },
            ) {
                Text("Set")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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

                HorizontalEdgeBlurContainer(fadeLength = 16.dp) {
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
            }
        },
    )
}

@Composable
private fun HorizontalEdgeBlurContainer(
    modifier: Modifier = Modifier,
    fadeLength: Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                // Step 1: Draw base scrolling horizontal content
                drawContent()

                val width = size.width
                val height = size.height
                val fadePx = fadeLength.toPx()

                if (width <= 0f || height <= 0f || fadePx <= 0f) return@drawWithContent

                // Step 2: On Android 12+, render genuine progressive hardware blur overlays at left and right edges
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    drawIntoCanvas { canvas ->
                        val nativeCanvas = canvas.nativeCanvas

                        val blurPaint = Paint().apply {
                            isAntiAlias = true
                            setPaintBlurEffect(this, 24f, Shader.TileMode.DECAL)
                        }

                        // Left edge hardware blur overlay
                        val leftSave = nativeCanvas.saveLayer(
                            0f, 0f, fadePx, height, blurPaint
                        )
                        drawContent()

                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Black,
                                    Color.Black.copy(alpha = 0.60f),
                                    Color.Transparent,
                                ),
                                startX = 0f,
                                endX = fadePx,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                        nativeCanvas.restoreToCount(leftSave)

                        // Right edge hardware blur overlay
                        val rightStart = width - fadePx
                        if (rightStart > 0f) {
                            val rightSave = nativeCanvas.saveLayer(
                                rightStart, 0f, width, height, blurPaint
                            )
                            drawContent()

                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.60f),
                                        Color.Black,
                                    ),
                                    startX = rightStart,
                                    endX = width,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                            nativeCanvas.restoreToCount(rightSave)
                        }
                    }
                }

                // Step 3: Draw smooth alpha gradient falloff at left & right edges
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black,
                        ),
                        startX = 0f,
                        endX = fadePx,
                    ),
                    blendMode = BlendMode.DstIn,
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black,
                            Color.Transparent,
                        ),
                        startX = width - fadePx,
                        endX = width,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        content()
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun setPaintBlurEffect(paint: Paint, radius: Float, tileMode: Shader.TileMode) {
    runCatching {
        val method = paint.javaClass.getMethod("setRenderEffect", RenderEffect::class.java)
        method.invoke(paint, RenderEffect.createBlurEffect(radius, radius, tileMode))
    }
}

/** Material's minimum dialog width must yield to real side gutters in compact windows. */
@Composable
private fun compactSettingsDialog(): Boolean =
    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale > 1.1f
