@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myjournal

import androidx.compose.foundation.background
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate
import java.time.YearMonth

private val examples = listOf(
    JournalEntry("a", LocalDate.of(2026, 12, 10), "晚课结束，去看雨", "教室外的雨很细，路灯底下看得最清楚。", linkedSetOf("日常", "校园"), 4),
    JournalEntry("b", LocalDate.of(2026, 12, 9), "终于把那一章看完", "今天自己画了一遍图，总算接上了。", setOf("学习"), 3),
    JournalEntry("c", LocalDate.of(2026, 12, 7), "书页里的冬天", "读到一句想抄下来，又忍住了。", linkedSetOf("阅读", "日常"), 2),
    JournalEntry("d", LocalDate.of(2026, 11, 30), "十一月的最后一天", "时间过得比想象中快。", setOf("随想"), 1),
)
private val tags = examples.flatMap { it.tags }.toSet()
private val tagColors = mapOf("学习" to JournalTagColor.MAUVE, "日常" to JournalTagColor.GREEN,
    "校园" to JournalTagColor.BLUE, "阅读" to JournalTagColor.PEACH)

@Composable private fun Frame(dark: Boolean, children: @Composable () -> Unit) {
    JournalTheme(dark = dark) { Surface(Modifier.fillMaxSize()) { children() } }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 742, locale = "zh-rCN")
@Composable fun HomeLightPhone() { Frame(false) { PrimaryPreview() } }

@PreviewTest @Preview(widthDp = 700, heightDp = 830, locale = "zh-rCN")
@Composable fun HomeDarkWide() { Frame(true) { PrimaryPreview(filter = "学习") } }

@PreviewTest @Preview(widthDp = 360, heightDp = 720, locale = "zh-rCN")
@Composable fun EditorLightPhone() { Frame(false) { JournalEditor(examples[0], tags, tagColors = tagColors) } }

@PreviewTest @Preview(widthDp = 360, heightDp = 720, locale = "zh-rCN")
@Composable fun ReviewDarkPhone() { Frame(true) { PrimaryPreview(initialPage = 1) } }

@Composable private fun PrimaryPreview(initialPage: Int = 0, filter: String? = null) {
    JournalPrimaryShell(
        pager = rememberPagerState(initialPage = initialPage) { 2 },
        home = { JournalHome(examples, tags, filter, it, today = examples[0].date) },
        review = { JournalReview(examples, YearMonth.of(2026, 12), examples[0].date, it, today = examples[0].date.plusDays(2)) },
    )
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun SearchResultsLightPhone() {
    Frame(false) { SearchScreen(examples, {}, {}, autoOpenKeyboard = false, initialQuery = "路灯") }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 690, locale = "zh-rCN")
@Composable fun SearchNoResultsDarkNarrow() {
    Frame(true) { SearchScreen(examples, {}, {}, autoOpenKeyboard = false, initialQuery = "月食") }
}


@PreviewTest @Preview(widthDp = 360, heightDp = 720, locale = "zh-rCN")
@Composable fun SettingsLightPhone() {
    Frame(false) { JournalSettings(JournalAppearance(), wallpaperSupported = true, canExport = true) }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun AppearanceLightPhone() {
    val appearance = JournalAppearance(JournalDisplayMode.LIGHT, "apricot")
    JournalTheme(dark = false, appearance = appearance) {
        Surface(Modifier.fillMaxSize()) { JournalAppearanceScreen(appearance, false, true) }
    }
}

@PreviewTest @Preview(widthDp = 710, heightDp = 740, locale = "zh-rCN")
@Composable fun AppearanceDarkWide() {
    val appearance = JournalAppearance(JournalDisplayMode.DARK, "wisteria")
    JournalTheme(dark = true, appearance = appearance) {
        Surface(Modifier.fillMaxSize()) {
            JournalAppearanceScreen(appearance.copy(dynamic = true), true, true)
        }
    }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 820, fontScale = 1.4f, locale = "zh-rCN")
@Composable fun AppearanceLargeTextLegacy() {
    Frame(false) { JournalAppearanceScreen(JournalAppearance(), false, false) }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 720, locale = "zh-rCN")
@Composable fun TagsDarkPhone() {
    val filtered = examples.take(3).map { it.copy(tags = setOf("学习") + (it.tags - "日常")) }
    Frame(true) { JournalHome(filtered, tags, "学习", today = LocalDate.of(2026, 12, 15)) }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 600, fontScale = 1.4f, locale = "zh-rCN")
@Composable fun TagEditorLightNarrow() { Frame(false) { TagEditorFixture() } }

@PreviewTest @Preview(widthDp = 380, heightDp = 600, locale = "zh-rCN")
@Composable fun TagEditorDarkPhone() { Frame(true) { TagEditorFixture() } }

@Composable private fun TagEditorFixture() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(18.dp)) { TagEditorForm("学习", tags, tagColors["学习"]) }
        }
    }
}

private val layoutEntries = listOf(
    examples[0].copy(title = "散步", body = "", tags = setOf("日常")),
    examples[1].copy(title = "一壶茶", body = "水开了，窗户上起了一层薄雾。", tags = emptySet()),
    examples[2].copy(title = "今天发生了很多值得慢慢记下来的小事",
        body = "下楼时还在飘雨。走了一段，街边的面包店刚打开灯，路过的人都放慢了一点。",
        tags = linkedSetOf("日常", "阅读")),
)

@PreviewTest @Preview(widthDp = 360, heightDp = 690, locale = "zh-rCN")
@Composable fun EntryLayoutDarkPhone() {
    Frame(true) { JournalHome(layoutEntries, tags, null, today = LocalDate.of(2026, 12, 15)) }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 790, fontScale = 1.4f, locale = "zh-rCN")
@Composable fun EntryLayoutLightLargeText() {
    val withLongTags = layoutEntries.dropLast(1) + layoutEntries.last()
        .copy(tags = linkedSetOf("日常", "阅读", "校园", "周末读完的东西和随手记下的想法"))
    Frame(false) { JournalHome(withLongTags, tags, null, today = LocalDate.of(2026, 12, 15)) }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun AppearanceExpressiveDark() {
    val appearance = JournalAppearance(JournalDisplayMode.DARK, "apricot", colorStyle = JournalColorStyle.EXPRESSIVE)
    JournalTheme(dark = true, appearance = appearance) {
        Surface(Modifier.fillMaxSize()) { JournalAppearanceScreen(appearance, true, true) }
    }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun AppearanceMonochromeLight() {
    val appearance = JournalAppearance(JournalDisplayMode.LIGHT, "mono", colorStyle = JournalColorStyle.VIBRANT)
    JournalTheme(dark = false, appearance = appearance) {
        Surface(Modifier.fillMaxSize()) { JournalAppearanceScreen(appearance, false, true) }
    }
}

// Layoutlib previews the shared panel body and its layout, not the native dialog window or animation.
@Composable
private fun ColorStylePanelFixture(dark: Boolean, style: JournalColorStyle) {
    val appearance = JournalAppearance(JournalDisplayMode.SYSTEM, "apricot", colorStyle = style)
    JournalTheme(dark = dark, appearance = appearance) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                JournalAppearanceScreen(appearance, dark, true)
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .42f)))
                Surface(
                    Modifier.padding(top = 24.dp).widthIn(max = BottomSheetDefaults.SheetMaxWidth).fillMaxWidth(),
                    shape = BottomSheetDefaults.ExpandedShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BottomSheetDefaults.DragHandle()
                        JournalColorStyleSheetContent(style, onSelect = {})
                    }
                }
            }
        }
    }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun ColorStyleSheetLightPhone() = ColorStylePanelFixture(false, JournalColorStyle.TONAL_SPOT)

@PreviewTest @Preview(widthDp = 710, heightDp = 740, locale = "zh-rCN")
@Composable fun ColorStyleSheetDarkWide() = ColorStylePanelFixture(true, JournalColorStyle.EXPRESSIVE)

@PreviewTest @Preview(widthDp = 320, heightDp = 560, fontScale = 1.6f, locale = "zh-rCN")
@Composable fun ColorStyleSheetNarrowLargeText() = ColorStylePanelFixture(false, JournalColorStyle.RAINBOW)

private val crowdedEntry = examples.first().copy(
    tags = linkedSetOf("日常", "校园", "非常长的标签名称用来检查窄屏", "学习", "阅读"),
    body = "傍晚走过操场，风不冷。\n\n" + "要记得留出最后一行的空间。\n".repeat(18),
)

@PreviewTest @Preview(widthDp = 360, heightDp = 720, locale = "zh-rCN")
@Composable fun ReadOverflowDarkPhone() {
    Frame(true) { JournalRead(crowdedEntry, draft = true, tagColors = tagColors) }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 720, fontScale = 1.4f, locale = "zh-rCN")
@Composable fun EditOverflowLightNarrow() {
    Frame(false) { JournalEditor(crowdedEntry, tags + crowdedEntry.tags, tagColors = tagColors) }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 590, locale = "zh-rCN")
@Composable fun EntryDatePickerDarkPhone() {
    Frame(true) { EntryDatePanel(LocalDate.of(2024, 12, 10), LocalDate.of(2024, 12, 12)) }
}

private val railToday = LocalDate.of(2026, 12, 13)
private val railEntries = listOf(
    JournalEntry("r1", railToday, "复习线代", "把直和的例题又做了一遍，终于弄明白了证明怎么写。", linkedSetOf("学习"), 5),
    JournalEntry("r2", railToday, "考完去散步", "操场风有点冷，天倒是很透。", linkedSetOf("日常"), 4),
    JournalEntry("r3", railToday.minusDays(2), "喵", "窗边晒太阳，怎么叫都不动。", linkedSetOf("日常", "阅读"), 3),
    JournalEntry("r4", LocalDate.of(2026, 11, 30), "十一月最后一天", "翻到这一页才发现快入冬了。", linkedSetOf("日常"), 2),
)

@PreviewTest @Preview(widthDp = 360, heightDp = 798, locale = "zh-rCN")
@Composable fun HomeDateRailLight() {
    JournalTheme(false, JournalAppearance(presetId = "wisteria", colorStyle = JournalColorStyle.VIBRANT)) {
        Surface(Modifier.fillMaxSize()) { JournalHome(railEntries, tags, null, today = railToday) }
    }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 798, locale = "zh-rCN")
@Composable fun HomeDateRailDark() {
    JournalTheme(true, JournalAppearance(presetId = "wisteria", colorStyle = JournalColorStyle.VIBRANT)) {
        Surface(Modifier.fillMaxSize()) { JournalHome(railEntries, tags, null, today = railToday) }
    }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 885, fontScale = 1.7f, locale = "zh-rCN")
@Composable fun HomeDateRailLargeText() {
    Frame(false) { JournalHome(railEntries, tags, null, today = railToday) }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 750, locale = "zh-rCN")
@Composable fun HomeTopSelectedTagDark() {
    JournalTheme(true, JournalAppearance(presetId = "wisteria", colorStyle = JournalColorStyle.VIBRANT)) {
        Surface(Modifier.fillMaxSize()) {
            JournalHome(railEntries, setOf("学习", "日常", "阅读", "随手记"), "日常",
                today = railToday)
        }
    }
}

@PreviewTest @Preview(widthDp = 320, heightDp = 660, fontScale = 1.35f, locale = "zh-rCN")
@Composable fun HomeCardTagOverflow() {
    val overflowTags = linkedSetOf("日常", "特别长的学习标签", "阅读", "校园", "跑步", "线代", "想法")
    Frame(false) {
        JournalHome(listOf(railEntries.first().copy(tags = overflowTags)), overflowTags, null,
            today = railToday)
    }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun ReviewLightToday() {
    Frame(false) { PrimaryPreview(initialPage = 1) }
}

@Composable
private fun ReviewPeriodFixture(dark: Boolean, pane: JournalReviewPane) {
    Frame(dark) {
        JournalPrimaryShell(
            pager = rememberPagerState(initialPage = 1) { 2 },
            home = {},
            review = { JournalReview(examples, YearMonth.of(2026, 12), examples[0].date,
                modifier = it, today = LocalDate.of(2026, 12, 16), initialPane = pane) },
        )
    }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun ReviewLightYearPicker() = ReviewPeriodFixture(false, JournalReviewPane.Year)

@PreviewTest @Preview(widthDp = 360, heightDp = 740, locale = "zh-rCN")
@Composable fun ReviewDarkMonthPicker() = ReviewPeriodFixture(true, JournalReviewPane.Month)

@PreviewTest @Preview(widthDp = 320, heightDp = 625, locale = "zh-rCN", fontScale = 1.15f)
@Composable fun EntryDatePickerLightNarrow() {
    Frame(false) { EntryDatePanel(LocalDate.of(2024, 12, 10), LocalDate.of(2024, 12, 12)) }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 320, locale = "zh-rCN")
@Composable fun EntryDateInputLight() {
    Frame(false) { EntryDatePanel(LocalDate.of(2024, 12, 10), LocalDate.of(2024, 12, 12), initialMode = DisplayMode.Input) }
}

private val filterRailDay = LocalDate.of(2026, 12, 16)
private val filterRailEntries = listOf(
    JournalEntry("rail-top", filterRailDay, "散步", "", setOf("随想"), 3),
    JournalEntry("rail-middle", filterRailDay, "喝茶", "", setOf("哈哈"), 2),
    JournalEntry("rail-bottom", filterRailDay, "窗边", "", setOf("哈哈", "随想"), 1),
)

@Composable
private fun FilterRailFixture(filter: String?) {
    JournalTheme(true, JournalAppearance(presetId = "mist", colorStyle = JournalColorStyle.VIBRANT)) {
        Surface(Modifier.fillMaxSize()) {
            JournalHome(filterRailEntries, setOf("哈哈", "随想"), filter, today = filterRailDay)
        }
    }
}

@PreviewTest @Preview(widthDp = 360, heightDp = 600, locale = "zh-rCN")
@Composable fun HomeSameDateAllThree() = FilterRailFixture(null)

@PreviewTest @Preview(widthDp = 360, heightDp = 600, locale = "zh-rCN")
@Composable fun HomeSameDateFilteredTwo() = FilterRailFixture("哈哈")

@PreviewTest @Preview(widthDp = 360, heightDp = 600, locale = "zh-rCN")
@Composable fun HomeSameDateFilteredOne() = Frame(false) {
    JournalHome(filterRailEntries.take(2), setOf("哈哈", "随想"), "哈哈", today = filterRailDay)
}
