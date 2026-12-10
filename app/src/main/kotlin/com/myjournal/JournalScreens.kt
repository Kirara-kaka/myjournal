@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.myjournal

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@Composable
fun JournalHome(entries: List<JournalEntry>, tags: Set<String>, filter: String?, modifier: Modifier = Modifier,
                onFilter: (String?) -> Unit = {}, onReview: () -> Unit = {}, onWrite: () -> Unit = {},
                onEntry: (JournalEntry) -> Unit = {}, onSettings: () -> Unit = {},
                sharedTitle: @Composable (JournalEntry) -> Modifier = { Modifier },
                listState: LazyListState = rememberLazyListState()) {
    val motion = MaterialTheme.motionScheme
    val shown = entries.filter { filter == null || filter in it.tags }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 86.dp),
            ) {
                item {
                    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("日记", Modifier.weight(1f), style = MaterialTheme.typography.headlineLargeEmphasized)
                        FilledTonalButton(onClick = onReview) { Text("回顾") }
                        IconButton(onClick = onSettings) {
                            Icon(painterResource(R.drawable.ic_settings), contentDescription = "设置")
                        }
                    }
                }
                item {
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { JournalChip("全部", filter == null) { onFilter(null) } }
                        items(tags.sorted()) { tag -> JournalChip(tag, filter == tag) { onFilter(tag.takeUnless { filter == tag }) } }
                    }
                }
                if (shown.isEmpty()) item {
                    Text(if (filter == null) "还没有日记。" else "这个标签下还没有日记。",
                        Modifier.padding(top = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                shown.groupBy { YearMonth.from(it.date) }.forEach { (month, group) ->
                    item(key = "month-$month") {
                        Text("${month.year} 年 ${month.monthValue} 月", Modifier.animateItem(motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()).padding(top = 18.dp, bottom = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
                    }
                    items(group.size, key = { group[it].id }) { i ->
                        Box(Modifier.animateItem(motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())
                            .padding(bottom = if (i == group.lastIndex) 0.dp else ListItemDefaults.SegmentedGap)) {
                            EntryRow(group[i], i, group.size, sharedTitle(group[i])) { onEntry(group[i]) }
                        }
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = onWrite, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            ) { Text("写一篇") }
        }
    }
}

@Composable
private fun JournalChip(label: String, selected: Boolean, click: () -> Unit) {
    FilterChip(selected = selected, onClick = click, label = { Text(label) }, border = null,
        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer))
}

@Composable
private fun EntryRow(e: JournalEntry, index: Int, count: Int, titleModifier: Modifier = Modifier, click: () -> Unit) {
    SegmentedListItem(
        onClick = click,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = Modifier.fillMaxWidth(),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        trailingContent = {
            Text("${e.date.dayOfMonth} 日", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        supportingContent = {
            Column {
                val abstract = if (e.title.isBlank()) e.body.lineSequence().filter { it.isNotBlank() }.drop(1).joinToString(" ") else e.body
                if (abstract.isNotBlank()) Text(abstract, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (e.tags.isNotEmpty()) Text(e.tags.joinToString("  ") { "#$it" }, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelSmall)
            }
        },
    ) { Text(e.displayTitle, modifier = titleModifier, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun Header(title: String, back: () -> Unit, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back, modifier = Modifier.semantics { contentDescription = "返回" }) {
            Text("‹", style = MaterialTheme.typography.headlineMedium)
        }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        action()
    }
}

@Composable
fun JournalRead(entry: JournalEntry, draft: Boolean, modifier: Modifier = Modifier, onBack: () -> Unit = {},
                onEdit: () -> Unit = {}, onDelete: () -> Unit = {}, sharedTitle: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 680.dp).fillMaxWidth()) {
        Header("日记", onBack) {
            TextButton(onClick = onEdit) { Text(if (draft) "继续编辑" else "编辑") }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "更多" }) { Text("⋮") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("删除日记") }, onClick = { menu = false; onDelete() })
                }
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(entry.date.chineseDate(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (entry.tags.isNotEmpty()) Text(entry.tags.joinToString("  ") { "#$it" },
                modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary)
            if (entry.title.isNotBlank()) Text(entry.title, Modifier.padding(top = 16.dp).then(sharedTitle), style = MaterialTheme.typography.headlineSmall)
            Text(entry.body, Modifier.padding(top = 12.dp, bottom = 24.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun JournalEditor(
    entry: JournalEntry, tagNames: Set<String>, modifier: Modifier = Modifier,
    onBack: () -> Unit = {}, onChange: (JournalEntry) -> Unit = {}, onSave: () -> Unit = {},
    onNewTag: (String) -> Unit = {}, onReplaceTag: (String, String?) -> Unit = { _, _ -> },
) {
    var showTags by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 680.dp).fillMaxWidth()) {
        Header("编辑日记", onBack) {
            Button(onClick = onSave, enabled = !entry.isBlank, modifier = Modifier.padding(end = 8.dp)) { Text("保存") }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            TextButton(onClick = { showDate = true }, contentPadding = PaddingValues(0.dp)) { Text(entry.date.chineseDate()) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                entry.tags.forEach { tag -> JournalChip("#$tag", true) { showTags = true } }
                JournalChip("＋ 标签", false) { showTags = true }
            }
            JournalField(entry.title, "标题（可选）", MaterialTheme.typography.headlineSmall,
                singleLine = true, modifier = Modifier.padding(top = 14.dp), onEdit = { onChange(entry.copy(title = it)) })
            JournalField(entry.body, "今天，想记下什么？", MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 14.dp, bottom = 24.dp).heightIn(min = 130.dp),
                onEdit = { onChange(entry.copy(body = it)) })
        }
    }
    if (showDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = entry.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 1900..LocalDate.now().year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() <= LocalDate.now()
            })
        DatePickerDialog(onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { millis ->
                        onChange(entry.copy(date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()))
                    }
                    showDate = false
                }) { Text("确定") }
            }, dismissButton = { TextButton(onClick = { showDate = false }) { Text("取消") } }) {
            DatePicker(picker)
        }
    }
    if (showTags) TagSheet(tagNames, entry.tags, { showTags = false }, onNewTag, onReplaceTag) {
        onChange(entry.copy(tags = it))
    }
}

@Composable
private fun JournalField(value: String, label: String, style: androidx.compose.ui.text.TextStyle,
                         modifier: Modifier = Modifier, singleLine: Boolean = false, onEdit: (String) -> Unit) {
    val color = MaterialTheme.colorScheme
    BasicTextField(value = value, onValueChange = onEdit,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        singleLine = singleLine, textStyle = style.copy(color = color.onSurface), cursorBrush = SolidColor(color.primary),
        decorationBox = { content ->
            Box(Modifier.fillMaxWidth()) {
                if (value.isEmpty()) Text(label, style = style, color = color.onSurfaceVariant)
                content()
            }
        })
}

@Composable
private fun TagSheet(all: Set<String>, selected: Set<String>, dismiss: () -> Unit, create: (String) -> Unit,
                     replace: (String, String?) -> Unit, choose: (Set<String>) -> Unit) {
    var manage by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var renameFrom by remember { mutableStateOf<String?>(null) }
    var renameTo by remember { mutableStateOf("") }
    var delete by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (manage) "管理标签" else "选择标签", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { manage = !manage }) { Text(if (manage) "返回选择" else "管理") }
            }
            if (!manage) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    all.sorted().forEach { name ->
                        JournalChip(name, name in selected) { choose(if (name in selected) selected - name else selected + name) }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextField(name, { name = it }, Modifier.weight(1f), singleLine = true, label = { Text("新建标签") })
                    TextButton(enabled = name.trim().isNotEmpty() && name.trim() !in all,
                        onClick = { val tag = name.trim(); create(tag); choose(selected + tag); name = "" }) { Text("添加") }
                }
                TextButton(onClick = dismiss) { Text("完成") }
            } else {
                all.sorted().forEach { tag ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(tag, Modifier.weight(1f))
                        TextButton(onClick = { renameFrom = tag; renameTo = tag }) { Text("重命名") }
                        TextButton(onClick = { delete = tag }) { Text("删除") }
                    }
                }
            }
        }
        renameFrom?.let { before ->
            AlertDialog(onDismissRequest = { renameFrom = null }, title = { Text("重命名标签") },
                text = { TextField(renameTo, { renameTo = it }, singleLine = true) },
                confirmButton = { TextButton(enabled = renameTo.trim().isNotEmpty() && renameTo.trim() !in all,
                    onClick = { replace(before, renameTo.trim()); renameFrom = null }) { Text("保存") } },
                dismissButton = { TextButton(onClick = { renameFrom = null }) { Text("取消") } })
        }
        delete?.let { tag ->
            AlertDialog(onDismissRequest = { delete = null }, title = { Text("删除标签「$tag」？") },
                text = { Text("仅移除标签，不删除日记。") },
                confirmButton = { TextButton(onClick = { replace(tag, null); delete = null }) { Text("删除") } },
                dismissButton = { TextButton(onClick = { delete = null }) { Text("取消") } })
        }
    }
}

@Composable
fun JournalReview(entries: List<JournalEntry>, month: YearMonth, selected: LocalDate, modifier: Modifier = Modifier,
                  onBack: () -> Unit = {}, onMonth: (YearMonth) -> Unit = {}, onSelect: (LocalDate) -> Unit = {},
                  onEntry: (JournalEntry) -> Unit = {}) {
    val motion = MaterialTheme.motionScheme
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val (monthIn, monthOut) = with(LocalDensity.current) { 14.dp.roundToPx() to 10.dp.roundToPx() }
    val marked = remember(entries) { entries.map { it.date }.toSet() }
    Column(modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 584.dp).fillMaxWidth()) {
        Header("回顾", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${month.year} 年 ${month.monthValue} 月", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = { onMonth(month.minusMonths(1)) }, modifier = Modifier.semantics { contentDescription = "上个月" }) { Text("‹") }
                    IconButton(onClick = { onMonth(month.plusMonths(1)) }, modifier = Modifier.semantics { contentDescription = "下个月" }) { Text("›") }
                }
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(8.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            "一二三四五六日".forEach { d -> Box(Modifier.weight(1f).height(24.dp), contentAlignment = Alignment.Center) {
                                Text(d.toString(), style = MaterialTheme.typography.labelSmall)
                            } }
                        }
                        AnimatedContent(
                            targetState = month,
                            label = "calendar month",
                            transitionSpec = {
                                val sign = (if (targetState > initialState) 1 else -1) * direction
                                ((slideInHorizontally(motion.defaultSpatialSpec()) { sign * monthIn } +
                                    fadeIn(motion.defaultEffectsSpec())) togetherWith
                                    (slideOutHorizontally(motion.fastSpatialSpec()) { -sign * monthOut } +
                                        fadeOut(motion.fastEffectsSpec()))).using(SizeTransform { _, _ -> motion.defaultSpatialSpec() })
                            },
                        ) { gridMonth ->
                            Column(Modifier.fillMaxWidth()) {
                                val offset = gridMonth.atDay(1).dayOfWeek.value - 1
                                val weeks = (offset + gridMonth.lengthOfMonth() + 6) / 7
                                repeat(weeks) { week ->
                                    Row(Modifier.fillMaxWidth()) {
                                        repeat(7) { weekday ->
                                            val day = 7 * week + weekday - offset + 1
                                            Box(Modifier.weight(1f).heightIn(min = 42.dp), contentAlignment = Alignment.Center) {
                                                if (day in 1..gridMonth.lengthOfMonth()) {
                                                    val date = gridMonth.atDay(day)
                                                    val active = selected == date
                                                    val colors = MaterialTheme.colorScheme
                                                    val fill by animateColorAsState(
                                                        if (active) colors.primary else colors.primary.copy(alpha = 0f),
                                                        motion.fastEffectsSpec(), label = "date fill")
                                                    val ink by animateColorAsState(
                                                        if (active) colors.onPrimary else colors.onSurface,
                                                        motion.fastEffectsSpec(), label = "date ink")
                                                    IconButton(
                                                        onClick = { if (gridMonth == month) onSelect(date) },
                                                        modifier = Modifier.sizeIn(minWidth = 42.dp, minHeight = 42.dp)
                                                            .background(fill, CircleShape).semantics {
                                                                this.selected = active
                                                                contentDescription = date.chineseDate() + if (date in marked) "，有日记" else ""
                                                            },
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(day.toString(), color = ink)
                                                            if (date in marked) Box(Modifier.align(Alignment.BottomCenter).offset(y = 4.dp)
                                                                .size(3.dp).background(ink, CircleShape))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(selected.chineseDate(), Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            }
            val selectedEntries = entries.filter { it.date == selected }
            if (selectedEntries.isEmpty()) item { Text("这一天没有日记。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(selectedEntries.size, key = { selectedEntries[it].id }) { i ->
                Box(Modifier.animateItem(motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())
                    .padding(bottom = ListItemDefaults.SegmentedGap)) {
                    EntryRow(selectedEntries[i], i, selectedEntries.size) { onEntry(selectedEntries[i]) }
                }
            }
        }
    }
}

private fun LocalDate.chineseDate() = "${monthValue} 月 ${dayOfMonth} 日"
