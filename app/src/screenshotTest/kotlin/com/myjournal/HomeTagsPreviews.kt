package com.myjournal

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import java.time.LocalDate

private const val LONG_TAG = "随手记下学期结束之前想做完的小事和读书笔记"
private val colors = mapOf(
    "学习" to JournalTagColor.MAUVE, "日常" to JournalTagColor.GREEN,
    "校园" to JournalTagColor.BLUE, "阅读" to JournalTagColor.PEACH,
    LONG_TAG to JournalTagColor.RED, "散步" to JournalTagColor.TEAL,
)
private val tags = setOf("学习", "日常", "校园", "阅读", "散步")
private fun entry(id: String, date: LocalDate, title: String, body: String, vararg tags: String) =
    JournalEntry(id, date, title, body, linkedSetOf(*tags), 1)
private val entries = listOf(
    entry("1", LocalDate.of(2026,12,10), "晚课结束，去看雨",
        "教室外的雨很细，路灯底下看得最清楚。", "日常", "学习", "校园"),
    entry("2", LocalDate.of(2026,12,9), "终于把那一章看完",
        "把卡了两天的那一节慢慢看懂了。", "学习", LONG_TAG, "阅读"),
    entry("3", LocalDate.of(2026,12,7), "书页里的冬天", "读到一句想抄下来，又忍住了。", "阅读"),
    entry("4", LocalDate.of(2026,11,30), "十一月的最后一天", "时间过得比想象中快。", "学习", "散步"),
)
@Composable private fun TagStudy(dark: Boolean, filter: String?) {
    val appearance = JournalAppearance(mode = if (dark) JournalDisplayMode.DARK else JournalDisplayMode.LIGHT,
        presetId = "wisteria", colorStyle = JournalColorStyle.VIBRANT)
    JournalTheme(dark = dark, appearance = appearance) {
        Surface(Modifier.fillMaxSize()) {
            JournalHome(entries, tags + LONG_TAG, filter, tagColors = colors)
        }
    }
}
@PreviewTest @Preview(widthDp = 390, heightDp = 740, locale = "zh-rCN")
@Composable fun TagStudyLightAll() = TagStudy(false, null)
@PreviewTest @Preview(widthDp = 390, heightDp = 740, locale = "zh-rCN")
@Composable fun TagStudyLightSelected() = TagStudy(false, "学习")
@PreviewTest @Preview(widthDp = 390, heightDp = 740, locale = "zh-rCN")
@Composable fun TagStudyDarkAll() = TagStudy(true, null)
@PreviewTest @Preview(widthDp = 390, heightDp = 740, locale = "zh-rCN")
@Composable fun TagStudyDarkSelected() = TagStudy(true, "学习")

@PreviewTest @Preview(widthDp = 320, heightDp = 810, fontScale = 1.4f, locale = "zh-rCN")
@Composable fun TagStudyNarrowLargeText() = TagStudy(false, "学习")
