package com.wakr.app.ui

import com.wakr.app.data.editPreset

import androidx.compose.foundation.layout.heightIn

import com.wakr.app.core.asDuplicate
import com.wakr.app.core.missionsRemaining
import com.wakr.app.ui.missions.MissionChallenge
import com.wakr.app.ui.missions.MissionScreen
import com.wakr.app.ui.missions.title
import com.wakr.app.ui.sheets.AlarmFullscreenDialog

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest


import android.Manifest
import android.os.Build
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewList
import com.wakr.app.ui.theme.LocalWakrMotion
import com.wakr.app.data.WakrMotion
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import com.wakr.app.ui.screens.SelectionToolbar
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wakr.app.alarm.Notifications
import com.wakr.app.core.Alarm
import com.wakr.app.core.WorldCity
import com.wakr.app.data.DefaultStartupPage
import com.wakr.app.data.AlarmLayout
import androidx.compose.material.icons.outlined.Dashboard
import com.wakr.app.data.order
import com.wakr.app.ui.screens.AlarmsScreen
import androidx.compose.material.icons.outlined.WbSunny
import com.wakr.app.ui.screens.MorningScreen
import com.wakr.app.ui.screens.OnboardingScreen
import com.wakr.app.ui.screens.StopwatchScreen
import com.wakr.app.ui.screens.SettingsScreen
import com.wakr.app.ui.screens.TimersScreen
import com.wakr.app.ui.sheets.AlarmEditPage
import com.wakr.app.ui.sheets.NewAlarmPickerSheet
import com.wakr.app.ui.sheets.AddCitySheet
import com.wakr.app.ui.theme.ClockTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.wakr.app.ui.responsive.LocalAppWindowSizeInfo
import com.wakr.app.ui.responsive.rememberAppWindowSizeInfo

/** Breathing room between the dock and the navigation bar. */
private val DOCK_CLEARANCE = 20.dp

/**
 * How much of the bottom of every screen the floating dock is standing on.
 *
 * Derived from [DOCK_HEIGHT] rather than restated as a number. It was written out as a literal 96
 * once ("64 of pill, 20 under it, 12 above the last row"), and the moment the pill grew to 72 the
 * comment was still true and the constant was silently 8 dp short, which shows up as the last row
 * of every list tucked a little too far under the dock. There is nothing to notice and nothing to
 * fail; it just quietly looks wrong.
 */
private val DOCK_RESERVE = DOCK_HEIGHT + DOCK_CLEARANCE + 12.dp

internal val LocalAlarmCards24Hour = androidx.compose.runtime.staticCompositionLocalOf { false }

enum class Tab(val label: String, val icon: ImageVector, val key: String) {
    ALARMS("Alarms", Icons.Outlined.Alarm, Notifications.TAB_ALARMS),
    WORLD("World Clock", Icons.Outlined.Public, "world"),
    TIMERS("Timers", Icons.Outlined.HourglassEmpty, Notifications.TAB_TIMERS),
    STOPWATCH("Stopwatch", Icons.Outlined.Timer, Notifications.TAB_STOPWATCH),
    MORNING("Morning", Icons.Outlined.WbSunny, DefaultStartupPage.MORNING.tabKey),
}

/**
 * The app shell.
 *
 * Navigation is [ClockDock], a floating pill with a detached add button and no navigation bar, so
 * the alarm grid and the world-clock list run full-bleed to the bottom edge. That component owes
 * the accessibility contract a `ShortNavigationBar` would have supplied for free; see its own
 * documentation for what it pays and why.
 *
 * Settings are always available from the top-right gear, regardless of which page is visible.
 */
@Composable
fun ClockApp(startTab: String? = null, startRequestId: Long = 0L, vm: ClockViewModel = viewModel()) {
    val settings = vm.settings.collectAsStateWithLifecycle().value ?: return
    val cities by vm.cities.collectAsStateWithLifecycle()
    val windowSizeInfo = rememberAppWindowSizeInfo()

    val worldGrid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val worldCollapse = rememberSaveable { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val worldPresentation = remember(worldGrid) { com.wakr.app.ui.screens.WorldClockPresentation(worldGrid, worldCollapse) }
    val analogueMotion = rememberSaveable(stateSaver = com.wakr.app.ui.screens.ClockHandMotionSaver) {
        mutableStateOf(com.wakr.app.ui.screens.ClockHandMotion(java.time.ZoneId.systemDefault()))
    }
    ClockTheme(settings.theme) {
        val motion = LocalWakrMotion.current
        CompositionLocalProvider(LocalAppWindowSizeInfo provides windowSizeInfo,
            com.wakr.app.ui.screens.LocalWorldClockPresentation provides worldPresentation,
            com.wakr.app.ui.screens.LocalWorldOptions provides settings.world,
            com.wakr.app.ui.screens.LocalClockHandMotion provides analogueMotion) {
            val defaultTab = when (settings.defaultStartupPage) {
                DefaultStartupPage.ALARMS -> Tab.ALARMS
                DefaultStartupPage.WORLD -> Tab.WORLD
                DefaultStartupPage.TIMER -> Tab.TIMERS
                DefaultStartupPage.STOPWATCH -> Tab.STOPWATCH
                DefaultStartupPage.MORNING -> Tab.MORNING
            }

        var tab by rememberSaveable { mutableStateOf<Tab?>(null) }
        var handledStartRequest by rememberSaveable { mutableStateOf<Long?>(null) }

        // Hydrate startup tab once settings load from DataStore on cold start
        LaunchedEffect(startTab, startRequestId) {
            val navigation = resolveStartupNavigation(tab, startTab, startRequestId, handledStartRequest,
                true, defaultTab)
            tab = navigation.tab
            handledStartRequest = navigation.handledRequestId
        }

        val activeTab = tab ?: startTab?.let { k -> Tab.entries.firstOrNull { it.key == k } } ?: defaultTab
        LaunchedEffect(activeTab) {
            if (activeTab != Tab.WORLD) {
                worldPresentation.closePreview()
                worldPresentation.deletionSelection.value = emptySet()
                worldPresentation.deletionConfirmation.value = false
            }
        }

        var editing by remember { mutableStateOf<Alarm?>(null) }
        val context = androidx.compose.ui.platform.LocalContext.current
        var protectedAction by remember { mutableStateOf<Pair<List<Alarm>, () -> Unit>?>(null) }
        fun guardAlarmChanges(ids: Set<Long>, action: () -> Unit) {
            val alarms = vm.alarms.value.filter { it.id in ids }
            val running = alarms.firstOrNull { it.ringingAt != null && it.missionsRemaining }
            if (running != null) {
                runCatching { com.wakr.app.alarm.AlarmRingActivity.intent(context, running.id, running.label, running.ringingAt!!).send() }
                return
            }
            val protected = alarms.filter(vm::needsPreRingChallenge)
            if (protected.isEmpty()) action() else protectedAction = protected to action
        }
        fun requestEdit(alarm: Alarm) = guardAlarmChanges(setOf(alarm.id)) {
            editing = alarm
        }
        protectedAction?.let { (alarms, action) ->
            val challenges = remember(alarms) {
                alarms.flatMap { alarm -> alarm.wake.unlockMissions.map { alarm to it } }
            }
            val seed = remember(alarms) { System.nanoTime() }
            var step by remember(alarms) { mutableIntStateOf(0) }
            val (alarm, mission) = challenges[step]
            val close = { protectedAction = null }
            AlarmFullscreenDialog(onClose = close) {
                MissionScreen(
                    "Alarm protection",
                    "${alarm.label.ifBlank { "Alarm" }} · ${mission.type.title}",
                    step = step + 1, count = challenges.size,
                    onBack = close,
                    actions = { WakrTextButton(onClick = close) { Text("Cancel") } },
                ) {
                    androidx.compose.runtime.key(step) {
                        MissionChallenge(mission, seed + step) {
                            if (step + 1 == challenges.size) {
                                protectedAction = null
                                vm.authorizePreRingChanges(alarms)
                                action()
                            } else step++
                        }
                    }
                }
            }
        }
        var relativePicker by remember { mutableStateOf(false) }
        var showNewAlarmPicker by remember { mutableStateOf(false) }
        var showAddCitySheet by rememberSaveable { mutableStateOf(false) }
        var selectedWorldCityId by rememberSaveable { mutableStateOf<String?>(null) }
        var pendingWorldCityId by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(cities, pendingWorldCityId) {
            val id = pendingWorldCityId ?: return@LaunchedEffect
            if (cities.any { it.id == id }) {
                selectedWorldCityId = id
                pendingWorldCityId = null
            }
        }
        var alarmSelection by remember { mutableStateOf(emptySet<Long>()) }
        val alarmSelectionCount = alarmSelection.size
        var clearSelectionSignal by remember { mutableIntStateOf(0) }
        var selectAllSignal by rememberSaveable { mutableIntStateOf(0) }
        var duplicateSignal by remember { mutableIntStateOf(0) }
        var deleteClickSignal by remember { mutableIntStateOf(0) }
        var showSettings by rememberSaveable { mutableStateOf(false) }
        androidx.activity.compose.BackHandler(activeTab == Tab.WORLD && !showSettings && !showAddCitySheet &&
            worldPresentation.expanded && worldPresentation.deletionSelection.value.isEmpty()) {
            worldPresentation.closePreview()
        }
        val settingsProgress = remember { Animatable(if (showSettings) 1f else 0f) }
        val scope = rememberCoroutineScope()
        val wideClockPages = com.wakr.app.ui.screens.useWideClockPages(
            windowSizeInfo.screenWidthDp.value, windowSizeInfo.screenHeightDp.value,
            androidx.compose.ui.platform.LocalDensity.current.fontScale)

        fun openSettings() {
            showSettings = true
            scope.launch {
                settingsProgress.snapTo(0f)
                settingsProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = motion.duration(280), easing = FastOutSlowInEasing),
                )
            }
        }

        fun closeSettings() {
            scope.launch {
                settingsProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = motion.duration(230), easing = FastOutSlowInEasing),
                )
                showSettings = false
            }
        }

        PredictiveBackHandler(enabled = showSettings) { backEvents ->
            try {
                backEvents.collect { event ->
                    settingsProgress.snapTo(1f - event.progress)
                }
                settingsProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                )
                showSettings = false
            } catch (_: CancellationException) {
                // A cancelled back gesture can also cancel its handler coroutine. Finish
                // covering the previous page even if the gesture stopped a few pixels in.
                scope.launch {
                    settingsProgress.animateTo(1f, tween(motion.duration(220), easing = FastOutSlowInEasing))
                }
            }
        }
        val snackbar = remember { SnackbarHostState() }
        var healthOpen by rememberSaveable { mutableStateOf(false) }
        if (healthOpen) {
            val alarms by vm.alarms.collectAsStateWithLifecycle()
            com.wakr.app.ui.screens.AlarmHealthSheet(
                alarms = alarms, onClose = { healthOpen = false },
                onTest = { draft ->
                    healthOpen = false
                    if (showSettings) closeSettings()
                    vm.saveAlarm(draft) {
                        scope.launch { snackbar.showSnackbar("Test alarm set. Lock your phone to test it.") }
                    }
                },
            )
        }
        fun saveWithConfirmation(draft: Alarm) = guardAlarmChanges(setOf(draft.id)) {
            vm.saveAlarm(draft) { saved ->
                val now = java.time.ZonedDateTime.now()
                saved.nextFire(now)?.let { next ->
                    scope.launch { snackbar.showSnackbar("Alarm in ${com.wakr.app.core.humanUntil(now, next)}") }
                }
            }
        }

        // Asked once, on first composition. Denying it costs the notifications and nothing else.
        // The alarm still rings, because the ringer is a foreground service and audio, not a post.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }

        val showOnboarding = !settings.hasCompletedInitialSetup
        var isPostOnboardingStaggerToken by rememberSaveable { mutableIntStateOf(0) }

        val onboardingTransition = updateTransition(targetState = showOnboarding, label = "onboardingTransition")

        onboardingTransition.AnimatedContent(
            transitionSpec = {
                if (!targetState) {
                    slideInHorizontally(
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f),
                        initialOffsetX = { width -> width },
                    ) + fadeIn(tween(220)) togetherWith
                        slideOutHorizontally(
                            animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f),
                            targetOffsetX = { width -> -width },
                        ) + fadeOut(tween(200))
                } else {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(200))
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { isSetup ->
            if (isSetup) {
                OnboardingScreen(
                    onComplete = {
                        isPostOnboardingStaggerToken = 1
                        vm.updateSettings { it.copy(hasCompletedInitialSetup = true) }
                    },
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = settingsProgress.value
                                translationX = -size.width * 0.12f * p
                                // Keep pager state but skip drawing the fully covered clocks and dock.
                                alpha = if (p >= 1f) 0f else 1f
                            },
                    ) {
                Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            snackbarHost = { SwipeAwaySnackbarHost(snackbar, Modifier.padding(bottom = DOCK_RESERVE)) },
            topBar = {
                if ((activeTab == Tab.ALARMS && alarmSelectionCount > 0) ||
                    (activeTab == Tab.WORLD && worldPresentation.deletionSelection.value.isNotEmpty())) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .height(52.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SelectionToolbar(
                            selectedCount = if (activeTab == Tab.WORLD) worldPresentation.deletionSelection.value.size else alarmSelectionCount,
                            onClearSelection = {
                                if (activeTab == Tab.WORLD) worldPresentation.deletionSelection.value = emptySet()
                                else clearSelectionSignal++
                            },
                            onDeleteClick = {
                                if (activeTab == Tab.WORLD) worldPresentation.deletionConfirmation.value = true
                                else deleteClickSignal++
                            },
                            onSelectAll = {
                                if (activeTab == Tab.WORLD) {
                                    worldPresentation.deletionSelection.value = cities.mapTo(mutableSetOf()) { it.id }
                                } else selectAllSignal++
                            },
                            onDuplicate = if (activeTab == Tab.ALARMS) ({ duplicateSignal++ }) else null,
                            deleteDescription = if (activeTab == Tab.WORLD) "Delete selected locations" else "Delete selected alarms",
                        )
                    }
                } else {
                    TopAppBar(
                        title = {
                            if (activeTab == Tab.ALARMS) {
                                Text("Alarms", style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                            } else if (activeTab != Tab.MORNING) {
                                Text(activeTab.label,
                                    style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                            }
                        },
                        expandedHeight = 68.dp,
                        actions = {
                            AlarmLayoutPill(
                                visible = activeTab == Tab.ALARMS,
                                layout = settings.alarms.layout,
                                onSelect = { layout ->
                                    vm.updateSettings { it.copy(alarms = it.alarms.copy(layout = layout)) }
                                },
                            )
                            if (activeTab == Tab.ALARMS) com.wakr.app.ui.screens.HealthAction { healthOpen = true }
                            WakrIconButton(onClick = ::openSettings) {
                                Icon(
                                    Icons.Outlined.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                        ),
                    )
                }
            },
        ) { padding ->
            // Keep the bars' insets but let each screen own its horizontal margin, so a grid
            // and a full-bleed dial can differ without fighting the Scaffold.
            //
            // The dock floats over the content rather than displacing it, so the space it occupies
            // has to be reserved here by hand; otherwise the last alarm tile sits under the pill.
            val ld = LocalLayoutDirection.current
            val underDock = padding.calculateBottomPadding() + DOCK_RESERVE
            val body = PaddingValues(
                start = padding.calculateStartPadding(ld) + 16.dp,
                end = padding.calculateEndPadding(ld) + 16.dp,
                top = padding.calculateTopPadding(),
                bottom = underDock,
            )
            val edgeToEdge = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = underDock,
            )

          GlassBackdrop(Modifier.fillMaxSize()) {
            val pagerState = rememberPagerState(initialPage = activeTab.ordinal, pageCount = { Tab.entries.size })
            val jumpOffset = remember { Animatable(0f) }
            // Wait until first draw and onboarding settle. Keep at most one
            // neighbouring page on each side and leave its frame tickers asleep.
            var neighbours by remember { mutableIntStateOf(0) }
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.isScrollInProgress }.collectLatest { moving ->
                    if (!moving && neighbours == 0) {
                        kotlinx.coroutines.delay(600L)
                        neighbours = 1
                    }
                }
            }
            var pagerNavigationTarget by remember { mutableStateOf<Int?>(null) }
            var pagerNavigationRequest by remember { mutableIntStateOf(0) }
            LaunchedEffect(activeTab, pagerNavigationRequest) {
                val destination = activeTab.ordinal
                pagerNavigationTarget = destination
                // A return tap can target settledPage while the pager is still between pages.
                // Cancel/retarget immediately instead of leaving that interrupted scroll unfinished.
                val request = pagerNavigationRequest
                try {
                    jumpOffset.snapTo(0f)
                    if (pagerState.currentPage != destination || pagerState.currentPageOffsetFraction != 0f) {
                        if (motion == WakrMotion.REDUCED) pagerState.scrollToPage(destination)
                        else if (kotlin.math.abs(destination - pagerState.currentPage) > 1) {
                            // A dock jump should not compose every intervening screen.
                            val direction = if (destination > pagerState.currentPage) 1f else -1f
                            pagerState.scrollToPage(destination)
                            jumpOffset.snapTo(direction * 18f)
                            jumpOffset.animateTo(0f, tween(motion.duration(175), easing = FastOutSlowInEasing))
                        } else pagerState.animateScrollToPage(destination,
                            animationSpec = tween(motion.duration(270), easing = FastOutSlowInEasing))
                    }
                } finally {
                    // A user drag can cancel the animation. Release that request,
                    // without clearing a newer bottom-bar tap that replaced it.
                    if (request == pagerNavigationRequest) pagerNavigationTarget = null
                }
            }

            LaunchedEffect(pagerState) {
                snapshotFlow { Triple(pagerState.settledPage, pagerNavigationTarget, pagerState.isScrollInProgress) }
                    .distinctUntilChanged().drop(1).collect { (page, requested, scrolling) ->
                        // Intermediate programmatic settlements must not overwrite a newer tap.
                        if (requested == null && !scrolling) tab = Tab.entries[page]
                    }
            }
            // The same retained pager serves compact and wide layouts. Each wide clock
            // destination keeps its two-pane composition instead of showing the phone screen.
            val uncovered = !showSettings && !healthOpen && editing == null && !showNewAlarmPicker && !showAddCitySheet
            val pageContent: @Composable (Tab) -> Unit = { current ->
                // Keep retained neighbours composed, but wake only the visible page after the slide.
                val settled by remember(pagerState, current) {
                    androidx.compose.runtime.derivedStateOf {
                        !pagerState.isScrollInProgress && pagerState.settledPage == current.ordinal
                    }
                }
                val needsFrames = current == Tab.WORLD || current == Tab.TIMERS || current == Tab.STOPWATCH ||
                    (wideClockPages && current == Tab.ALARMS)
                val ticking = needsFrames && uncovered && settled
                CompositionLocalProvider(com.wakr.app.ui.theme.LocalClockActive provides ticking) {
                when (if (current == Tab.WORLD) Tab.ALARMS else current) {
                    Tab.ALARMS -> {
                        val alarms by vm.alarms.collectAsStateWithLifecycle()
                        val alarmCards: @Composable (Modifier, Boolean, PaddingValues) -> Unit = { layout, single, insets ->
                            CompositionLocalProvider(LocalAlarmCards24Hour provides settings.alarms.cards24Hour) {
                                AlarmsScreen(alarms = alarms, weekStart = settings.alarms.weekStart,
                                    staggerEntranceToken = isPostOnboardingStaggerToken,
                                    onStaggerConsumed = { isPostOnboardingStaggerToken = 0 },
                                    alarmLayout = settings.alarms.layout,
                                    selectAllSignal = selectAllSignal,
                                    duplicateSignal = duplicateSignal,
                                    onDuplicate = { selection -> selection.forEach { vm.saveAlarm(it.asDuplicate()) } },
                                    onToggle = { id -> alarms.find { it.id == id }?.let {
                                        guardAlarmChanges(setOf(id)) { vm.toggleAlarm(id) }
                                    } }, onEdit = ::requestEdit,
                                    onAddAlarm = { showNewAlarmPicker = true },
                                    onSkipOnce = { id, at ->
                                        guardAlarmChanges(setOf(id)) { vm.skipNext(id, at) }
                                    },
                                    onChangeOnce = { id, at, wall ->
                                        guardAlarmChanges(setOf(id)) {
                                            vm.changeNext(id, at, wall) { success ->
                                                scope.launch { snackbar.showSnackbar(if (success)
                                                    "Changed once. Repeat schedule kept." else "Schedule changed. Check the next alarm.") }
                                            }
                                        }
                                    },
                                    onDeleteAlarms = { ids -> guardAlarmChanges(ids) { vm.deleteAlarms(ids) } },
                                    onSelectionChange = { alarmSelection = it },
                                    clearSelectionSignal = clearSelectionSignal, deleteClickSignal = deleteClickSignal,
                                    editingAlarm = editing, widePane = single,
                                    watchAlarmVolume = current == Tab.ALARMS && activeTab == Tab.ALARMS && uncovered,
                                    contentPadding = insets, modifier = layout)
                            }
                        }
                        if (wideClockPages) {
                            com.wakr.app.ui.screens.WideClockPages(
                                worldSelected = current == Tab.WORLD,
                                cities = cities, selectedCityId = selectedWorldCityId,
                                onSelectCity = { selectedWorldCityId = it.id },
                                onShowLocalTime = { selectedWorldCityId = null },
                                alarmContent = { alarmCards(it, true, PaddingValues(vertical = 8.dp)) },
                                modifier = Modifier.padding(body))
                        } else {
                            val phoneTab = current
                            androidx.compose.runtime.key(phoneTab) {
                                if (phoneTab == Tab.WORLD) com.wakr.app.ui.screens.WorldClockPanel(
                                    flatPortrait = true, cities = cities, selectedCityId = selectedWorldCityId,
                                    onSelectCity = { selectedWorldCityId = it.id },
                                    onShowLocalTime = { selectedWorldCityId = null }, modifier = Modifier.padding(body))
                                else alarmCards(Modifier, false, PaddingValues(start = 16.dp, end = 16.dp,
                                    top = padding.calculateTopPadding(), bottom = underDock))
                            }
                        }
                    }
                    Tab.WORLD -> Unit // Routed to the clock content branch above.

                    Tab.TIMERS -> {
                        val timers by vm.timers.collectAsStateWithLifecycle()
                        val now = rememberElapsedTicker(active = timers.any {
                            it.state == com.wakr.app.core.TimerState.RUNNING || it.state == com.wakr.app.core.TimerState.FINISHED
                        } && ticking)
                        TimersScreen(
                            timers = timers,
                            draft = vm.draftDuration,
                            nowElapsedMillis = now,
                            presets = settings.timers,
                            onDigits = vm::pressTimerDigits,
                            onBackspace = vm::backspace,
                            onResetDraft = vm::resetTimerDraft,
                            onPreset = { slot -> vm.setTimerPreset(settings.timers.presets[slot],
                                settings.timers.names.getOrNull(slot).orEmpty()) },
                            onEditPreset = { index, seconds, name ->
                                vm.updateSettings { current ->
                                    current.copy(timers = current.timers.editPreset(index, seconds, name))
                                }
                            },
                            onStart = { vm.startTimer(it) },
                            onPauseResume = { vm.pauseOrResumeTimer(it) },
                            onExtend = { id, seconds -> vm.extendTimer(id, seconds) },
                            onCancel = { vm.cancelTimer(it) },
                            onRename = { id, name -> vm.renameTimer(id, name) },
                            contentPadding = edgeToEdge,
                        )
                    }

                    Tab.MORNING -> {
                        val alarms by vm.alarms.collectAsStateWithLifecycle()
                        val history by vm.wakeHistory.collectAsStateWithLifecycle(initialValue = emptyList())
                        MorningScreen(alarms, history, body, settings.alarms.cards24Hour,
                            selected = pagerState.settledPage == Tab.MORNING.ordinal,
                            onPauseAll = {
                                val ids = if (alarms.any { it.pausedGlobally }) emptySet() else alarms.filter { it.enabled }.map { it.id }.toSet()
                                guardAlarmChanges(ids) { vm.pauseOrResumeAll() }
                            },
                            onAdd = { showNewAlarmPicker = true },
                            onEdit = { alarm ->
                                if (wideClockPages) tab = Tab.ALARMS
                                requestEdit(alarm)
                            })
                    }

                    Tab.STOPWATCH -> {
                        val sw by vm.stopwatch.collectAsStateWithLifecycle()
                        val now = rememberElapsedTicker(active = sw.running && ticking)
                        StopwatchScreen(
                            stopwatch = sw,
                            nowElapsedMillis = now,
                            onToggle = { vm.toggleStopwatch() },
                            onLap = { vm.lap() },
                            onReset = { vm.resetStopwatch() },
                            contentPadding = edgeToEdge,
                        )
                    }
                }
                }
            }

            GlassStage(Modifier.fillMaxSize(), content = {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = neighbours,
                    key = { Tab.entries[it].key },
                    userScrollEnabled = !showSettings && !showAddCitySheet && !showNewAlarmPicker && editing == null &&
                        alarmSelectionCount == 0 && worldPresentation.deletionSelection.value.isEmpty(),
                    flingBehavior = PagerDefaults.flingBehavior(pagerState,
                        snapAnimationSpec = spring(stiffness = 380f, dampingRatio = .86f)),
                    modifier = Modifier.fillMaxSize().graphicsLayer { translationX = jumpOffset.value.dp.toPx() },
                ) { pageContent(Tab.entries[it]) }
            }) {
                val dockTab = if (pagerNavigationTarget == null)
                    Tab.entries[pagerState.currentPage] else activeTab
                ClockDock(
                    destinations = Tab.entries,
                    selected = dockTab,
                    pagePosition = {
                        // On lens release reveal the destination directly. Page swipes still track the finger.
                        pagerNavigationTarget?.toFloat() ?: (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    },
                    onSelect = {
                        if (it != activeTab || pagerState.isScrollInProgress ||
                            pagerState.currentPage != it.ordinal) {
                            pagerNavigationTarget = it.ordinal
                            pagerNavigationRequest++
                            tab = it
                        }
                    },
                    // Timer and Stopwatch retain their existing in-content actions.
                    showAdd = dockTab == Tab.ALARMS || dockTab == Tab.WORLD,
                    onAddLongPress = if (dockTab == Tab.ALARMS) ({ relativePicker = true; showNewAlarmPicker = true }) else null,
                    addLabel = if (dockTab == Tab.WORLD) "Add Location" else "Add alarm",
                    onAdd = { if (dockTab == Tab.WORLD) showAddCitySheet = true else showNewAlarmPicker = true },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = DOCK_CLEARANCE),
                    enableGlow = false,
                )
            }
          }
            }
            }

            if (showSettings) {
                val ground = MaterialTheme.colorScheme.background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Fill the last sliver in screen coordinates, outside the moving layer.
                        .drawBehind {
                            val remaining = 1f - settingsProgress.value
                            if (remaining > 0f && remaining < .1f) {
                                val cover = ((.1f - remaining) / .08f).coerceAtMost(1f)
                                drawRect(ground, alpha = cover,
                                    size = size.copy(width = size.width * remaining + 1f))
                            }
                        }
                        .graphicsLayer {
                            translationX = size.width * (1f - settingsProgress.value)
                            clip = true
                        },
                ) {
                    SettingsScreen(
                        settings = settings,
                        onChange = vm::updateSettings,
                        onBack = ::closeSettings,
                        onHealth = { healthOpen = true },
                        onReopenOnboarding = {
                            closeSettings()
                            vm.updateSettings { it.copy(hasCompletedInitialSetup = false) }
                        },
                    )
                }
            }
        }
    }
}

        editing?.let { draft ->
            AlarmEditPage(
                initial = draft,
                weekStart = settings.alarms.weekStart,
                onDismiss = { editing = null },
                onSave = { saveWithConfirmation(it); editing = null },
                onDelete = if (draft.id == 0L) null else ({ id -> guardAlarmChanges(setOf(id)) { vm.deleteAlarm(id) } }),
                onSkip = if (draft.id == 0L) null else ({ id -> guardAlarmChanges(setOf(id)) { vm.skipNext(id) }; editing = null }),
            )
        }

        if (showNewAlarmPicker) {
            NewAlarmPickerSheet(
                relative = relativePicker,
                initial = vm.blankAlarm(),
                weekStart = settings.alarms.weekStart,
                onDismiss = { showNewAlarmPicker = false; relativePicker = false },
                onSave = { alarm -> saveWithConfirmation(alarm); showNewAlarmPicker = false; relativePicker = false },
            )
        }

        if (showAddCitySheet) {
            AddCitySheet(
                existing = cities,
                nowUtcMillis = rememberWallTicker(60_000).value,
                onAdd = { city: WorldCity ->
                    pendingWorldCityId = city.id
                    vm.addCity(city)
                },
                onDismiss = { showAddCitySheet = false },
            )
        }
        }
    }
}


@Composable
internal fun AlarmLayoutPill(visible: Boolean, layout: AlarmLayout, onSelect: (AlarmLayout) -> Unit) {
    if (!visible) return
    var expanded by remember { mutableStateOf(false) }
    fun iconFor(value: AlarmLayout) = when (value) {
        AlarmLayout.GRID -> Icons.Outlined.GridView
        AlarmLayout.LIST -> Icons.Outlined.ViewList
        AlarmLayout.ADAPTIVE -> Icons.Outlined.Dashboard
    }
    Box {
        WakrIconButton(onClick = { expanded = true }) { Icon(iconFor(layout), "Alarm layout, ${layout.label}") }
        val glass = LocalGlass.current.applies(com.wakr.app.data.GlassPart.DIALOG)
        val menuShape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
        androidx.compose.material3.DropdownMenu(
            expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.liquid(com.wakr.app.data.GlassPart.DIALOG, menuShape),
            shape = menuShape,
            containerColor = if (glass) Color.Transparent else androidx.compose.material3.MenuDefaults.containerColor,
        ) {
            AlarmLayout.entries.forEach { choice ->
                androidx.compose.material3.DropdownMenuItem(
                    modifier = if (fullGlass(com.wakr.app.data.GlassPart.DIALOG)) {
                        Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            .controlLens(controlSource(separateWindow = true),
                                androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    } else Modifier,
                    text = { Text(choice.label, color = MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { Icon(iconFor(choice), null) },
                    trailingIcon = { WakrRadio(selected = choice == layout, onClick = null) },
                    onClick = { expanded = false; onSelect(choice) })
            }
        }
    }
}
