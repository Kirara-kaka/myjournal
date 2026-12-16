@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myjournal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun JournalPrimaryShell(
    pager: PagerState,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
    onWrite: () -> Unit = {},
    home: @Composable (Modifier) -> Unit,
    review: @Composable (Modifier) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var scroll by remember { mutableStateOf<Job?>(null) }
    var destination by remember(pager) { mutableIntStateOf(pager.currentPage) }
    fun select(page: Int) {
        if (destination != page) {
            destination = page
            scroll?.cancel()
            scroll = scope.launch { pager.animateScrollToPage(page, animationSpec = tween(220)) }
        }
    }
    BackHandler(enabled = active && destination != 0) { select(0) }

    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        CenterAlignedTopAppBar(
            title = {
                Text("Shiori", style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold,
                ))
            },
            modifier = Modifier.widthIn(max = 680.dp),
            windowInsets = WindowInsets(0, 0, 0, 0),
            navigationIcon = {
                IconButton(onClick = onSearch) {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = "搜索日记")
                }
            },
            actions = {
                IconButton(onClick = onSettings) {
                    Icon(painterResource(R.drawable.ic_settings), contentDescription = "设置")
                }
            },
        )
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().weight(1f),
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
        ) { index ->
            val body = Modifier.fillMaxSize().then(
                if (pager.currentPage != index) Modifier.semantics { hideFromAccessibility() } else Modifier,
            )
            if (index == 0) home(body) else review(body)
        }
        JournalDock(
            position = { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) },
            selected = pager.currentPage, onSelect = ::select, onWrite = onWrite,
        )
    }
}

@Composable
private fun JournalDock(position: () -> Float, selected: Int, onSelect: (Int) -> Unit, onWrite: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val indicator = if (LocalJournalDark.current) lerp(colors.secondaryFixed, colors.surfaceContainerHigh, .17f)
        else colors.secondaryContainer
    val selectedInk = homeEntryInk(indicator, colors.onSecondaryFixed, colors.onSecondaryContainer)
    Row(
        Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(
            Modifier.weight(1f).height(64.dp).background(colors.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            val slot = maxWidth / 2
            val progress = position()
            Box(
                Modifier.offset(x = 6.dp + slot * progress).width((slot - 12.dp).coerceAtLeast(0.dp))
                    .height(52.dp).background(indicator, CircleShape),
            )
            ShortNavigationBar(
                containerColor = Color.Transparent,
                windowInsets = WindowInsets(0, 0, 0, 0),
                arrangement = ShortNavigationBarArrangement.EqualWeight,
            ) {
                listOf(R.drawable.ic_journal to "日记", R.drawable.ic_calendar to "回顾").forEachIndexed { i, (icon, label) ->
                    ShortNavigationBarItem(
                        selected = selected == i,
                        label = null,
                        onClick = { onSelect(i) },
                        icon = {
                            val strength = 1f - abs(progress - i)
                            Icon(painterResource(icon), label,
                                tint = lerp(colors.onSurfaceVariant, selectedInk, strength))
                        },
                        colors = ShortNavigationBarItemDefaults.colors(selectedIndicatorColor = Color.Transparent),
                    )
                }
            }
        }
        FloatingActionButton(
            onClick = onWrite, modifier = Modifier.size(64.dp),
            containerColor = colors.primary, contentColor = colors.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = "写一篇")
        }
    }
}
