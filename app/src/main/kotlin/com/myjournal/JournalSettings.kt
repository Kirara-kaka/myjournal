@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myjournal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

internal fun presetFor(id: String) = journalPresets.firstOrNull { it.id == id } ?: journalPresets.first()

internal fun JournalPreset.colors(dark: Boolean, style: JournalColorStyle): ColorScheme {
    if (id == "mono" || style == JournalColorStyle.TONAL_SPOT) return colors(dark)
    val pair = alternatePalettes.getValue(style).value.getValue(id)
    return if (dark) pair.second else pair.first
}

@Composable
internal fun JournalSettings(
    appearance: JournalAppearance,
    wallpaperSupported: Boolean,
    canExport: Boolean,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAppearance: () -> Unit = {},
    onExport: () -> Unit = {},
) {
    val source = if (appearance.useWallpaper(wallpaperSupported)) "系统动态配色" else presetFor(appearance.presetId).label
    SettingsFrame("设置", modifier, onBack) {
        SettingsItem("外观", "${appearance.mode.label} · $source", R.drawable.ic_palette, 0, onClick = onAppearance)
        Spacer(Modifier.height(ListItemDefaults.SegmentedGap))
        SettingsItem("导出日记", if (canExport) "Markdown" else "暂无已保存的日记", R.drawable.ic_export, 1,
            enabled = canExport, onClick = onExport)
    }
}

@Composable
private fun SettingsItem(title: String, supporting: String, icon: Int, index: Int, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    SegmentedListItem(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick, enabled = enabled,
        shapes = ListItemDefaults.segmentedShapes(index, 2),
        colors = ListItemDefaults.segmentedColors(containerColor = colors.surfaceContainerHigh),
        leadingContent = { Icon(painterResource(icon), null) },
        trailingContent = { Icon(painterResource(R.drawable.ic_forward), null) },
        supportingContent = { Text(supporting) },
    ) { Text(title) }
}

@Composable
private fun SettingsFrame(title: String, modifier: Modifier, onBack: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth()) {
        TopAppBar(
            title = { Text(title, style = MaterialTheme.typography.headlineMediumEmphasized) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "返回") } },
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
            content = body,
        )
    }
}

@Composable
internal fun JournalAppearanceScreen(
    appearance: JournalAppearance,
    dark: Boolean,
    wallpaperSupported: Boolean,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onChange: (JournalAppearance) -> Unit = {},
) {
    val wallpaper = appearance.useWallpaper(wallpaperSupported)
    val colors = MaterialTheme.colorScheme
    SettingsFrame("外观", modifier, onBack) {
        Text("显示模式", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        DisplayMode(appearance.mode) { onChange(appearance.copy(mode = it)) }
        Spacer(Modifier.height(16.dp))
        AppearancePreview()
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("精选配色", Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
            Text(if (wallpaper) "使用系统配色" else presetFor(appearance.presetId).label,
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        ColorStylePicker(
            selected = appearance.colorStyle, enabled = !wallpaper,
            hint = when {
                wallpaper -> "关闭系统动态配色后可切换"
                appearance.presetId == "mono" -> "黑白灰不受配色算法影响"
                else -> null
            },
        ) { onChange(appearance.copy(colorStyle = it)) }
        Spacer(Modifier.height(8.dp))
        PresetGrid(dark, appearance.colorStyle, if (wallpaper) null else presetFor(appearance.presetId).id) {
            onChange(appearance.choosePreset(it))
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surfaceContainerHigh)
                .toggleable(value = wallpaper, enabled = wallpaperSupported, role = Role.Checkbox,
                    onValueChange = { onChange(appearance.copy(dynamic = it)) })
                .defaultMinSize(minHeight = 62.dp).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("系统动态配色", style = MaterialTheme.typography.titleSmall)
                Text(if (wallpaperSupported) "使用系统从壁纸生成的颜色" else "需要 Android 12 或更新版本",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Checkbox(wallpaper, onCheckedChange = null, enabled = wallpaperSupported)
        }
    }
}

@Composable
private fun ColorStylePicker(
    selected: JournalColorStyle,
    enabled: Boolean,
    hint: String?,
    onSelect: (JournalColorStyle) -> Unit,
) {
    var open by remember(enabled) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    ListItem(
        onClick = { open = true },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { role = Role.Button },
        shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.large),
        colors = ListItemDefaults.colors(
            containerColor = colors.surfaceContainerHigh,
            disabledContainerColor = colors.surfaceContainer,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp),
        trailingContent = { Icon(painterResource(R.drawable.ic_forward), null, Modifier.rotate(90f)) },
    ) {
        Column {
            Text("配色算法", style = MaterialTheme.typography.bodySmall,
                color = if (enabled) colors.onSurfaceVariant else LocalContentColor.current)
            Text(selected.label, style = MaterialTheme.typography.bodyLarge)
        }
    }

    if (open && enabled) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        var closing by remember { mutableStateOf(false) }
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheet,
            containerColor = colors.surfaceContainer, contentColor = colors.onSurface) {
            JournalColorStyleSheetContent(selected) { style ->
                if (!closing) {
                    closing = true
                    if (style != selected) onSelect(style)
                    scope.launch {
                        try {
                            sheet.hide()
                        } finally {
                            if (!sheet.isVisible) open = false
                            else closing = false
                        }
                    }
                }
            }
        }
    }
    if (hint != null) Text(
        hint, Modifier.padding(start = 12.dp, top = 4.dp),
        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
    )
}

internal val JournalColorStyle.description: String
    get() = when (this) {
        JournalColorStyle.TONAL_SPOT -> "柔和均衡"
        JournalColorStyle.NEUTRAL -> "简约低饱和度"
        JournalColorStyle.VIBRANT -> "鲜艳饱满"
        JournalColorStyle.EXPRESSIVE -> "大胆的色相搭配"
        JournalColorStyle.FIDELITY -> "保留种子色特征"
        JournalColorStyle.CONTENT -> "协调的种子色搭配"
        JournalColorStyle.RAINBOW -> "多彩搭配与中性背景"
        JournalColorStyle.FRUIT_SALAD -> "活泼的色相碰撞"
    }

@Composable
internal fun JournalColorStyleSheetContent(
    selected: JournalColorStyle,
    onSelect: (JournalColorStyle) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp)) {
        Text(
            "配色算法", Modifier.padding(start = 2.dp, bottom = 12.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .selectableGroup().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            JournalColorStyle.entries.forEachIndexed { index, style ->
                val checked = selected == style
                val outer = 20.dp
                val inner = 12.dp
                val top = if (index == 0) outer else inner
                val bottom = if (index == JournalColorStyle.entries.lastIndex) outer else inner
                SegmentedListItem(
                    selected = checked,
                    onClick = { onSelect(style) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).semantics { role = Role.RadioButton },
                    shapes = ListItemDefaults.segmentedShapes(index, JournalColorStyle.entries.size)
                        .copy(selectedShape = RoundedCornerShape(top, top, bottom, bottom)),
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                        supportingContentColor = colors.onSurfaceVariant,
                        selectedContainerColor = colors.primaryContainer,
                        selectedContentColor = colors.onPrimaryContainer,
                        selectedSupportingContentColor = colors.onPrimaryContainer,
                        selectedTrailingContentColor = colors.onPrimaryContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    supportingContent = { Text(style.description, style = MaterialTheme.typography.bodySmall) },
                    trailingContent = if (checked) {
                        { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp)) }
                    } else null,
                ) { Text(style.label, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

@Composable
private fun DisplayMode(selected: JournalDisplayMode, onSelect: (JournalDisplayMode) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        JournalDisplayMode.entries.forEachIndexed { index, mode ->
            FilledTonalToggleButton(
                checked = mode == selected,
                onCheckedChange = { onSelect(mode) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    JournalDisplayMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier.weight(if (index == 0) 1.35f else 1f).semantics { role = Role.RadioButton },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp),
            ) { Text(mode.label) }
        }
    }
}

@Composable
private fun AppearancePreview() {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(colors.surfaceContainer)
            .clearAndSetSemantics { contentDescription = "实时主题预览：示例日记、选中标签与写一篇按钮" }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("日记", Modifier.weight(1f), style = MaterialTheme.typography.titleLargeEmphasized)
            Text("实时预览", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Box(Modifier.clip(MaterialTheme.shapes.small).background(colors.secondaryContainer).padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text("全部", style = MaterialTheme.typography.labelMedium, color = colors.onSecondaryContainer)
        }
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surfaceContainerHigh).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("冬日的一点感想", style = MaterialTheme.typography.titleSmall)
                Text("今天也是平凡的一天。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Text("10 日", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Box(Modifier.align(Alignment.End).clip(MaterialTheme.shapes.large).background(colors.primary)
            .padding(horizontal = 13.dp, vertical = 6.dp)) {
            Text("写一篇", style = MaterialTheme.typography.labelLarge, color = colors.onPrimary)
        }
    }
}

@Composable
private fun PresetGrid(dark: Boolean, style: JournalColorStyle, selectedId: String?, onSelect: (String) -> Unit) {
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = when {
            maxWidth >= 300.dp && scale <= 1.35f -> 5
            maxWidth >= 248.dp && scale <= 1.65f -> 4
            maxWidth >= 202.dp -> 3
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            journalPresets.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { preset ->
                        PaletteOption(preset, dark, style, preset.id == selectedId, Modifier.weight(1f)) { onSelect(preset.id) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PaletteOption(preset: JournalPreset, dark: Boolean, style: JournalColorStyle, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scheme = preset.colors(dark, style)
    val swatches = listOf(scheme.primary, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainerHigh)
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .defaultMinSize(minHeight = 68.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(36.dp).clip(CircleShape)) {
                val half = Size(size.width / 2, size.height / 2)
                swatches.forEachIndexed { i, color ->
                    drawRect(color, Offset((i % 2) * half.width, (i / 2) * half.height), half)
                }
            }
            if (selected) {
                Canvas(Modifier.matchParentSize()) { drawCircle(colors.primary, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx())) }
                Box(Modifier.size(18.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(13.dp), tint = colors.onPrimary)
                }
            }
        }
        Text(preset.label, style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant)
    }
}
