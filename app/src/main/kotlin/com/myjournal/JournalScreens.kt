@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.myjournal

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

internal fun homeEntryContainer(colors: ColorScheme): Color =
    lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.25f)

internal fun homeEntryInk(fill: Color, preferred: Color, fallback: Color): Color {
    val background = fill.luminance()
    fun readable(ink: Color): Boolean {
        val text = ink.luminance()
        return (maxOf(background, text) + .05f) / (minOf(background, text) + .05f) >= 4.5f
    }
    return when {
        readable(preferred) -> preferred
        readable(fallback) -> fallback
        else -> highContrastInk(fill)
    }
}

@Composable
fun JournalHome(entries: List<JournalEntry>, tags: Set<String>, filter: String?, modifier: Modifier = Modifier,
                onFilter: (String?) -> Unit = {}, onReview: () -> Unit = {}, onWrite: () -> Unit = {},
                onEntry: (JournalEntry) -> Unit = {}, onSettings: () -> Unit = {},
                sharedTitle: @Composable (JournalEntry) -> Modifier = { Modifier },
                listState: LazyListState = rememberLazyListState(), tagColors: Map<String, JournalTagColor> = emptyMap()) {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val cardFill = homeEntryContainer(colors)
    val titleInk = homeEntryInk(cardFill, colors.onSurface, colors.onSurface)
    val supportingInk = homeEntryInk(cardFill, colors.onSurfaceVariant, titleInk)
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
                        item { HomeFilterChip("全部", filter == null, all = true) { onFilter(null) } }
                        items(tags.sorted()) { tag ->
                            HomeFilterChip(tag, filter == tag, tagColors[tag]) { onFilter(tag.takeUnless { filter == tag }) }
                        }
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
                            EntryRow(group[i], i, group.size, tagColors, sharedTitle(group[i]),
                                containerColor = cardFill, contentColor = titleInk, supportingColor = supportingInk, textTags = true) {
                                onEntry(group[i])
                            }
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
private fun HomeFilterChip(
    label: String, selected: Boolean, tagColor: JournalTagColor? = null,
    all: Boolean = false, onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalJournalDark.current
    val (idle, active) = homeFilterTones(colors, tagColor, dark, all)
    FilterChip(
        selected = selected, onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier.widthIn(max = 220.dp), border = null,
        leadingIcon = when {
            selected -> ({ TagCheck(Modifier.size(16.dp), active.ink) })
            tagColor != null -> ({
                Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(7.dp).background(readableTagInk(tagColor.accent(dark), idle.fill, 3f), CircleShape))
                }
            })
            else -> null
        },
        colors = FilterChipDefaults.filterChipColors(containerColor = idle.fill, labelColor = idle.ink,
            selectedContainerColor = active.fill, selectedLabelColor = active.ink,
            selectedLeadingIconColor = active.ink),
    )
}

@Composable
private fun JournalChip(label: String, selected: Boolean, tagColor: JournalTagColor? = null,
                        showCheck: Boolean = true, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalJournalDark.current
    val tone = tagColor?.tone(dark)
    val fill = tone?.fill ?: colors.surfaceContainer
    val ink = tone?.ink ?: colors.onSurfaceVariant
    FilterChip(selected = selected, onClick = click, label = {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }, modifier = Modifier.widthIn(max = 220.dp), border = null,
        leadingIcon = if (selected && showCheck) ({ TagCheck(Modifier.size(16.dp)) }) else null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = fill,
            labelColor = ink,
            selectedContainerColor = fill,
            selectedLabelColor = ink,
            selectedLeadingIconColor = ink,
        ))
}

@Composable
private fun TagCheck(modifier: Modifier = Modifier, ink: Color = LocalContentColor.current) {
    Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = modifier, tint = ink)
}

@Composable
private fun TagBadge(label: String, tagColor: JournalTagColor?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tone = tagColor?.tone(LocalJournalDark.current)
    Text(label,
        modifier = modifier.widthIn(max = 220.dp)
            .background(tone?.fill ?: colors.surfaceVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = tone?.ink ?: colors.onSurfaceVariant, maxLines = 1,
        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun EntryRow(e: JournalEntry, index: Int, count: Int, tagColors: Map<String, JournalTagColor>,
                     titleModifier: Modifier = Modifier,
                     containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
                     contentColor: Color = Color.Unspecified,
                     supportingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant, textTags: Boolean = false, click: () -> Unit) {
    val excerpt = remember(e.title, e.body) {
        if (e.title.isBlank()) e.body.lineSequence().filter { it.isNotBlank() }.drop(1).joinToString(" ") else e.body
    }
    val hasExcerpt = excerpt.isNotBlank()
    val hasTags = e.tags.isNotEmpty()
    val tagsInline = hasExcerpt && hasTags && LocalDensity.current.fontScale <= 1.25f &&
        e.tags.size <= 2 && e.tags.all { it.length <= 8 }
    SegmentedListItem(
        onClick = click,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = Modifier.fillMaxWidth(),
        colors = ListItemDefaults.segmentedColors(containerColor = containerColor, contentColor = contentColor),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    Text(e.displayTitle, modifier = titleModifier,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${e.date.dayOfMonth} 日", Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelMedium, color = supportingColor,
                    maxLines = 1, softWrap = false)
            }
            if (tagsInline) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom) {
                    EntryExcerpt(excerpt, supportingColor, Modifier.weight(1f))
                    EntryTags(e.tags, tagColors, Modifier.widthIn(max = 144.dp), textTags, containerColor, supportingColor)
                }
            } else {
                if (hasExcerpt) EntryExcerpt(excerpt, supportingColor)
                if (hasTags) EntryTags(e.tags, tagColors, Modifier.fillMaxWidth(), textTags, containerColor, supportingColor)
            }
        }
    }
}

@Composable
private fun EntryExcerpt(excerpt: String, color: Color, modifier: Modifier = Modifier) {
    Text(excerpt, modifier, maxLines = 2, overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun EntryTags(
    tags: Set<String>, tagColors: Map<String, JournalTagColor>, modifier: Modifier = Modifier,
    textOnly: Boolean = false,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    neutral: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(if (textOnly) 10.dp else 6.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (textOnly) {
            val dark = LocalJournalDark.current
            tags.forEach { tag ->
                val color = tagColors[tag]?.accent(dark)?.let { readableTagInk(it, background) } ?: neutral
                Text(tag, Modifier.widthIn(max = 220.dp), color = color,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium))
            }
        } else tags.forEach { TagBadge(it, tagColors[it]) }
    }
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
                onEdit: () -> Unit = {}, onDelete: () -> Unit = {}, sharedTitle: Modifier = Modifier,
                tagColors: Map<String, JournalTagColor> = emptyMap()) {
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
            if (entry.tags.isNotEmpty()) FlowRow(
                Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) { entry.tags.forEach { TagBadge(it, tagColors[it]) } }
            if (entry.title.isNotBlank()) Text(entry.title, Modifier.padding(top = 16.dp).then(sharedTitle), style = MaterialTheme.typography.headlineSmall)
            Text(entry.body, Modifier.padding(top = 12.dp, bottom = 24.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun JournalEditor(
    entry: JournalEntry, tagNames: Set<String>, modifier: Modifier = Modifier,
    onBack: () -> Unit = {}, onChange: (JournalEntry) -> Unit = {}, onSave: () -> Unit = {},
    onNewTag: (String, JournalTagColor?) -> Unit = { _, _ -> },
    onReplaceTag: (String, String?, JournalTagColor?) -> Unit = { _, _, _ -> },
    tagColors: Map<String, JournalTagColor> = emptyMap(),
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
                entry.tags.forEach { tag -> JournalChip(tag, false, tagColors[tag], showCheck = false) { showTags = true } }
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
    if (showTags) TagSheet(tagNames, entry.tags, tagColors, { showTags = false }, onNewTag, onReplaceTag) {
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
private fun TagSheet(all: Set<String>, selected: Set<String>, tagColors: Map<String, JournalTagColor>,
                     dismiss: () -> Unit, create: (String, JournalTagColor?) -> Unit,
                     replace: (String, String?, JournalTagColor?) -> Unit, choose: (Set<String>) -> Unit) {
    var manage by remember { mutableStateOf(false) }
    // Empty name means a new tag; null means the user is on the chooser/manager.
    var editing by remember { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf<String?>(null) }
    val before = editing
    ModalBottomSheet(onDismissRequest = dismiss) {
        key(before) {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(18.dp)) {
                if (before != null) {
                    TagEditorForm(before, all, tagColors[before], onCancel = { editing = null }) { name, color ->
                        if (before.isEmpty()) create(name, color) else replace(before, name, color)
                        editing = null
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (manage) "管理标签" else "选择标签", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { manage = !manage }) { Text(if (manage) "返回选择" else "管理") }
                    }
                    if (!manage) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            all.sorted().forEach { name ->
                                JournalChip(name, name in selected, tagColors[name]) {
                                    choose(if (name in selected) selected - name else selected + name)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { editing = "" }) { Text("＋ 新建标签") }
                            TextButton(onClick = dismiss) { Text("完成") }
                        }
                    } else {
                        all.sorted().forEach { tag ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { TagBadge(tag, tagColors[tag]) }
                                TextButton(onClick = { editing = tag }) { Text("编辑") }
                                TextButton(onClick = { delete = tag }) { Text("删除") }
                            }
                        }
                    }
                }
            }
        }
        delete?.let { tag ->
            AlertDialog(onDismissRequest = { delete = null }, title = { Text("删除标签「$tag」？") },
                text = { Text("仅移除标签，不删除日记。") },
                confirmButton = { TextButton(onClick = { replace(tag, null, null); delete = null }) { Text("删除") } },
                dismissButton = { TextButton(onClick = { delete = null }) { Text("取消") } })
        }
    }
}

@Composable
internal fun TagEditorForm(initialName: String, all: Set<String>, initialColor: JournalTagColor?,
                           onCancel: () -> Unit = {}, onSave: (String, JournalTagColor?) -> Unit = { _, _ -> }) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var color by remember(initialColor) { mutableStateOf(initialColor) }
    val normalized = name.trim()
    val duplicate = normalized != initialName && normalized in all
    val scheme = MaterialTheme.colorScheme
    val dark = LocalJournalDark.current
    Text(if (initialName.isEmpty()) "新建标签" else "编辑标签", style = MaterialTheme.typography.titleLarge)
    TextField(name, { name = it }, Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true,
        isError = duplicate, label = { Text("标签名称") },
        supportingText = if (duplicate) ({ Text("已存在同名标签") }) else null)
    Text("标签颜色", Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.labelLarge)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        (listOf<JournalTagColor?>(null) + JournalTagColor.entries).chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { option ->
                    val active = color == option
                    val swatch = option?.accent(dark) ?: scheme.surfaceContainerHighest
                    val nameLabel = option?.label ?: "默认"
                    Surface(
                        color = if (active) option?.swatchBackdrop(dark) ?: scheme.secondaryContainer else Color.Transparent,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            .selectable(selected = active, role = Role.RadioButton, onClick = { color = option }),
                    ) {
                        Column(Modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                            Box(Modifier.size(24.dp).background(swatch, CircleShape), contentAlignment = Alignment.Center) {
                                if (active) TagCheck(Modifier.size(15.dp),
                                    if (option == null) scheme.onSurfaceVariant else highContrastInk(swatch))
                            }
                            Text(nameLabel, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onCancel) { Text("取消") }
        Button(enabled = normalized.isNotEmpty() && !duplicate, onClick = { onSave(normalized, color) }) {
            Text(if (initialName.isEmpty()) "添加标签" else "保存标签")
        }
    }
}

@Composable
fun JournalReview(entries: List<JournalEntry>, month: YearMonth, selected: LocalDate, modifier: Modifier = Modifier,
                  onBack: () -> Unit = {}, onMonth: (YearMonth) -> Unit = {}, onSelect: (LocalDate) -> Unit = {},
                  onEntry: (JournalEntry) -> Unit = {}, tagColors: Map<String, JournalTagColor> = emptyMap()) {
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
                    EntryRow(selectedEntries[i], i, selectedEntries.size, tagColors) { onEntry(selectedEntries[i]) }
                }
            }
        }
    }
}

private fun LocalDate.chineseDate() = "${monthValue} 月 ${dayOfMonth} 日"
