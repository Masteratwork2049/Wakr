package com.wakr.app.alarm

import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrOutline

import android.app.PendingIntent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.sp
import com.wakr.app.ui.AlarmNamePill
import com.wakr.app.ui.Horizon
import com.wakr.app.ui.theme.LocalWakrMotion
import androidx.compose.ui.graphics.graphicsLayer
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.key

import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import com.wakr.app.ui.screens.AlarmTimeReadout
import com.wakr.app.ui.screens.fittedAlarmTimeCap
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.coerceAtLeast
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakr.app.ui.missions.MissionScreen
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.wakr.app.core.Alarm
import com.wakr.app.core.WakeOptions
import com.wakr.app.core.canSnooze
import com.wakr.app.core.ringMissions
import com.wakr.app.ui.missions.MissionChallenge
import com.wakr.app.ui.missions.title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wakr.app.data.ClockSettings
import com.wakr.app.data.ClockStore
import com.wakr.app.ui.rememberWallTicker
import com.wakr.app.ui.theme.ClockFace
import com.wakr.app.ui.theme.ClockTheme

/**
 * The screen a ringing alarm puts in front of you.
 *
 * ## Getting onto a locked phone
 *
 * `setShowWhenLocked` and `setTurnScreenOn` are the modern replacements for the deprecated window
 * flags, and they are the reason this appears over the keyguard with the display off. They are set
 * before `setContent` because the window attributes have to be right before the first frame.
 *
 * Back from a mission returns to the ringing controls. Closing the ring is an occurrence action
 * handled by [ClockActionReceiver], so interactivity and dismissal rules match the notification.
 */
class AlarmRingActivity : ComponentActivity() {
    private var alertCanReturn = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val incoming = intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1L) to intent.getLongExtra(UpcomingAlarm.AT, -1L)
        if (AlarmService.ringing.value?.let { it != incoming } == true) return
        val sameOccurrence = incoming == (this.intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1L) to
            this.intent.getLongExtra(UpcomingAlarm.AT, -1L))
        setIntent(intent)
        if (!sameOccurrence) recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = android.media.AudioManager.STREAM_ALARM

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val initial = intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1L) to intent.getLongExtra(UpcomingAlarm.AT, -1L)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        setContent {
            val settings by produceState(ClockSettings()) {
                while (!RuntimeAlarms.unlocked(applicationContext)) delay(350)
                ClockStore(applicationContext).settings.collect { value = it }
            }
            // Android may update the existing notification without launching a new full-screen intent.
            var displayed by remember { mutableStateOf(AlarmService.ringing.value ?: initial) }
            LaunchedEffect(Unit) {
                AlarmService.ringing.collect { owner ->
                    if (owner != null && owner != displayed) displayed = owner
                }
            }
            androidx.compose.runtime.key(displayed) {
                val (id, at) = displayed
                val label = if (displayed == initial) intent.getStringExtra(EXTRA_LABEL).orEmpty() else ""
                SideEffect {
                    if (intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1L) != id ||
                        intent.getLongExtra(UpcomingAlarm.AT, -1L) != at) {
                        setIntent(screenIntent(this@AlarmRingActivity, id, label, at))
                    }
                }
                RingContent(settings, id, at, label)
            }
        }
    }

    @Composable
    private fun RingContent(settings: ClockSettings, id: Long, at: Long, label: String) {
        ClockTheme(settings.theme) {
            var completing by remember(id, at) { mutableStateOf(false) }
            var confirmation by remember(id, at) { mutableStateOf<RingConfirmation?>(null) }
            val scope = rememberCoroutineScope()
            val alarm by produceState<Alarm?>(null, id, at) {
                while (true) {
                    val found = withContext(Dispatchers.IO) {
                        RuntimeAlarms.read(applicationContext).firstOrNull { it.id == id && it.ringingAt == at }
                    }
                    if (found != null) value = found
                    else if (!completing && confirmation == null && AlarmService.ringing.value == null) {
                        finish()
                        break
                    }
                    delay(350)
                }
            }
            SideEffect { alertCanReturn = alarm != null && !completing && confirmation == null }
            val current = alarm ?: return@ClockTheme
            val mission = current.ringMissions.getOrNull(current.missionIndex)
            val awaitingUnlock = mission == null && current.missionIndex < current.privateMissionCount
            var showMission by rememberSaveable(id, at) { mutableStateOf(false) }
            val missionStates = rememberSaveableStateHolder()
            val muteState by AlarmService.mute.collectAsStateWithLifecycle()
            val muteControl = timedMuteControl(current.wake, muteState?.takeIf { it.occurrence == (id to at) })
            val canOpenMission = mission != null || awaitingUnlock
            BackHandler(enabled = showMission && canOpenMission && !completing && confirmation == null) {
                showMission = false
            }
            val lightBars = MaterialTheme.colorScheme.surface.luminance() > .5f
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
            suspend fun closeRing(actionName: String, origin: Offset, solvedMissionIndex: Int? = null) {
                if (completing || confirmation != null) return
                completing = true
                try {
                    val receipt = withContext(NonCancellable + Dispatchers.IO) {
                        finishRing(applicationContext, id, at, actionName, solvedMissionIndex)
                    } ?: return
                    confirmation = RingConfirmation(receipt.snoozeMinutes, origin,
                        emergency = actionName == ClockActionReceiver.ACTION_EMERGENCY,
                        label = current.label.ifBlank { "Alarm" },
                        missions = if (solvedMissionIndex != null) solvedMissionIndex + 1 else 0,
                        wakeCheckAt = receipt.wakeCheckAt, snoozedUntil = receipt.snoozedUntil)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    android.util.Log.e("AlarmRingActivity", "Unable to complete alarm action", error)
                } finally {
                    completing = false
                }
            }
            LaunchedEffect(current.wake.voiceAnnounceEnabled) {
                if (current.wake.voiceAnnounceEnabled) {
                    val attrs = window.attributes
                    val levels = listOf(.22f, .36f, .55f, .75f, 1f)
                    for (level in levels) {
                        attrs.screenBrightness = level
                        window.attributes = attrs
                        delay(4000)
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                            .then(if (confirmation != null) Modifier.clearAndSetSemantics {} else Modifier),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                            val snooze: ((Offset) -> Unit)? = if (current.canSnooze()) ({ origin ->
                                scope.launch { closeRing(ClockActionReceiver.ACTION_SNOOZE, origin) }
                            }) else null
                            val snoozeMinutes = current.snoozeMinutes(settings.alarms.snoozeMinutes)
                            val emergency: ((Offset) -> Unit)? = if (current.wake.emergencyStopEnabled) ({ origin ->
                                scope.launch { closeRing(ClockActionReceiver.ACTION_EMERGENCY, origin) }
                            }) else null
                            val mute: () -> Unit = { scope.launch { AlarmService.toggleMute(id, at) } }
                            val name = current.label.ifBlank { label.ifBlank { "Alarm" } }
                            if (showMission && canOpenMission) {
                                val count = maxOf(current.ringMissions.size, current.privateMissionCount, 1)
                                val step = current.missionIndex + 1
                                MissionScreen(
                                    name,
                                    mission?.type?.title ?: "Wake-up missions",
                                    step = step, count = count,
                                    onBack = { if (!completing && confirmation == null) showMission = false },
                                    actions = {
                                        if (snooze != null) RingActionPill(
                                            "Snooze · $snoozeMinutes min", Icons.Outlined.Snooze, onAction = snooze,
                                        )
                                        AlarmSoundActions(muteControl, mute, emergency)
                                    },
                                ) {
                                    if (mission == null) {
                                        Text("Unlock the phone to continue your wake-up mission.")
                                        WakrOutline(onClick = {
                                            getSystemService(android.app.KeyguardManager::class.java)
                                                .requestDismissKeyguard(this@AlarmRingActivity, null)
                                        }) { Text("Unlock phone") }
                                    } else missionStates.SaveableStateProvider("mission:$id:$at:${current.missionIndex}") {
                                        MissionChallengeWithOrigin(mission, (current.firstRingAt ?: at) xor mission.id) { origin ->
                                            if (step == count) {
                                                scope.launch { closeRing(ClockActionReceiver.ACTION_DISMISS, origin, current.missionIndex) }
                                            } else lifecycleScope.launch {
                                                val updated = RuntimeAlarms.update(applicationContext) { alarms -> alarms.map { candidate ->
                                                    if (candidate.id == id && candidate.ringingAt == at &&
                                                        candidate.missionIndex == current.missionIndex) {
                                                        candidate.copy(missionIndex = candidate.missionIndex + 1)
                                                    } else candidate
                                                } }
                                                updated.firstOrNull { it.id == id && it.ringingAt == at }?.let {
                                                    RuntimeAlarms.mirror(applicationContext, it)
                                                    AlarmService.refreshRing(id, at)
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                AlarmRingingScreen(name, snoozeMinutes, snooze, canOpenMission, muteControl, mute, emergency,
                                    missionCount = maxOf(current.ringMissions.size, current.privateMissionCount),
                                    completed = current.missionIndex,
                                    snoozesLeft = current.wake.maxSnoozes?.minus(current.snoozeCount)) { origin ->
                                    if (canOpenMission) showMission = true
                                    else scope.launch { closeRing(ClockActionReceiver.ACTION_DISMISS, origin) }
                                }
                            }
                        }
                    }
                    confirmation?.let { result -> RingConfirmationOverlay(result, onFinished = {
                        if (AlarmService.ringing.value == null) finish()
                    }) }
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val id = intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1L)
        val at = intent.getLongExtra(UpcomingAlarm.AT, -1L)
        if (alertCanReturn && !isFinishing && AlarmService.isAlarmRinging(id, at)) {
            launchAlertIfAllowed(this, screenIntent(this, id, intent.getStringExtra(EXTRA_LABEL).orEmpty(), at))
        }
    }

    override fun onStop() {
        super.onStop()
        val id = intent.getLongExtra(AlarmReceiver.EXTRA_ID, -1L)
        val at = intent.getLongExtra(UpcomingAlarm.AT, -1L)
        if (alertCanReturn && !isFinishing && !isChangingConfigurations && AlarmService.isAlarmRinging(id, at)) {
            sendAlertReturn(this, intent(this, id, intent.getStringExtra(EXTRA_LABEL).orEmpty(), at))
        }
    }

    companion object {
        const val EXTRA_LABEL = "label"

        private fun screenIntent(context: Context, id: Long, label: String, at: Long) =
            Intent(context, AlarmRingActivity::class.java)
                .setData(android.net.Uri.parse("wakr://ring/$id/$at"))
                .putExtra(UpcomingAlarm.AT, at)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(AlarmReceiver.EXTRA_ID, id)
                .putExtra(EXTRA_LABEL, label)

        fun intent(context: Context, id: Long, label: String, at: Long): PendingIntent =
            alertActivityIntent(context, id.toInt(), screenIntent(context, id, label, at))

    }
}

@Composable
internal fun AlarmRingingScreen(
    label: String,
    snoozeMinutes: Int,
    onSnooze: ((Offset) -> Unit)?,
    hasMission: Boolean,
    muteControl: MuteControl?,
    onMute: () -> Unit,
    onEmergency: ((Offset) -> Unit)?,
    previewTime: java.time.LocalTime? = null,
    missionCount: Int = 0,
    completed: Int = 0,
    snoozesLeft: Int? = null,
    onPrimary: (Offset) -> Unit,
) {
    val now by rememberWallTicker(60_000L)
    val time = previewTime ?: java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
    val is24Hour = com.wakr.app.ui.rememberSystem24HourFormat()
    val colors = MaterialTheme.colorScheme
    val motion = LocalWakrMotion.current
    val entry = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(motion) { entry.animateTo(1f, androidx.compose.animation.core.tween(motion.duration(400))) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        val height = maxHeight
        val cap = minOf(maxWidth * .30f, height * .22f, 148.dp).coerceAtLeast(48.dp)
        val compact = height < 480.dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = height),
            verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                AlarmNamePill(label)
                RingingClockReadout(time, is24Hour, cap, Modifier.fillMaxWidth())
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!compact) Horizon(Modifier.size(156.dp, 58.dp).graphicsLayer {
                    translationY = (1f - entry.value) * 8.dp.toPx()
                    alpha = entry.value
                })
                val remaining = (missionCount - completed).coerceAtLeast(1)
                val info = listOfNotNull(
                    if (hasMission) (if (remaining == 1) "1 mission to dismiss" else "$remaining missions to dismiss") else null,
                    if (onSnooze != null && snoozesLeft != null)
                        (if (snoozesLeft == 1) "1 snooze left" else "$snoozesLeft snoozes left") else null
                ).joinToString(" · ")
                if (info.isNotEmpty()) Text(info, textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RingActionPill(when {
                    !hasMission -> "Dismiss"
                    completed > 0 -> "Continue missions"
                    missionCount == 1 -> "Start mission"
                    else -> "Start missions"
                }, Icons.Outlined.Check, primary = true, onAction = onPrimary)
                if (onSnooze != null) RingActionPill(
                    "Snooze · $snoozeMinutes min", Icons.Outlined.Snooze, onAction = onSnooze)
                AlarmSoundActions(muteControl, onMute, onEmergency)
            }
        }
    }
}

@Composable
private fun MissionChallengeWithOrigin(
    mission: com.wakr.app.core.AlarmMission,
    seed: Long,
    onPass: (Offset) -> Unit,
) {
    var bounds by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var release by remember { mutableStateOf<Offset?>(null) }
    Box(Modifier.fillMaxWidth().onGloballyPositioned { bounds = it }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val up = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.previousPressed && !it.pressed }
                if (up != null) release = bounds?.takeIf { it.isAttached }?.localToRoot(up.position)
            }
        }
    }) {
        MissionChallenge(mission, seed, allowScannerFallback = true) {
            val center = bounds?.takeIf { it.isAttached }?.let {
                it.localToRoot(Offset(it.size.width / 2f, it.size.height / 2f))
            }
            onPass(release ?: center ?: Offset.Zero)
        }
    }
}

@Composable
internal fun RingingClockReadout(
    time: java.time.LocalTime,
    use24h: Boolean,
    cap: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val spokenTime = time.format(java.time.format.DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm a"))
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val font = (cap.value / .74f / scale).coerceAtLeast(25f).sp
    val text = time.format(java.time.format.DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm"))
    Row(modifier.clearAndSetSemantics { contentDescription = spokenTime },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.displayLarge.copy(
            fontFamily = ClockFace.family(font.value, 38f, 320),
            fontSize = font, lineHeight = font, fontFeatureSettings = "tnum"),
            modifier = Modifier.weight(1f, fill = false), maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                minFontSize = 24.sp, maxFontSize = font, stepSize = 2.sp))
        if (!use24h) Text(if (time.hour < 12) "AM" else "PM",
            Modifier.padding(start = 6.dp, bottom = cap * .10f), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
internal fun timedMuteControl(wake: WakeOptions, mute: AlarmMute?): MuteControl? {
    val deadline = mute?.untilElapsedMs ?: mute?.availableAgainAtElapsedMs
    if (deadline == null) return wake.muteControl(mute, SystemClock.elapsedRealtime())
    return key(deadline) {
        val now by produceState(SystemClock.elapsedRealtime(), deadline) {
            while (true) {
                value = SystemClock.elapsedRealtime()
                val remaining = deadline - value
                if (remaining <= 0) break
                delay((remaining - 1) % 1_000 + 1)
            }
        }
        wake.muteControl(mute, now)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun AlarmSoundActions(muteControl: MuteControl?, onMute: () -> Unit, onEmergency: ((Offset) -> Unit)?) {
    if (muteControl == null && onEmergency == null) return
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (muteControl != null) WakrTextButton(
            enabled = muteControl.enabled, onClick = onMute, modifier = Modifier.weight(1f).heightIn(min = 54.dp)
        ) { Text(muteControl.label, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        if (onEmergency != null) Box(Modifier.weight(1f)) { EmergencyStopButton(onEmergency) }
    }
}
