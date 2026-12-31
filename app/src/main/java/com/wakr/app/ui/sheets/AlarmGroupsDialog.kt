package com.wakr.app.ui.sheets

import com.wakr.app.ui.WakrAlert
import com.wakr.app.ui.WakrButton
import com.wakr.app.ui.WakrTextButton
import com.wakr.app.ui.WakrSwitch
import com.wakr.app.ui.WakrChip
import com.wakr.app.ui.WakrIconButton
import com.wakr.app.ui.WakrCheck

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wakr.app.core.*
import com.wakr.app.ui.Horizon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private enum class GroupPage { HOME, MEMBERS, SCHEDULE, REVIEW }

private fun countLabel(n: Int) = if (n == 1) "1 alarm" else "$n alarms"
private fun GroupSchedule.caption() = when {
    minutes == 0 -> "Pause"
    minutes < 0 -> "${-minutes} min earlier"
    else -> "$minutes min later"
}

@Composable
private fun GroupCard(highlight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp),
        color = if (highlight) colors.primaryContainer else colors.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
internal fun AlarmGroupsDialog(
    alarms: List<Alarm>, selected: Set<Long>, use24: Boolean,
    onClose: () -> Unit, submit: (GroupEdit) -> Unit,
) {
    // Keep the same snapshot for review and apply. A changed alarm invalidates the transaction.
    val snapshot = remember { alarms }
    val groups = remember { snapshot.mapNotNull { it.group }.distinctBy { it.name }.sortedBy { it.name.lowercase() } }
    val locale = LocalConfiguration.current.locales[0]
    val clock = remember(use24, locale) { DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a", locale) }
    val date = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM", locale) }
    val minute by com.wakr.app.ui.rememberWallTicker(60_000L)
    val now = remember(minute) { java.time.Instant.ofEpochMilli(minute).atZone(java.time.ZoneId.systemDefault()) }
    val today = now.toLocalDate()
    val upcomingId = remember(now, snapshot) { nextOverview(snapshot, now)?.alarm?.id }
    var page by remember { mutableStateOf(GroupPage.HOME) }
    var focus by remember { mutableStateOf<AlarmGroup?>(null) }
    var ungroupedOnly by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(selected) }
    var draft by remember { mutableStateOf(GroupSchedule(today, today, 0)) }
    var confirmRemoval by remember { mutableStateOf(false) }
    fun members(group: AlarmGroup) = snapshot.filter { it.group?.name == group.name }
    fun edit(group: AlarmGroup?, ungrouped: Boolean = false) {
        focus = group
        ungroupedOnly = ungrouped
        name = group?.name.orEmpty()
        checked = if (group == null) selected else members(group).mapTo(mutableSetOf()) { it.id }
        page = GroupPage.MEMBERS
    }
    fun up() { page = if (page == GroupPage.REVIEW) GroupPage.SCHEDULE else GroupPage.HOME }
    val title = when (page) {
        GroupPage.HOME -> if (selected.isEmpty()) "Alarm groups" else "Add to group"
        GroupPage.MEMBERS -> if (focus == null) "New group" else "Edit group"
        GroupPage.SCHEDULE -> "Temporary schedule"
        GroupPage.REVIEW -> "Review changes"
    }

    AlarmFullscreenDialog(onClose, slideVertically = true,
        onNavigateUp = if (page == GroupPage.HOME) null else ::up) { close ->
        fun apply(changes: Map<Long, AlarmGroup?>) {
            close { submit(GroupEdit(snapshot, changes)) }
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                WakrIconButton(onClick = { if (page == GroupPage.HOME) close(onClose) else up() }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                }
                Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
            }
            key(page) {
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .imePadding().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (page) {
                        GroupPage.HOME -> {
                            if (selected.isNotEmpty()) {
                                Text("${countLabel(selected.size)} selected", style = MaterialTheme.typography.titleMedium)
                                Text("Each alarm belongs to one group and follows its schedule.")
                            } else if (groups.isEmpty()) {
                                GroupCard(true) {
                                    Horizon(Modifier.size(108.dp, 60.dp))
                                    Text("Alarms that go together", style = MaterialTheme.typography.headlineSmall)
                                    Text(if (snapshot.isEmpty()) "Create an alarm first, then add it to a group."
                                        else "Try College or Gym. Pause a group or change its times for a few days.")
                                }
                            }
                            groups.forEach { group ->
                                val list = members(group)
                                val next = nextOverview(list, now)
                                val rule = group.schedule?.takeUnless { it.end < today }
                                if (selected.isNotEmpty()) {
                                    GroupCard {
                                        AlarmOptionRow(group.name, Icons.Outlined.Folder,
                                            if (group.paused) "Paused" else rule?.caption() ?: countLabel(list.size)) {
                                            apply(selected.associateWith { group })
                                        }
                                    }
                                } else GroupCard(highlight = next != null && next.alarm.id == upcomingId) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f).clickable { edit(group) }.padding(vertical = 6.dp)) {
                                            Text(group.name, style = MaterialTheme.typography.headlineSmall)
                                            val repeat = list.map { it.repeatLabel() }.distinct().singleOrNull()
                                            Text(listOfNotNull(countLabel(list.size), if (group.paused) "Paused" else repeat)
                                                .joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                                        }
                                        WakrSwitch(checked = !group.paused, modifier = Modifier.semantics {
                                            contentDescription = "Enable ${group.name} group"
                                        }, onCheckedChange = { on ->
                                            apply(list.associate { it.id to group.copy(paused = !on) })
                                        })
                                    }
                                    if (next != null) {
                                        Text(clock.format(next.at), style = MaterialTheme.typography.displaySmall)
                                        Text("Next alarm · ${date.format(next.at)}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (rule != null) Text("${rule.caption()} · ${date.format(rule.start)} – ${date.format(rule.end)}")
                                    HorizontalDivider()
                                    if (list.any { !it.isOneShot }) {
                                        AlarmOptionRow("Temporary schedule", Icons.Outlined.CalendarMonth) {
                                            focus = group
                                            draft = rule?.copy(start = maxOf(today, rule.start)) ?: GroupSchedule(today, today, 0)
                                            page = GroupPage.SCHEDULE
                                        }
                                    }
                                    AlarmOptionRow("Edit group", Icons.Outlined.Edit) { edit(group) }
                                }
                            }
                            if (selected.isNotEmpty() && snapshot.any { it.id in selected && it.group != null }) {
                                WakrTextButton(onClick = { apply(selected.associateWith { null }) }) { Text("Remove from group") }
                            } else if (selected.isEmpty() && groups.isNotEmpty() && snapshot.any { it.group == null }) {
                                WakrTextButton(onClick = { edit(null, true) }) { Text("Manage ungrouped alarms") }
                            }
                            if (snapshot.isNotEmpty()) WakrButton(onClick = { edit(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                                Icon(Icons.Outlined.Add, null)
                                Text("New group")
                            }
                        }
                        GroupPage.MEMBERS -> {
                            val original = focus
                            val clean = name.trim()
                            val duplicate = groups.any { it != original && it.name.equals(clean, ignoreCase = true) }
                            OutlinedTextField(name, { name = it.take(32) }, label = { Text("Group name") },
                                singleLine = true, modifier = Modifier.fillMaxWidth(), isError = duplicate)
                            if (duplicate) Text("This name is already in use.", color = MaterialTheme.colorScheme.error)
                            Text("${countLabel(checked.size)} selected · Selecting an alarm moves it from its current group.")
                            GroupCard {
                                snapshot.filter { !ungroupedOnly || it.group == null }.forEach { a ->
                                    val chosen = a.id in checked
                                    Row(Modifier.fillMaxWidth().clickable {
                                        checked = if (chosen) checked - a.id else checked + a.id
                                    }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        WakrCheck(chosen, onCheckedChange = null)
                                        Column(Modifier.padding(start = 14.dp).weight(1f)) {
                                            Text(listOfNotNull(clock.format(a.time), a.label.takeIf { it.isNotBlank() }).joinToString(" · "),
                                                style = MaterialTheme.typography.titleMedium)
                                            Text(listOfNotNull(a.group?.name, a.repeatLabel(), if (!a.enabled) "Off" else null).joinToString(" · "),
                                                style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                            WakrButton(enabled = clean.isNotEmpty() && !duplicate && checked.isNotEmpty(), onClick = {
                                val group = original?.copy(name = clean) ?: AlarmGroup(clean)
                                apply(snapshot.filter { it.id in checked || (original != null && it.group == original) }
                                    .associate { it.id to if (it.id in checked) group else null })
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text("Save group") }
                            if (original != null) {
                                WakrTextButton(onClick = { confirmRemoval = true }) { Text("Remove group") }
                                if (confirmRemoval) WakrAlert(onDismissRequest = { confirmRemoval = false },
                                    title = { Text("Remove ${original.name}?") },
                                    text = { Text("Your alarms stay. Group pauses and temporary changes end.") },
                                    confirmButton = { WakrTextButton(onClick = {
                                        confirmRemoval = false
                                        apply(members(original).associate { it.id to null })
                                    }) { Text("Remove group") } },
                                    dismissButton = { WakrTextButton(onClick = { confirmRemoval = false }) { Text("Cancel") } })
                            }
                        }
                        GroupPage.SCHEDULE, GroupPage.REVIEW -> {
                            val group = checkNotNull(focus)
                            val list = members(group)
                            fun save(rule: GroupSchedule?) = apply(list.associate { it.id to group.copy(schedule = rule) })
                            GroupSchedulePanel(group, list, snapshot, now, date, clock, draft,
                                review = page == GroupPage.REVIEW, change = { draft = it },
                                next = { page = GroupPage.REVIEW }, adjust = ::up, save = ::save)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GroupSchedulePanel(
    group: AlarmGroup, members: List<Alarm>, all: List<Alarm>, now: ZonedDateTime,
    date: DateTimeFormatter, clock: DateTimeFormatter, draft: GroupSchedule, review: Boolean,
    change: (GroupSchedule) -> Unit, next: () -> Unit, adjust: () -> Unit, save: (GroupSchedule?) -> Unit,
) {
    val today = now.toLocalDate()
    val repeating = members.filterNot { it.isOneShot }
    val shifting = draft.minutes != 0
    val target = group.copy(schedule = draft)
    var dateField by remember { mutableStateOf("") }
    var input by remember { mutableStateOf(kotlin.math.abs(draft.minutes).takeIf { it > 0 }?.toString() ?: "60") }
    val amount = input.toIntOrNull()?.takeIf { it in 1..720 }
    Text(group.name, style = MaterialTheme.typography.headlineMedium)
    if (group.paused) Text("This group is switched off. The schedule takes effect when you turn it on.")
    if (!review) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WakrChip(!shifting, { change(draft.copy(minutes = 0)) }, label = { Text("Pause") })
            WakrChip(shifting, { if (!shifting) change(draft.copy(minutes = amount ?: 60)) }, label = { Text("Shift times") })
        }
        GroupCard {
            AlarmOptionRow("From", Icons.Outlined.CalendarMonth, date.format(draft.start)) { dateField = "From" }
            AlarmOptionDivider()
            AlarmOptionRow("Through", Icons.Outlined.CalendarMonth, date.format(draft.end)) { dateField = "Through" }
        }
        if (dateField.isNotEmpty()) {
            val start = dateField == "From"
            val initial = if (start) draft.start else draft.end
            val picker = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * 86_400_000L)
            val chosen = picker.selectedDateMillis?.let { LocalDate.ofEpochDay(it / 86_400_000L) }
            val valid = chosen != null && chosen >= today && (start || chosen in draft.start..draft.start.plusDays(364))
            DatePickerDialog(onDismissRequest = { dateField = "" }, confirmButton = {
                WakrTextButton(enabled = valid, onClick = {
                    if (chosen != null) change(if (start) draft.copy(start = chosen,
                        end = draft.end.takeIf { it in chosen..chosen.plusDays(364) } ?: chosen) else draft.copy(end = chosen))
                    dateField = ""
                }) { Text("Set") }
            }, dismissButton = { WakrTextButton(onClick = { dateField = "" }) { Text("Cancel") } }) {
                DatePicker(picker, title = { Text(if (start) "First day" else "Last day · up to 365 days",
                    Modifier.padding(start = 24.dp, top = 12.dp)) })
            }
        }
        if (shifting) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WakrChip(draft.minutes < 0, { change(draft.copy(minutes = -(amount ?: 60))) }, label = { Text("Earlier") })
                WakrChip(draft.minutes > 0, { change(draft.copy(minutes = amount ?: 60)) }, label = { Text("Later") })
            }
            OutlinedTextField(input, { raw ->
                input = raw.filter(Char::isDigit).take(3)
                input.toIntOrNull()?.takeIf { it in 1..720 }?.let {
                    change(draft.copy(minutes = if (draft.minutes < 0) -it else it))
                }
            }, label = { Text("Minutes (1–720)") }, modifier = Modifier.fillMaxWidth(), isError = amount == null,
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
    }
    if (!shifting || amount != null) {
        GroupCard(true) {
            Text(draft.caption(), style = MaterialTheme.typography.headlineSmall)
            Text("${date.format(draft.start)} – ${date.format(draft.end)}")
            if (shifting) repeating.forEach { a ->
                val shifted = a.time.plusMinutes(draft.minutes.toLong())
                val day = when {
                    draft.minutes > 0 && shifted < a.time -> " · next day"
                    draft.minutes < 0 && shifted > a.time -> " · previous day"
                    else -> ""
                }
                Text(a.label.ifBlank { "Alarm" } + (if (a.enabled) "" else " · Off"),
                    style = MaterialTheme.typography.labelLarge)
                Text("${clock.format(a.time)} → ${clock.format(shifted)}$day",
                    style = MaterialTheme.typography.titleLarge)
            }
            Text("${countLabel(repeating.size)} · Regular schedule resumes from ${date.format(draft.end.plusDays(1))}.")
        }
    }
    Text("Only repeating alarms change. One-time alarms and individual off switches stay as set." +
        (if (shifting) " Change once overrides a shift." else ""), style = MaterialTheme.typography.bodyMedium)
    if (!review) {
        WakrButton(enabled = (!shifting || amount != null) && draft.start >= today, onClick = next,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text("Review changes") }
        if (group.schedule?.end?.let { it >= today } == true) WakrTextButton(onClick = { save(null) }) {
            Text("Clear temporary schedule")
        }
        return
    }
    val warnings by produceState<List<AlarmConflict>?>(null, target, now) {
        value = null
        value = withContext(Dispatchers.Default) {
            val proposed = all.map { if (it.group == group) it.copy(group = target.copy(paused = false)) else it }
            groupConflicts(proposed, target.copy(paused = false), now)
        }
    }
    val conflicts = warnings
    if (conflicts == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    var keep by remember(conflicts) { mutableStateOf(false) }
    if (conflicts.isNotEmpty()) {
        GroupCard {
            Icon(Icons.Outlined.Warning, null, tint = MaterialTheme.colorScheme.primary)
            Text("Alarms close together", style = MaterialTheme.typography.titleLarge)
            conflicts.forEach { warning ->
                HorizontalDivider()
                listOf(warning.first, warning.second).forEach { item ->
                    val alarmName = item.alarm.label.ifBlank { "Alarm" }
                    Text(listOfNotNull(date.format(item.at), clock.format(item.at), item.alarm.group?.name,
                        alarmName).distinct().joinToString(" · "), style = MaterialTheme.typography.titleMedium)
                }
                Text(when (warning.minutes) {
                    0L -> "At the same time"
                    1L -> "1 minute apart"
                    else -> "${warning.minutes} minutes apart"
                }, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth().clickable { keep = !keep }, verticalAlignment = Alignment.CenterVertically) {
                WakrCheck(keep, onCheckedChange = { keep = it })
                Text(if (conflicts.size == 1) "Keep both alarms" else "Keep all alarms")
            }
        }
    } else if (shifting) Text("No other alarms within 10 minutes.")
    WakrTextButton(onClick = adjust) { Text("Adjust ${group.name}") }
    WakrButton(onClick = { save(draft) }, enabled = (conflicts.isEmpty() || keep) && draft.start >= today,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text("Apply schedule") }
}
