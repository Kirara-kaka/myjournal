@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myjournal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val searchWhitespace = Regex("\\s+")
private fun String.compactForSearch() = trim().replace(searchWhitespace, " ")

internal data class JournalSearchHit(val entry: JournalEntry, val excerpt: String)

/** Search saved titles and bodies, preserving the caller's chronological ordering. */
internal fun searchJournal(entries: List<JournalEntry>, query: String): List<JournalSearchHit> {
    val needle = query.compactForSearch()
    if (needle.isBlank()) return emptyList()
    return entries.mapNotNull { entry ->
        val body = entry.body.compactForSearch()
        val index = body.indexOf(needle, ignoreCase = true)
        if (index < 0 && !entry.title.compactForSearch().contains(needle, ignoreCase = true)) return@mapNotNull null
        val start = (index - 22).coerceAtLeast(0)
        val end = minOf(body.length, maxOf(start + 96, index + needle.length))
        val excerpt = (if (start > 0) "…" else "") + body.substring(start, end) +
            (if (end < body.length) "…" else "")
        JournalSearchHit(entry, excerpt)
    }
}

@Composable
internal fun SearchScreen(
    entries: List<JournalEntry>,
    onBack: () -> Unit,
    onOpenEntry: (JournalEntry) -> Unit,
    modifier: Modifier = Modifier,
    autoOpenKeyboard: Boolean = true,
    initialQuery: String = "",
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var autoFocus by rememberSaveable { mutableStateOf(autoOpenKeyboard) }
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val hits = remember(entries, query) { searchJournal(entries, query) }
    val colors = MaterialTheme.colorScheme

    Column(modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
            CenterAlignedTopAppBar(
                title = { Text("搜索日记") },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = { keyboard?.hide(); onBack() }) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = "返回")
                    }
                },
            )
            TextField(
                value = query, onValueChange = { query = it },
                label = { Text("搜索标题或正文") },
                trailingIcon = if (query.isNotEmpty()) {
                    { TextButton(onClick = { query = "" }) { Text("清除") } }
                } else null,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().focusRequester(requester),
                singleLine = true, shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            )
            when {
                query.isBlank() -> SearchStatus(if (entries.isEmpty()) "还没有可搜索的日记。" else "输入关键词查找日记。")
                hits.isEmpty() -> SearchStatus("没找到匹配的日记。")
                else -> {
                    SearchStatus("找到 ${hits.size} 篇日记")
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(hits, key = { it.entry.id }) { hit ->
                            Card(
                                onClick = { keyboard?.hide(); onOpenEntry(hit.entry) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerHigh),
                            ) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(hit.entry.displayTitle.ifBlank { "日记" }, style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (hit.excerpt.isNotBlank()) {
                                        Text(hit.excerpt, style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    val date = hit.entry.date
                                    Text("${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日",
                                        style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        if (autoFocus) {
            autoFocus = false
            requester.requestFocus()
        }
    }
}

@Composable
private fun SearchStatus(message: String) {
    Text(message, Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
