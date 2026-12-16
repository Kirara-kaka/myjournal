@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.myjournal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private enum class RailSlot { Date, Line }
private data class CardPosition(val index: Int, val count: Int)
private val weekdays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@Composable
internal fun JournalHomeDay(
    date: LocalDate,
    isToday: Boolean,
    entries: List<JournalEntry>,
    visible: List<JournalEntry>,
    badgeSize: Dp,
    railWidth: Dp,
    dateFont: TextUnit,
    firstMinHeight: Dp,
    fill: Color,
    sharedTitle: @Composable (JournalEntry) -> Modifier,
    onEntry: (JournalEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.outlineVariant
    val gap = ListItemDefaults.SegmentedGap
    val liveIds = remember(entries) { entries.mapTo(hashSetOf(), JournalEntry::id) }
    val latestLiveIds by rememberUpdatedState(liveIds)
    val positions = remember(visible) {
        visible.mapIndexed { index, entry -> entry.id to CardPosition(index, visible.size) }.toMap()
    }
    // Compose a newly visible date in its settled form; the list already animates the whole date in.
    var initialIds by remember { mutableStateOf(positions.keys) }
    var retained by remember { mutableStateOf(entries) }
    val rows = remember(retained, entries) { mergeDayRows(retained, entries) }
    SideEffect {
        if (retained != rows) retained = rows
    }
    SubcomposeLayout(modifier.fillMaxWidth()) { limits ->
        val rail = railWidth.roundToPx().coerceAtMost(limits.maxWidth)
        val contentX = (rail + 6.dp.roundToPx()).coerceAtMost(limits.maxWidth)
        val cardWidth = limits.maxWidth - contentX
        val marker = subcompose(RailSlot.Date) { DateMarker(date, isToday, badgeSize, dateFont) }
            .single().measure(Constraints.fixedWidth(rail))
        val cards = rows.map { e ->
            subcompose(e.id) {
                AnimatedDayCard(
                    entry = e, target = positions[e.id],
                    startsVisible = e.id in initialIds,
                    exists = e.id in liveIds,
                    firstMinHeight = firstMinHeight, trailingGap = gap, fill = fill,
                    sharedTitle = sharedTitle, onEntry = onEntry,
                    onExitFinished = {
                        if (e.id !in latestLiveIds) {
                            retained = retained.filterNot { it.id == e.id }
                            initialIds = initialIds - e.id
                        }
                    },
                )
            }.single().measure(Constraints.fixedWidth(cardWidth))
        }
        val lineTop = marker.height + 5.dp.roundToPx()
        val frame = measureDayRail(cards.map { it.height }, lineTop, gap.roundToPx(), 12.dp.roundToPx())
        val railLine = subcompose(RailSlot.Line) { Spacer(Modifier.background(ink)) }.single()
            .measure(Constraints.fixed(1.dp.roundToPx().coerceAtLeast(1), frame.lineHeight))
        val height = (maxOf(frame.cardHeight, marker.height) + 12.dp.roundToPx())
            .coerceIn(limits.minHeight, limits.maxHeight)
        layout(limits.maxWidth, height) {
            marker.placeRelative(0, 0)
            railLine.placeRelative((rail - railLine.width) / 2, lineTop)
            var y = 0
            cards.forEach {
                it.placeRelative(contentX, y)
                y += it.height
            }
        }
    }
}

@Composable
private fun DateMarker(date: LocalDate, isToday: Boolean, badgeSize: Dp, dateFont: TextUnit) {
    val colors = MaterialTheme.colorScheme
    val weekday = weekdays[date.dayOfWeek.value - 1]
    Column(
        Modifier.fillMaxWidth().padding(top = 3.dp).clearAndSetSemantics {
            heading()
            contentDescription = "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日，$weekday"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            Modifier.size(badgeSize), shape = MaterialShapes.Cookie4Sided.toShape(),
            color = if (isToday) colors.primary else colors.secondaryContainer,
            contentColor = if (isToday) colors.onPrimary else colors.onSecondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.headlineSmallEmphasized.copy(fontSize = dateFont),
                    maxLines = 1, softWrap = false,
                )
            }
        }
        Text(weekday, Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun AnimatedDayCard(
    entry: JournalEntry,
    target: CardPosition?,
    startsVisible: Boolean,
    exists: Boolean,
    firstMinHeight: Dp,
    trailingGap: Dp,
    fill: Color,
    sharedTitle: @Composable (JournalEntry) -> Modifier,
    onEntry: (JournalEntry) -> Unit,
    onExitFinished: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val visible = target != null
    val state = remember { MutableTransitionState(startsVisible && visible) }
    var lastPosition by remember { mutableStateOf(target ?: CardPosition(0, 1)) }
    val position = target ?: lastPosition
    val finish by rememberUpdatedState(onExitFinished)
    SideEffect {
        if (target != null) lastPosition = target
        state.targetState = visible
    }
    LaunchedEffect(exists, state.isIdle, state.currentState, state.targetState) {
        if (!exists && state.isIdle && !state.currentState && !state.targetState) finish()
    }
    Box(Modifier.fillMaxWidth()) {
        AnimatedVisibility(
            visibleState = state,
            enter = fadeIn(motion.fastEffectsSpec()) + expandVertically(motion.defaultSpatialSpec(), expandFrom = Alignment.Top),
            exit = fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.defaultSpatialSpec(), shrinkTowards = Alignment.Top),
        ) {
            // Animate when a surviving card gains/loses first-row height as its neighbors change.
            // The group measures this very frame's height; the rail has no second animation clock.
            Box(Modifier.animateContentSize(motion.defaultSpatialSpec()).padding(bottom = trailingGap)) {
                SegmentedListItem(
                    onClick = { if (visible) onEntry(entry) },
                    shapes = ListItemDefaults.segmentedShapes(position.index, position.count),
                    modifier = Modifier.fillMaxWidth()
                        .then(if (position.index == 0) Modifier.heightIn(min = firstMinHeight) else Modifier)
                        .then(if (visible) Modifier else Modifier.semantics { hideFromAccessibility() }),
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = fill, contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    JournalInlineEntry(entry, titleModifier = if (visible) sharedTitle(entry) else Modifier, fill = fill)
                }
            }
        }
    }
}
