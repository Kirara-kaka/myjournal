@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.myjournal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun EntryHeader(back: () -> Unit, action: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back) { Icon(painterResource(R.drawable.ic_back), "返回") }
        Spacer(Modifier.weight(1f))
        action()
    }
}

@Composable
internal fun entryTitleStyle() = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)

@Composable
internal fun EntryBodyDivider() {
    HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun EntryMetadata(date: LocalDate, tags: Set<String>, colors: Map<String, JournalTagColor>,
                           modifier: Modifier = Modifier, onDate: (() -> Unit)? = null, onTags: () -> Unit) {
    val editing = onDate != null
    val names = tags.toList()
    SubcomposeLayout(modifier.fillMaxWidth()) { limits ->
        val width = limits.maxWidth
        val gap = 6.dp.roundToPx()
        val slots = limits.copy(minWidth = 0, minHeight = 0)
        val dateBox = subcompose("date") { EntryDateBadge(date, onDate) }.single()
            .measure(slots.copy(maxWidth = (width * .52f).toInt()))
        val available = (width - dateBox.width).coerceAtLeast(0)
        val pills = names.mapIndexed { index, name ->
            subcompose(index) { EntryTagPill(name, colors[name]) }.single().measure(slots)
        }
        val plan = entryTagPlan(available, gap, pills.map { it.width }, editing) { hidden ->
            subcompose("overflow-$hidden") { EntryTagButton(hidden, editing, onTags) }.single()
                .measure(slots.copy(maxWidth = (available - gap).coerceAtLeast(0)))
        }
        val shown = listOf(dateBox) + pills.take(plan.first) + listOfNotNull(plan.second)
        val height = maxOf(limits.minHeight, shown.maxOf { it.height })
        layout(width, height) {
            var x = 0
            shown.forEach { item ->
                item.placeRelative(x, (height - item.height) / 2)
                x += item.width + gap
            }
        }
    }
}

private fun entryTagPlan(
    available: Int, gap: Int, widths: List<Int>, editing: Boolean,
    control: (Int) -> androidx.compose.ui.layout.Placeable,
) = fitEntryTags(available, gap, widths, editing) { count ->
    control(count).let { it.width to it }
}

@Composable
private fun EntryDateBadge(date: LocalDate, change: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val contents: @Composable () -> Unit = {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(17.dp))
            Text("${date.monthValue} 月 ${date.dayOfMonth} 日", Modifier.weight(1f, fill = false),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium)
            if (change != null) Icon(painterResource(R.drawable.ic_down), null, Modifier.size(14.dp))
        }
    }
    if (change == null) Surface(shape = CircleShape, color = colors.surfaceContainerHigh,
        contentColor = colors.onSurfaceVariant, content = contents)
    else Surface(onClick = change, shape = CircleShape, color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer, content = contents)
}

@Composable
private fun EntryTagPill(name: String, color: JournalTagColor?) {
    val tone = color?.tone(LocalJournalDark.current)
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.small, color = tone?.fill ?: colors.surfaceVariant,
        contentColor = tone?.ink ?: colors.onSurfaceVariant) {
        Box(Modifier.heightIn(min = 34.dp).widthIn(max = 190.dp).padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center) {
            Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EntryTagButton(hidden: Int, editing: Boolean, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, shape = MaterialTheme.shapes.small,
        color = colors.surfaceContainerHigh, contentColor = colors.primary,
        modifier = Modifier.semantics {
            contentDescription = when {
                !editing -> "查看全部标签，另有 $hidden 个标签"
                hidden > 0 -> "选择标签，另有 $hidden 个标签"
                else -> "选择标签"
            }
        }) {
        Row(Modifier.heightIn(min = 36.dp).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_tag), null, Modifier.size(18.dp))
            if (hidden > 0) Text("+$hidden", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun EntryReadTags(tags: Set<String>, colors: Map<String, JournalTagColor>, dismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Text("标签", style = MaterialTheme.typography.titleLarge)
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { EntryTagPill(it, colors[it]) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = dismiss) { Text("完成") }
            }
        }
    }
}

// DatePicker encodes a calendar day at UTC midnight, independent of the editor's local timezone.
internal fun LocalDate.toEntryPickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun entryPickerSelection(utcMillis: Long?, today: LocalDate): LocalDate? =
    utcMillis?.let { Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate() }
        ?.takeIf { it <= today }

@Composable
internal fun EntryDateSheet(date: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!closing) onDismiss() },
        sheetState = sheetState,
        sheetGesturesEnabled = !closing,
    ) {
        // Native modalWindowInsets accounts for the IME opened inside this sheet.
        val keyboard = LocalSoftwareKeyboardController.current
        fun close(selection: LocalDate? = null) {
            if (closing) return
            closing = true
            keyboard?.hide()
            scope.launch {
                try {
                    sheetState.hide()
                    if (selection == null) onDismiss() else onConfirm(selection)
                } finally {
                    closing = false
                }
            }
        }

        EntryDatePanel(
            date = date,
            today = today,
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            onDismiss = { close() },
            onConfirm = { close(it) },
        )
    }
}

@Composable
internal fun EntryDatePanel(
    date: LocalDate,
    today: LocalDate,
    modifier: Modifier = Modifier,
    initialMode: DisplayMode = DisplayMode.Picker,
    onDismiss: () -> Unit = {},
    onConfirm: (LocalDate) -> Unit = {},
) {
    val cutoffMillis = remember(today) { today.toEntryPickerMillis() }
    val selectable = remember(today, cutoffMillis) {
        object : SelectableDates {
            override fun isSelectableYear(year: Int) = year <= today.year
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= cutoffMillis
        }
    }
    // Preserve the display of old imported entries; a legacy future date is not a valid
    // new selection. Simply opening and dismissing the picker never changes the draft.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.takeIf { it <= today }?.toEntryPickerMillis(),
        initialDisplayedMonthMillis = minOf(date, today).withDayOfMonth(1).toEntryPickerMillis(),
        initialDisplayMode = initialMode,
        yearRange = minOf(1900, date.year, today.year)..today.year,
        selectableDates = selectable,
    )
    val selectedDay = entryPickerSelection(state.selectedDateMillis, today)

    Column(modifier.fillMaxWidth()) {
        // The native calendar reserves seven 48dp cells plus 24dp side padding.
        // Keep all dates visible on compact windows without scaling type or changing the picker.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val dayCell = ((maxWidth - 26.dp) / 7).coerceIn(40.dp, 48.dp)
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides dayCell) {
                DatePicker(
                    state = state,
                    modifier = Modifier.fillMaxWidth(),
                    title = null,
                    headline = {
                        Text(
                            "选择日期",
                            modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    showModeToggle = true,
                    colors = DatePickerDefaults.colors(containerColor = BottomSheetDefaults.ContainerColor),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            TextButton(onClick = onDismiss) { Text("取消") }
            Button(onClick = { selectedDay?.let(onConfirm) }, enabled = selectedDay != null) {
                Text("确定")
            }
        }
    }
}
