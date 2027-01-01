package com.grabsterstudios.materialx.ui.compose

import androidx.compose.foundation.layout.PaddingValues
import com.grabsterstudios.materialx.ui.common.pageCard
import com.grabsterstudios.materialx.designsystem.Space
import androidx.compose.runtime.mutableIntStateOf
import com.grabsterstudios.materialx.designsystem.scrimColor
import com.grabsterstudios.materialx.designsystem.revealOut
import com.grabsterstudios.materialx.designsystem.revealIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grabsterstudios.materialx.data.drafts.DraftPoll
import com.grabsterstudios.materialx.model.ReplyControl
import java.util.Calendar
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** "Tue 16 Dec, 09:00" (or "Today, 09:00" / "Tomorrow, 09:00") in the phone's language and clock. */
fun scheduleLabel(at: Long, now: Long = System.currentTimeMillis()): String {
    val day = Calendar.getInstance().apply { timeInMillis = at }
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(at))
    val days = run {
        fun Calendar.dayIndex() = get(Calendar.YEAR) * 400 + get(Calendar.DAY_OF_YEAR)
        day.dayIndex() - today.dayIndex()
    }
    val date = when (days) {
        0 -> "Today"
        1 -> "Tomorrow"
        else -> android.text.format.DateFormat.format(
            android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(),
                if (day.get(Calendar.YEAR) == today.get(Calendar.YEAR)) "EEEdMMM" else "EEEdMMMyyyy"),
            at,
        ).toString()
    }
    return "$date, $time"
}

/** How X words each reply setting, and its icon. */
val ReplyControl.label: String
    get() = when (this) {
        ReplyControl.Everyone -> "Everyone"
        ReplyControl.Following -> "Accounts you follow"
        ReplyControl.Verified -> "Verified accounts"
        ReplyControl.Mentioned -> "Only accounts you mention"
    }

val ReplyControl.rowLabel: String
    get() = when (this) {
        ReplyControl.Everyone -> "Everyone can reply"
        ReplyControl.Following -> "Accounts you follow can reply"
        ReplyControl.Verified -> "Verified accounts can reply"
        ReplyControl.Mentioned -> "Only accounts you mention can reply"
    }

val ReplyControl.icon: ImageVector
    get() = when (this) {
        ReplyControl.Everyone -> Icons.Outlined.Public
        ReplyControl.Following -> Icons.Outlined.PeopleOutline
        ReplyControl.Verified -> Icons.Outlined.Verified
        ReplyControl.Mentioned -> Icons.Outlined.AlternateEmail
    }

/** The "Everyone can reply" line under the first post, like x.com's composer. */
@Composable
internal fun ReplyControlRow(control: ReplyControl, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clip(RoundedCornerShape(24.dp)).clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(control.icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(control.rowLabel, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Who can reply: four choices, each with a shaped badge. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReplyControlSheet(current: ReplyControl, title: String = "Who can reply?", onPick: (ReplyControl) -> Unit, onDismiss: () -> Unit) {
    val state = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(scrimColor = scrimColor(), onDismissRequest = onDismiss, sheetState = state) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.l)) {
            Text(title, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.padding(horizontal = Space.l))
            Text(
                "Anyone mentioned can always reply.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Space.l, end = Space.l, top = Space.xs, bottom = Space.m),
            )
            ReplyControl.entries.forEach { c ->
                val on = c == current
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(c) }.heightIn(min = 64.dp).padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = MaterialShapes.Cookie9Sided.toShape(),
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) { Box(contentAlignment = Alignment.Center) { Icon(c.icon, null, Modifier.size(24.dp)) } }
                    Spacer(Modifier.width(16.dp))
                    Text(
                        c.label, style = if (on) MaterialTheme.typography.titleMediumEmphasized else MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (on) Icon(Icons.Filled.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/**
 * Post / Schedule as an M3E split button: the main action, and a menu with Schedule… and Save
 * as template.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PostSplitButton(
    label: String, enabled: Boolean, onPost: () -> Unit,
    scheduled: Boolean, onSchedule: () -> Unit, onUnschedule: () -> Unit,
    canTemplate: Boolean, onTemplate: () -> Unit,
    canUnschedule: Boolean = true,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.LeadingButton(onClick = onPost, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    if (scheduled) { Icon(Icons.Outlined.Schedule, null, Modifier.size(18.dp)); Spacer(Modifier.width(Space.s)) }
                    Text(label)
                }
            },
            trailingButton = {
                val turn by animateFloatAsState(if (menu) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chevron")
                SplitButtonDefaults.TrailingButton(
                    checked = menu, onCheckedChange = { menu = it }, modifier = Modifier.heightIn(min = 48.dp),
                ) { Icon(Icons.Filled.KeyboardArrowDown, "More ways to post", Modifier.size(20.dp).rotate(turn)) }
            },
        )
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(if (scheduled) "Change time" else "Schedule…") },
                leadingIcon = { Icon(Icons.Outlined.Schedule, null) },
                onClick = { menu = false; onSchedule() },
            )
            if (scheduled && canUnschedule) DropdownMenuItem(
                text = { Text("Don't schedule") },
                leadingIcon = { Icon(Icons.Filled.Close, null) },
                onClick = { menu = false; onUnschedule() },
            )
            DropdownMenuItem(
                text = { Text("Save as template") },
                leadingIcon = { Icon(Icons.Outlined.Bookmarks, null) },
                enabled = canTemplate,
                onClick = { menu = false; onTemplate() },
            )
        }
    }
}

/** The time a post is scheduled for, under the top bar: who sends it, and ✕ to clear it. */
@Composable
internal fun ScheduleChip(
    at: Long, phoneReason: String?, onEdit: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier, canClear: Boolean = true,
) {
    val phone = phoneReason != null
    Surface(
        color = if (phone) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (phone) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.pageCard(),
    ) {
        Row(Modifier.clickable(onClick = onEdit).padding(start = Space.m, end = Space.xs, top = Space.s, bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Schedule, null, Modifier.size(24.dp))
            Spacer(Modifier.width(Space.m))
            Column(Modifier.weight(1f)) {
                Text(scheduleLabel(at), style = MaterialTheme.typography.titleSmallEmphasized)
                Text(
                    if (phone) "Sent by this phone ($phoneReason). It can be late if the phone is off or offline."
                    else "Scheduled on X. It posts even if this phone is off.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (canClear) IconButton(onClick = onClear, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Don't schedule") }
            else Spacer(Modifier.width(Space.m))
        }
    }
}

/**
 * Picking when to post: the date, then the time (a time that has already gone moves to the next
 * day's). [initial] null = an hour from now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SchedulePicker(initial: Long?, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val start = initial ?: (System.currentTimeMillis() + 60 * 60_000L)
    var step by remember { mutableIntStateOf(0) }
    val startCal = remember { Calendar.getInstance().apply { timeInMillis = start } }
    // The date picker works in UTC days.
    val utcStart = remember {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(startCal.get(Calendar.YEAR), startCal.get(Calendar.MONTH), startCal.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
    val todayUtc = remember {
        val now = Calendar.getInstance()
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = utcStart,
        selectableDates = object : SelectableDates {
            // From today up to 18 months ahead (X's limit).
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc && utcTimeMillis <= todayUtc + 540L * 24 * 3600_000
        },
    )
    val timeState = rememberTimePickerState(
        initialHour = startCal.get(Calendar.HOUR_OF_DAY), initialMinute = startCal.get(Calendar.MINUTE),
        is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current),
    )
    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = { TextButton(onClick = { step = 1 }, enabled = dateState.selectedDateMillis != null) { Text("Next") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        ) { DatePicker(dateState, title = { Text("Schedule for", Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    } else {
        TimePickerDialog(
            onDismissRequest = onDismiss,
            title = { Text("At what time?") },
            confirmButton = {
                TextButton(onClick = {
                    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dateState.selectedDateMillis ?: utcStart }
                    val at = Calendar.getInstance().apply {
                        clear()
                        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), timeState.hour, timeState.minute)
                    }.timeInMillis
                    onPick(at.coerceAtLeast(System.currentTimeMillis() + MIN_AHEAD_MS))
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { step = 0 }) { Text("Back") } },
        ) { TimePicker(timeState) }
    }
}

/** A scheduled time at least this far ahead (X refuses times that are about to pass). */
const val MIN_AHEAD_MS = 2 * 60_000L

/** Poll lengths offered in one tap; anything else through Custom. */
private val POLL_PRESETS = listOf(60 to "1 hour", 24 * 60 to "1 day", 3 * 24 * 60 to "3 days", 7 * 24 * 60 to "7 days")

/** A poll being written: its choices, how long it's open, and Remove. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PollEditor(poll: DraftPoll, onChange: (DraftPoll) -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = Space.m, end = Space.s, top = Space.s, bottom = Space.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Poll", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.weight(1f))
                IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Filled.Close, "Remove poll") }
            }
            poll.choices.forEachIndexed { i, c ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = Space.s, bottom = Space.s)) {
                    OutlinedTextField(
                        value = c,
                        onValueChange = { v -> onChange(poll.copy(choices = poll.choices.toMutableList().also { it[i] = v.replace("\n", "").take(DraftPoll.MAX_CHOICE) })) },
                        placeholder = { Text(if (i < 2) "Choice ${i + 1}" else "Choice ${i + 1} (optional)") },
                        singleLine = true,
                        supportingText = if (c.length > DraftPoll.MAX_CHOICE - 6) ({ Text("${DraftPoll.MAX_CHOICE - c.length} left") }) else null,
                        keyboardOptions = KeyboardOptions(imeAction = if (i == poll.choices.lastIndex) ImeAction.Done else ImeAction.Next),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )
                    if (i >= 2) IconButton(
                        onClick = { onChange(poll.copy(choices = poll.choices.filterIndexed { j, _ -> j != i })) },
                        shapes = IconButtonDefaults.shapes(),
                    ) { Icon(Icons.Filled.Close, "Remove choice ${i + 1}") }
                }
            }
            if (poll.choices.size < DraftPoll.MAX_CHOICES) {
                TextButton(
                    onClick = { onChange(poll.copy(choices = poll.choices + "")) },
                    contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Add a choice") }
            }
            Text(
                "Poll length", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = Space.s),
            )
            var custom by remember { mutableStateOf(false) }
            val preset = POLL_PRESETS.any { it.first == poll.minutes }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s), modifier = Modifier.padding(end = 8.dp)) {
                POLL_PRESETS.forEach { (m, label) ->
                    ToggleButton(
                        checked = poll.minutes == m && !custom, onCheckedChange = { custom = false; onChange(poll.copy(minutes = m)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(label) }
                }
                ToggleButton(
                    checked = custom || !preset, onCheckedChange = { custom = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (!preset) pollLength(poll.minutes) else "Custom") }
            }
            AnimatedVisibility(
                visible = custom,
                enter = revealIn(),
                exit = revealOut(),
            ) {
                Row(Modifier.padding(top = 8.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val d = poll.minutes / (24 * 60); val h = poll.minutes / 60 % 24; val min = poll.minutes % 60
                    fun set(days: Int, hours: Int, minutes: Int) =
                        onChange(poll.copy(minutes = (days * 24 * 60 + hours * 60 + minutes).coerceIn(DraftPoll.MIN_MINUTES, DraftPoll.MAX_MINUTES)))
                    NumberField("Days", d, 0..7, Modifier.weight(1f)) { set(it, h, min) }
                    NumberField("Hours", h, 0..23, Modifier.weight(1f)) { set(d, it, min) }
                    NumberField("Minutes", min, 0..59, Modifier.weight(1f)) { set(d, h, it) }
                }
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: Int, range: IntRange, modifier: Modifier, onValue: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            text = v.filter(Char::isDigit).take(2)
            text.toIntOrNull()?.let { onValue(it.coerceIn(range)) }
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    )
}

/** "2 days 3 hours", "45 minutes". */
fun pollLength(minutes: Int): String {
    val d = minutes / (24 * 60); val h = minutes / 60 % 24; val m = minutes % 60
    return listOfNotNull(
        d.takeIf { it > 0 }?.let { "$it day${if (it > 1) "s" else ""}" },
        h.takeIf { it > 0 }?.let { "$it hour${if (it > 1) "s" else ""}" },
        m.takeIf { it > 0 }?.let { "$it min" },
    ).joinToString(" ").ifEmpty { "0 min" }
}

/** A scheduled post's media already on X: previews when X sends them, and Remove. */
@Composable
internal fun KeptMedia(count: Int, urls: List<String>, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (urls.isNotEmpty()) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                urls.take(4).forEach { u ->
                    coil3.compose.AsyncImage(
                        model = u, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
                    )
                }
            }
        } else {
            Text(
                if (count == 1) "1 photo or video, already on X" else "$count photos or videos, already on X",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove") }
    }
}
