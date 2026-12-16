@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
package com.myjournal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import java.time.LocalDate

internal fun homeEntryContainer(colors: ColorScheme): Color = colors.surfaceContainerHigh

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

private fun homeTagTone(colors: ColorScheme) = TagTone(colors.secondaryContainer, colors.onSecondaryContainer)

@Composable
fun JournalHome(entries: List<JournalEntry>, tags: Set<String>, filter: String?, modifier: Modifier = Modifier,
                onFilter: (String?) -> Unit = {},
                onEntry: (JournalEntry) -> Unit = {},
                sharedTitle: @Composable (JournalEntry) -> Modifier = { Modifier },
                listState: LazyListState = rememberLazyListState(),
                today: LocalDate = LocalDate.now()) {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val cardFill = homeEntryContainer(colors)
    val filterSelectedTone = homeTagTone(colors)
    val months = remember(entries, filter) { homeDates(entries, filter) }
    val allDays = remember(entries) { entries.groupBy(JournalEntry::date) }
    val scale = LocalDensity.current.fontScale
    val badge = (56f + (scale - 1f).coerceIn(0f, 1f) * 18f).dp
    val railWidth = badge + 8.dp
    val dateFont = (28f * (1.35f / scale).coerceAtMost(1f)).sp
    val firstRowMinHeight = badge + (18f * scale.coerceAtLeast(1f)).dp + 12.dp
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            ) {
                item {
                    val options = listOf<String?>(null) + tags.sorted()
                    LazyRow(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    ) {
                        items(options.size) { index ->
                            val tag = options[index]
                            val checked = tag == filter
                            ToggleButton(
                                checked = checked,
                                onCheckedChange = { onFilter(if (checked) null else tag) },
                                shapes = when {
                                    options.size == 1 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
                                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                colors = ToggleButtonDefaults.colors(
                                    containerColor = colors.surfaceContainerHigh,
                                    contentColor = colors.onSurfaceVariant,
                                    checkedContainerColor = filterSelectedTone.fill,
                                    checkedContentColor = filterSelectedTone.ink,
                                ),
                                contentPadding = PaddingValues(horizontal = 17.dp, vertical = 6.dp),
                                modifier = Modifier.widthIn(max = 220.dp).semantics { role = Role.RadioButton },
                            ) {
                                if (checked) {
                                    TagCheck(Modifier.size(ToggleButtonDefaults.IconSize))
                                    Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
                                }
                                Text(tag ?: "全部", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (months.isEmpty()) item {
                    Text(if (filter == null) "还没有日记。" else "这个标签下还没有日记。",
                        Modifier.padding(top = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                months.forEach { (month, dates) ->
                    item(key = "month-$month") {
                        Row(Modifier.fillMaxWidth().animateItem(motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec())
                            .padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${month.year} 年 ${month.monthValue} 月", Modifier.weight(1f).semantics { heading() },
                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.width(10.dp))
                            Text("${dates.values.sumOf { it.size }} 篇日记", color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    dates.forEach { (date, group) ->
                        // The badge and rail belong to the date, never to its current first card.
                        item(key = date.toEpochDay(), contentType = "journal-day") {
                            JournalHomeDay(
                                date = date,
                                isToday = date == today,
                                entries = allDays.getValue(date),
                                visible = group,
                                badgeSize = badge,
                                railWidth = railWidth,
                                dateFont = dateFont,
                                firstMinHeight = firstRowMinHeight,
                                fill = cardFill,
                                sharedTitle = sharedTitle,
                                onEntry = onEntry,
                                modifier = Modifier.animateItem(
                                    motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec(),
                                ),
                            )
                        }
                    }
                }
            }

        }
    }
}

@Composable
private fun JournalChip(label: String, selected: Boolean, tagColor: JournalTagColor? = null,
                        showCheck: Boolean = true, selectedTone: TagTone? = null, click: () -> Unit) {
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
            selectedContainerColor = selectedTone?.fill ?: fill,
            selectedLabelColor = selectedTone?.ink ?: ink,
            selectedLeadingIconColor = selectedTone?.ink ?: ink,
        ))
}

@Composable
private fun TagCheck(modifier: Modifier = Modifier, ink: Color = LocalContentColor.current) {
    Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = modifier, tint = ink)
}

@Composable
private fun TagBadge(label: String, tagColor: JournalTagColor?, modifier: Modifier = Modifier,
                     overrideTone: TagTone? = null) {
    val colors = MaterialTheme.colorScheme
    val tone = overrideTone ?: tagColor?.tone(LocalJournalDark.current)
    Text(label,
        modifier = modifier.widthIn(max = 220.dp)
            .background(tone?.fill ?: colors.surfaceVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = tone?.ink ?: colors.onSurfaceVariant, maxLines = 1,
        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
}

@Composable
internal fun JournalInlineEntry(
    entry: JournalEntry, modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier, fill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val c = MaterialTheme.colorScheme
    val titleInk = homeEntryInk(fill, c.onSurface, c.onSurface)
    val excerpt = remember(entry.title, entry.body) {
        if (entry.title.isBlank()) entry.body.lineSequence().filter { it.isNotBlank() }.drop(1).joinToString(" ") else entry.body
    }
    var showAll by remember(entry.id) { mutableStateOf(false) }
    val tags = entry.tags.toList()
    val tone = homeTagTone(c)
    val tagFill = tone.fill
    val tagInk = homeEntryInk(tagFill, tone.ink, c.onSurface)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SubcomposeLayout(Modifier.fillMaxWidth()) { constraints ->
            val total = constraints.maxWidth
            val budget = (total * .40f).roundToInt().coerceAtLeast(1)
            val gap = 4.dp.roundToPx()
            val divider = 8.dp.roundToPx()
            val widths = Constraints(maxWidth = total)
            val tagPlaces = tags.mapIndexed { index, tag ->
                subcompose("chip-$index") { InlineTagBadge(tag, tagFill, tagInk) }.single().measure(widths)
            }
            val (count, more) = if (total > 0) {
                fitEntryTags(budget, gap, tagPlaces.map { it.width }, false) { hidden ->
                    val badge = subcompose("more-$hidden") {
                        InlineTagBadge("+$hidden", tagFill, tagInk,
                            Modifier.clickable(role = Role.Button) { showAll = true }.semantics { contentDescription = "查看全部标签，另有 $hidden 个" })
                    }.single().measure(Constraints(maxWidth = budget))
                    badge.width to badge
                }
            } else (0 to null)
            val rowTags = tagPlaces.take(count) + listOfNotNull(more)
            val tagsWidth = rowTags.sumOf { it.width } + gap * (rowTags.size - 1).coerceAtLeast(0)
            val title = subcompose("title") {
                Text(
                    entry.displayTitle, modifier = titleModifier, color = titleInk,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Medium),
                    overflow = TextOverflow.Ellipsis, maxLines = 1,
                )
            }.single().measure(Constraints(maxWidth = (total - tagsWidth - if (rowTags.isNotEmpty()) divider else 0).coerceAtLeast(0)))
            val h = maxOf(title.height, rowTags.maxOfOrNull { it.height } ?: 0)
            layout(total, h) {
                title.placeRelative(0, (h - title.height) / 2)
                var x = total - tagsWidth
                rowTags.forEach {
                    it.placeRelative(x, (h - it.height) / 2)
                    x += it.width + gap
                }
            }
        }
        if (excerpt.isNotBlank()) Text(excerpt, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium, color = homeEntryInk(fill, c.onSurfaceVariant, titleInk))
    }
    if (showAll) EntryReadTags(entry.tags, emptyMap()) { showAll = false }
}

@Composable
private fun InlineTagBadge(text: String, fill: Color, ink: Color, modifier: Modifier = Modifier) {
    Text(text, modifier.background(fill, MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 3.dp),
        color = ink, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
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
    var showTags by remember(entry.id) { mutableStateOf(false) }
    Column(modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 680.dp).fillMaxWidth()) {
        EntryHeader(onBack) {
            IconButton(onClick = onDelete) { Icon(painterResource(R.drawable.ic_delete), "删除日记") }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 88.dp)) {
                if (entry.title.isNotBlank()) Text(entry.title, sharedTitle, style = entryTitleStyle())
                EntryMetadata(entry.date, entry.tags, tagColors, Modifier.padding(top = if (entry.title.isBlank()) 0.dp else 8.dp),
                    onTags = { showTags = true })
                EntryBodyDivider()
                Text(entry.body, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyLarge)
            }
            FloatingActionButton(onClick = onEdit, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)) {
                Icon(painterResource(R.drawable.ic_edit), if (draft) "继续编辑" else "编辑")
            }
        }
    }
    if (showTags) EntryReadTags(entry.tags, tagColors) { showTags = false }
}

@Composable
fun JournalEditor(
    entry: JournalEntry, tagNames: Set<String>, modifier: Modifier = Modifier,
    onBack: () -> Unit = {}, onChange: (JournalEntry) -> Unit = {}, onSave: () -> Unit = {},
    onNewTag: (String, JournalTagColor?) -> Unit = { _, _ -> },
    onReplaceTag: (String, String?, JournalTagColor?) -> Unit = { _, _, _ -> },
    tagColors: Map<String, JournalTagColor> = emptyMap(),
) {
    var showTags by remember(entry.id) { mutableStateOf(false) }
    var showDate by remember(entry.id) { mutableStateOf(false) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Column(modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 680.dp).fillMaxWidth()) {
        EntryHeader(onBack) {
            Button(onClick = onSave, enabled = !entry.isBlank, modifier = Modifier.padding(end = 4.dp)) { Text("保存") }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp)) {
            JournalField(entry.title, "标题（可选）", entryTitleStyle(),
                singleLine = true, onEdit = { onChange(entry.copy(title = it)) })
            EntryMetadata(entry.date, entry.tags, tagColors, Modifier.padding(top = 8.dp),
                onDate = { keyboard?.hide(); showDate = true }, onTags = { keyboard?.hide(); showTags = true })
            EntryBodyDivider()
            JournalField(entry.body, "今天，想记下什么？", MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 16.dp).heightIn(min = 130.dp),
                onEdit = { onChange(entry.copy(body = it)) })
        }
    }
    if (showDate) EntryDateSheet(entry.date, onDismiss = { showDate = false }, onConfirm = {
        onChange(entry.copy(date = it))
        showDate = false
    })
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
