package com.myjournal

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Stable storage keys and accent RGB values from https://catppuccin.com/palette/.
enum class JournalTagColor(val key: String, val label: String, val latte: Long, val mocha: Long) {
    RED("red", "红", 0xffd20f39, 0xfff38ba8),
    PINK("pink", "粉", 0xffea76cb, 0xfff5c2e7),
    PEACH("peach", "桃", 0xfffe640b, 0xfffab387),
    YELLOW("yellow", "黄", 0xffdf8e1d, 0xfff9e2af),
    GREEN("green", "绿", 0xff40a02b, 0xffa6e3a1),
    TEAL("teal", "青", 0xff179299, 0xff94e2d5),
    BLUE("blue", "蓝", 0xff1e66f5, 0xff89b4fa),
    MAUVE("mauve", "紫", 0xff8839ef, 0xffcba6f7);

    fun accent(dark: Boolean) = Color(if (dark) mocha else latte)

    companion object {
        fun fromKey(key: String): JournalTagColor? = entries.firstOrNull { it.key == key }
    }
}

internal val LocalJournalDark = staticCompositionLocalOf { false }

internal data class TagTone(val fill: Color, val ink: Color)

internal fun highContrastInk(fill: Color): Color =
    if (fill.luminance() > 0.179f) Color.Black else Color.White

internal fun JournalTagColor.tone(dark: Boolean, selected: Boolean = false): TagTone {
    val accent = accent(dark)
    // Fixed neutral blend endpoints keep the tag hue independent of wallpaper/theme colors.
    val neutral = Color(if (dark) 0xff242823 else 0xfff8f8f5)
    if (selected) {
        val fill = if (dark) accent else lerp(accent, neutral, 0.56f)
        return TagTone(fill, highContrastInk(fill))
    }
    return TagTone(
        fill = lerp(neutral, accent, if (dark) 0.20f else 0.14f),
        ink = if (dark) accent else lerp(accent, Color.Black, 0.43f),
    )
}
