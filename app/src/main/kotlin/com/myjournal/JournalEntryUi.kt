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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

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

@Composable
internal fun EntryDateSheet(date: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    var selection by rememberSaveable(date) { mutableStateOf(date.toEpochDay()) }
    val selectedDay = LocalDate.ofEpochDay(selection)
    var shownMonth by rememberSaveable(date) { mutableStateOf(YearMonth.from(date).toString()) }
    val month = YearMonth.parse(shownMonth)
    ModalBottomSheet(onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        EntryDatePanel(month, selectedDay, today,
            onMonth = { shownMonth = it.toString() }, onSelect = { selection = it.toEpochDay() },
            onDismiss = onDismiss, onConfirm = { onConfirm(selectedDay) })
    }
}

@Composable
internal fun EntryDatePanel(month: YearMonth, selectedDay: LocalDate, today: LocalDate,
    onMonth: (YearMonth) -> Unit = {}, onSelect: (LocalDate) -> Unit = {},
    onDismiss: () -> Unit = {}, onConfirm: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())
        .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
        Text("选择日期", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${month.year} 年 ${month.monthValue} 月", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { onMonth(month.minusMonths(1)) }, enabled = month.year > 1900 || month.monthValue > 1) {
                Icon(painterResource(R.drawable.ic_back), "上个月", Modifier.size(20.dp))
            }
            IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = month < YearMonth.from(today)) {
                Icon(painterResource(R.drawable.ic_forward), "下个月", Modifier.size(20.dp))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            "一二三四五六日".forEach { day ->
                Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.Center) {
                    Text(day.toString(), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        val weeks = (offset + month.lengthOfMonth() + 6) / 7
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val number = 7 * week + weekday - offset + 1
                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                        if (number in 1..month.lengthOfMonth()) {
                            val day = month.atDay(number)
                            val active = day == selectedDay
                            val enabled = day <= today
                            IconButton(onClick = { onSelect(day) }, enabled = enabled,
                                modifier = Modifier.fillMaxSize().semantics {
                                    selected = active
                                    contentDescription = "${day.year} 年 ${day.monthValue} 月 ${day.dayOfMonth} 日" +
                                        if (day == today) "，今天" else ""
                                }) {
                                Surface(
                                    color = if (active) colors.primary else androidx.compose.ui.graphics.Color.Transparent,
                                    contentColor = when {
                                        active -> colors.onPrimary
                                        !enabled -> colors.onSurface.copy(alpha = .38f)
                                        else -> colors.onSurface
                                    },
                                    border = if (day == today && !active) androidx.compose.foundation.BorderStroke(1.dp, colors.primary) else null,
                                    shape = CircleShape,
                                ) {
                                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        Text(number.toString(), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("取消") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onConfirm, enabled = selectedDay <= today) { Text("确定") }
        }
    }
}
