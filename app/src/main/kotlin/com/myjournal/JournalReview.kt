@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.myjournal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import java.time.LocalDate
import java.time.YearMonth

internal enum class JournalReviewPane { Calendar, Year, Month }

@Composable
internal fun JournalReview(
    entries: List<JournalEntry>,
    month: YearMonth,
    selected: LocalDate,
    modifier: Modifier = Modifier,
    onMonth: (YearMonth) -> Unit = {},
    onSelect: (LocalDate) -> Unit = {},
    onEntry: (JournalEntry) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    today: LocalDate = LocalDate.now(),
    active: Boolean = true,
    initialPane: JournalReviewPane = JournalReviewPane.Calendar,
    onToday: () -> Unit = {},
) {
    var pane by rememberSaveable { mutableStateOf(initialPane) }
    var draftYear by rememberSaveable { mutableIntStateOf(month.year) }
    var yearCenter by rememberSaveable { mutableIntStateOf(month.year) }
    val grouped = remember(entries) { entries.groupBy { it.date } }
    val entriesForDay = grouped[selected].orEmpty()
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val pickerTravel = with(LocalDensity.current) { 20.dp.roundToPx() }
    val submitMonth = rememberUpdatedState(onMonth)

    fun goMonth(step: Long) = submitMonth.value(month.plusMonths(step))
    val openPeriod = {
        draftYear = month.year
        yearCenter = month.year
        pane = JournalReviewPane.Year
    }
    BackHandler(active && pane != JournalReviewPane.Calendar) {
        pane = if (pane == JournalReviewPane.Month) JournalReviewPane.Year else JournalReviewPane.Calendar
    }
    LazyColumn(
        modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 584.dp),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surfaceContainer,
                contentColor = colors.onSurface,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    AnimatedContent(
                        targetState = pane,
                        label = "日历、年份、月份",
                        transitionSpec = {
                            val transform =
                                if (initialState != JournalReviewPane.Calendar && targetState != JournalReviewPane.Calendar) {
                                    val sign = if (targetState == JournalReviewPane.Month) direction else -direction
                                    reviewPickerSlide(sign * pickerTravel, motion)
                                } else {
                                    fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                                }
                            transform.using(SizeTransform { _, _ -> motion.defaultSpatialSpec() })
                        },
                    ) { mode ->
                        Column(Modifier.fillMaxWidth()) {
                            when (mode) {
                                JournalReviewPane.Calendar -> {
                                    ReviewMonthBar(month, openPeriod, { goMonth(-1) }, { goMonth(1) })
                                    Row(Modifier.fillMaxWidth().padding(bottom = 3.dp)) {
                                        "一二三四五六日".forEach { label ->
                                            Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.Center) {
                                                Text(label.toString(), style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant)
                                            }
                                        }
                                    }
                                    AnimatedContent(
                                        targetState = month,
                                        label = "切换月份",
                                        transitionSpec = {
                                            val sign = (if (targetState > initialState) 1 else -1) * direction
                                            ((slideInHorizontally(motion.defaultSpatialSpec()) { sign * it / 8 } +
                                                fadeIn(motion.defaultEffectsSpec())) togetherWith
                                                (slideOutHorizontally(motion.fastSpatialSpec()) { -sign * it / 8 } +
                                                    fadeOut(motion.fastEffectsSpec())))
                                                .using(SizeTransform { _, _ -> motion.defaultSpatialSpec() })
                                        },
                                        modifier = Modifier.pointerInput(month, direction) {
                                            var travel = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = { travel = 0f },
                                                onDragEnd = {
                                                    val logicalTravel = travel * direction
                                                    if (logicalTravel <= -36.dp.toPx()) goMonth(1)
                                                    else if (logicalTravel >= 36.dp.toPx()) goMonth(-1)
                                                },
                                            ) { change, delta -> change.consume(); travel += delta }
                                        },
                                    ) { grid ->
                                        ReviewMonthGrid(grid, selected, today, grouped.keys) { date ->
                                            if (grid == month && date != selected) onSelect(date)
                                        }
                                    }
                                }
                                JournalReviewPane.Year -> {
                                    ReviewPickerHeader("选择年份") { pane = JournalReviewPane.Calendar }
                                    ReviewYearGroups(
                                        center = yearCenter,
                                        activeYear = month.year,
                                        onStep = { if (pane == JournalReviewPane.Year) yearCenter += it * 9 },
                                    ) { year ->
                                        if (pane == JournalReviewPane.Year) {
                                            draftYear = year
                                            pane = JournalReviewPane.Month
                                        }
                                    }
                                }
                                JournalReviewPane.Month -> {
                                    ReviewPickerHeader("选择月份") { pane = JournalReviewPane.Calendar }
                                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                                        ReviewPeriodButton("$draftYear 年", { pane = JournalReviewPane.Year })
                                    }
                                    ReviewPeriodGrid((1..12).toList(), if (draftYear == month.year) month.monthValue else null,
                                        label = { "$it 月" }) {
                                        if (pane == JournalReviewPane.Month) {
                                            val m = YearMonth.of(draftYear, it)
                                            pane = JournalReviewPane.Calendar
                                            if (m != month) onMonth(m)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${selected.monthValue} 月 ${selected.dayOfMonth} 日", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = {
                    pane = JournalReviewPane.Calendar
                    if (selected != today || month != YearMonth.from(today)) onToday()
                }) { Text("今天") }
            }
            Spacer(Modifier.height(8.dp))
            if (entriesForDay.isEmpty()) Text("这一天没有日记。", color = colors.onSurfaceVariant)
        }
        itemsIndexed(entriesForDay, key = { _, entry -> entry.id }) { i, entry ->
            SegmentedListItem(
                onClick = { onEntry(entry) },
                modifier = Modifier.fillMaxWidth().animateItem(
                    motion.fastEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec(),
                ).padding(bottom = ListItemDefaults.SegmentedGap),
                colors = ListItemDefaults.segmentedColors(containerColor = homeEntryContainer(colors),
                    contentColor = colors.onSurface),
                shapes = ListItemDefaults.segmentedShapes(i, entriesForDay.size),
            ) {
                JournalInlineEntry(entry, Modifier.fillMaxWidth())
            }
        }
    }
}

private fun reviewPickerSlide(offset: Int, motion: MotionScheme): ContentTransform =
    (slideInHorizontally(motion.fastSpatialSpec()) { offset } + fadeIn(motion.fastEffectsSpec())) togetherWith
        (slideOutHorizontally(motion.fastSpatialSpec()) { -offset } + fadeOut(motion.fastEffectsSpec()))

@Composable
private fun ReviewYearGroups(
    center: Int,
    activeYear: Int,
    onStep: (Int) -> Unit,
    onSelect: (Int) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val travel = with(LocalDensity.current) { 24.dp.roundToPx() } * direction
    val transition = updateTransition(center, label = "年份区间")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ReviewArrow(false, false, "上一组年份") { onStep(-1) }
        transition.AnimatedContent(
            modifier = Modifier.weight(1f).clipToBounds(),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                reviewPickerSlide(if (targetState > initialState) travel else -travel, motion)
            },
        ) { year ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("${year - 6}–${year + 2} 年",
                    modifier = if (year == center) Modifier else Modifier.semantics { hideFromAccessibility() },
                    style = MaterialTheme.typography.labelLarge, color = ink)
            }
        }
        ReviewArrow(true, false, "下一组年份") { onStep(1) }
    }
    transition.AnimatedContent(
        modifier = Modifier.fillMaxWidth().clipToBounds(),
        transitionSpec = {
            reviewPickerSlide(if (targetState > initialState) travel else -travel, motion)
        },
    ) { year ->
        Box(if (year == center) Modifier else Modifier.semantics { hideFromAccessibility() }) {
            ReviewPeriodGrid((year - 6..year + 2).toList(), activeYear, label = Int::toString) { value ->
                // A leaving group can still be drawn during rapid reversals but cannot commit.
                if (year == center) onSelect(value)
            }
        }
    }
}

@Composable
private fun ReviewMonthBar(month: YearMonth, openPeriod: () -> Unit, previous: () -> Unit, next: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        ReviewArrow(false, true, "上个月", previous)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            ReviewPeriodButton("${month.year} 年 ${month.monthValue} 月", openPeriod)
        }
        ReviewArrow(true, true, "下个月", next)
    }
}

@Composable
private fun ReviewPeriodButton(label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(3.dp))
        Icon(painterResource(R.drawable.ic_down), "选择年月", Modifier.size(18.dp))
    }
}

@Composable
private fun ReviewArrow(forward: Boolean, filled: Boolean, text: String, onClick: () -> Unit) {
    val icon = painterResource(R.drawable.ic_forward)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val iconModifier = Modifier.size(20.dp).rotate(if (forward != rtl) 0f else 180f)
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        if (filled) {
            FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
                Icon(icon, text, iconModifier)
            }
        } else {
            IconButton(onClick = onClick) { Icon(icon, text, iconModifier) }
        }
    }
}

@Composable
private fun ReviewPickerHeader(title: String, done: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = done) { Text("取消") }
    }
}

@Composable
private fun ReviewPeriodGrid(values: List<Int>, active: Int?, label: (Int) -> String, onSelect: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        values.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { value ->
                    val selected = active == value
                    Surface(Modifier.weight(1f), color = if (selected) c.primary else c.surfaceContainerHigh,
                        contentColor = if (selected) c.onPrimary else c.onSurface, shape = CircleShape,
                    ) {
                        Box(Modifier.height(48.dp).selectable(selected = selected, role = Role.Button,
                            onClick = { onSelect(value) }), contentAlignment = Alignment.Center) {
                            Text(label(value), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewMonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    markedDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val day = 7 * week + weekday - offset + 1
                    Box(Modifier.weight(1f).height(43.dp), contentAlignment = Alignment.Center) {
                        if (day in 1..month.lengthOfMonth()) {
                            val date = month.atDay(day)
                            val active = date == selected
                            val isToday = date == today
                            val marked = date in markedDates
                            val fill by animateColorAsState(when {
                                active -> c.primary
                                else -> Color.Transparent
                            }, motion.fastEffectsSpec(), label = "日历背景")
                            val ink by animateColorAsState(when {
                                active -> c.onPrimary
                                isToday -> c.primary
                                else -> c.onSurface
                            }, motion.fastEffectsSpec(), label = "日期文字")
                            Box(
                                Modifier.fillMaxSize().selectable(selected = active, role = Role.Button,
                                    onClick = { onSelect(date) }).semantics {
                                    contentDescription = buildString {
                                        append("${date.monthValue} 月 ${date.dayOfMonth} 日")
                                        if (isToday) append("，今天")
                                        if (marked) append("，有日记")
                                    }
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                val todayRing = if (isToday && !active) Modifier.border(1.dp, c.primary, CircleShape)
                                    else Modifier
                                Box(
                                    Modifier.size(39.dp).background(fill, CircleShape).then(todayRing),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(day.toString(), color = ink, style = MaterialTheme.typography.bodyMedium)
                                    if (marked) Box(
                                        Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(3.dp)
                                            .background(if (active || isToday) ink else c.primary, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
