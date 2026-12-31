package com.wakr.app.data

import com.wakr.app.alarm.Notifications
import com.wakr.app.ui.theme.Palette
import java.time.DayOfWeek

/**
 * Every preference the app has, in one tree.
 *
 * Grouped by feature, then surfaced from one persistent app-wide settings sheet. This keeps the
 * navigation affordance consistent while leaving room to add more preferences later.
 */
data class ClockSettings(
    val alarms: AlarmSettings = AlarmSettings(),
    val world: WorldClockSettings = WorldClockSettings(),
    val timers: TimerSettings = TimerSettings(),
    val theme: ThemeSettings = ThemeSettings(),
    val defaultStartupPage: DefaultStartupPage = DefaultStartupPage.ALARMS,
    val hasCompletedInitialSetup: Boolean = false,
)

enum class AlarmLayout(val label: String) { GRID("Grid"), LIST("List"), ADAPTIVE("Adaptive") }

data class AlarmSettings(
    /** How long a ringing alarm keeps ringing before it gives up. */
    /** Minutes a ringing alarm keeps going before it gives up. **0 means never.** */
    val silenceAfterMinutes: Int = 10,
    val snoozeMinutes: Int = 10,
    val cards24Hour: Boolean = false,
    val weekStart: WeekStart = WeekStart.SYSTEM,
    val layout: AlarmLayout = AlarmLayout.GRID,
    val defaultMissedAlarmRepeats: Int = 0,
)

data class WorldClockSettings(
    val deleteTutorialShown: Boolean = false,
    val showSeconds: Boolean = false,
    val hourFormat: HourFormat = HourFormat.SYSTEM,
)

data class TimerSettings(
    /** A `content://` ringtone URI, or null for the system default alarm sound. */
    val soundUri: String? = null,
    val vibrate: Boolean = true,
    /** Presets are stored as total seconds, in the order shown on the timer page. */
    val presets: List<Int> = DEFAULT_TIMER_PRESETS,
    val names: List<String> = List(DEFAULT_TIMER_PRESETS.size) { "" },
)

internal fun TimerSettings.editPreset(slot: Int, seconds: Int, name: String): TimerSettings {
    if (slot !in DEFAULT_TIMER_PRESETS.indices || seconds !in 1..86399) return this
    return copy(
        presets = normalizedTimerPresets(presets).mapIndexed { i, old -> if (i == slot) seconds else old },
        names = DEFAULT_TIMER_PRESETS.indices.map { i ->
            if (i == slot) name.trim().take(30) else names.getOrNull(i).orEmpty()
        },
    )
}

val DEFAULT_TIMER_PRESETS: List<Int> = listOf(60, 120, 300, 600, 900, 1800)

internal fun normalizedTimerPresets(presets: List<Int>): List<Int> =
    DEFAULT_TIMER_PRESETS.mapIndexed { index, default -> presets.getOrNull(index)?.takeIf { it > 0 } ?: default }
const val SILENT = "silent"

fun formatPresetLabel(seconds: Int): String = when {
    seconds >= 3600 && seconds % 3600 == 0 -> "${seconds / 3600}h"
    seconds >= 3600 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    seconds >= 60 && seconds % 60 == 0 -> "${seconds / 60} min"
    seconds >= 60 -> "${seconds / 60}m ${seconds % 60}s"
    else -> "${seconds}s"
}


enum class WakrStyle(val label: String) {
    FIRST_LIGHT("First Light"), MONOCHROME("Monochrome"), PALETTE("Palette")
}

enum class WakrMotion(val label: String) {
    EXPRESSIVE("Expressive"), BALANCED("Balanced"), REDUCED("Reduced motion");
    fun duration(ms: Int): Int = when (this) {
        EXPRESSIVE -> ms
        BALANCED -> ms * 3 / 4
        REDUCED -> 0
    }
}

data class ThemeSettings(
    val dynamicColor: Boolean = false,
    val palette: Palette = Palette.CONCEPT,
    val darkMode: DarkMode = DarkMode.DARK,
    val amoledBlack: Boolean = true,
    val style: WakrStyle = WakrStyle.FIRST_LIGHT,
    val motion: WakrMotion = WakrMotion.EXPRESSIVE,
    val glass: GlassSettings = GlassSettings(),
)

enum class DarkMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class HourFormat(val label: String) { SYSTEM("System default"), H12("12-hour"), H24("24-hour") }

enum class WeekStart(val label: String, val day: DayOfWeek?) {
    SYSTEM("System default", null),
    SATURDAY("Saturday", DayOfWeek.SATURDAY),
    SUNDAY("Sunday", DayOfWeek.SUNDAY),
    MONDAY("Monday", DayOfWeek.MONDAY),
}

enum class DefaultStartupPage(val label: String, val tabKey: String) {
    ALARMS("Alarms", Notifications.TAB_ALARMS),
    WORLD("World Clock", "world"),
    TIMER("Timer", Notifications.TAB_TIMERS),
    STOPWATCH("Stopwatch", Notifications.TAB_STOPWATCH),
    MORNING("Morning", "morning");

    companion object {
        fun fromName(name: String?): DefaultStartupPage {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ALARMS
        }
    }
}

/**
 * The seven weekday letters, rotated to start on [start].
 *
 * The alarm tile draws these, so the setting has to reach all the way into the grid rather than
 * only into a picker. An app that starts the week on Monday in the editor and on Sunday in the
 * tile is worse than one that never offered the choice.
 */
fun WeekStart.order(systemFirstDay: DayOfWeek): List<DayOfWeek> {
    val first = day ?: systemFirstDay
    return (0..6).map { DayOfWeek.of((first.value - 1 + it) % 7 + 1) }
}
