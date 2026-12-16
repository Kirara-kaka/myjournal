@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myjournal

import android.animation.ValueAnimator
import android.os.Bundle
import android.os.Build
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = JournalStore(File(filesDir, "journal-v1.json"))
        setContent {
            JournalRoot(store) { dark ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
    }
}

@Composable
fun JournalTheme(
    dark: Boolean = isSystemInDarkTheme(),
    appearance: JournalAppearance = JournalAppearance(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = remember(context, configuration, dark, appearance) {
        if (appearance.useWallpaper(Build.VERSION.SDK_INT >= 31)) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else presetFor(appearance.presetId).colors(dark, appearance.colorStyle)
    }
    CompositionLocalProvider(LocalJournalDark provides dark) {
        MaterialExpressiveTheme(colorScheme = animatedJournalColors(colors), motionScheme = JournalMotionScheme, content = content)
    }
}

private object DiskWriter {
    val queue = Executors.newSingleThreadExecutor()
    val dispatcher = queue.asCoroutineDispatcher()
}

@Composable
private fun JournalRoot(store: JournalStore, setSystemBarContrast: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val homeList = rememberLazyListState()
    val reviewList = rememberLazyListState()
    val primaryPager = rememberPagerState { 2 }
    val notices = remember { SnackbarHostState() }
    var data by remember { mutableStateOf<JournalState?>(null) }
    var readError by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf(JournalRoute()) }
    var filter by remember { mutableStateOf<String?>(null) }
    var lastRead by remember { mutableStateOf<JournalEntry?>(null) }
    var composer by remember { mutableStateOf<JournalEntry?>(null) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var requestDelete by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(store) {
        runCatching { withContext(DiskWriter.dispatcher) { store.read() } }.onSuccess { data = it }
            .onFailure { readError = true }
    }
    fun persist(next: JournalState) {
        data = next
        DiskWriter.queue.submit {
            runCatching { store.write(next) }.onFailure {
                scope.launch { notices.showSnackbar("写入失败；请检查存储空间后重试") }
            }
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri: Uri? ->
        if (uri != null) {
            val markdown = buildMarkdown(data?.orderedEntries().orEmpty())
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                            .bufferedWriter(Charsets.UTF_8).use { it.write(markdown) }
                    }
                }
                notices.showSnackbar(if (result.isSuccess) "已导出日记" else "导出失败")
            }
        }
    }
    val snapshot = data
    val ordered = remember(snapshot?.entries) { snapshot?.orderedEntries().orEmpty() }
    var presentedEntries by remember(snapshot != null) { mutableStateOf(ordered) }
    LaunchedEffect(ordered) {
        if (presentedEntries != ordered) {
            // Let a returning list lay out its old keys before inserting/removing rows.
            if (ValueAnimator.areAnimatorsEnabled()) {
                withFrameNanos { }
                withFrameNanos { }
            }
            presentedEntries = ordered
        }
    }
    val original = snapshot?.entries?.firstOrNull { it.id == route.entryId }
    fun goBack(source: JournalRoute) {
        if (!saving && route == source) source.parent?.let {
            if (source.page == JournalPage.EDITOR || source.page == JournalPage.SEARCH) {
                keyboard?.hide()
                focus.clearFocus()
            }
            route = it
        }
    }
    val appearance = snapshot?.appearance ?: JournalAppearance()
    val dark = appearance.mode.isDark(isSystemInDarkTheme())
    key(snapshot != null) {
        JournalTheme(dark, appearance) {
            val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.42f
            SideEffect { setSystemBarContrast(!lightBars) }
            Scaffold(containerColor = MaterialTheme.colorScheme.surface, snackbarHost = { SnackbarHost(notices) }) { padding ->
                val page = Modifier.fillMaxSize().padding(padding)
                if (snapshot == null) {
                    Box(page.padding(20.dp)) { Text(if (readError) "无法读取日记。原数据未改动。" else "正在打开日记…") }
                } else {
                    JournalPageHost(route, ::goBack, page, canBack = !saving) { screen, area, sharedTitle ->
                        val screenEntry = snapshot.entries.firstOrNull { it.id == screen.entryId }
                        val back = { goBack(screen) }
                        when (screen.page) {
                            JournalPage.HOME -> JournalPrimaryShell(
                                pager = primaryPager, modifier = area, active = route == screen,
                                onSearch = { route = JournalRoute(JournalPage.SEARCH) },
                                onSettings = { route = JournalRoute(JournalPage.SETTINGS) },
                                onWrite = { composer = snapshot.newDraft ?: JournalEntry.draft(); route = JournalRoute(JournalPage.EDITOR) },
                                home = { body ->
                                    JournalHome(presentedEntries, snapshot.tags, filter, body,
                                        onFilter = { filter = it },
                                        onEntry = { lastRead = it; route = JournalRoute(JournalPage.READ, it.id) },
                                        sharedTitle = sharedTitle, listState = homeList)
                                },
                                review = { body ->
                                    JournalReview(presentedEntries, month, selectedDate, body,
                                        onMonth = { month = it; selectedDate = it.atDay(1) },
                                        onSelect = { selectedDate = it },
                                        onEntry = { lastRead = it; route = JournalRoute(JournalPage.READ, it.id, EntryOrigin.REVIEW) },
                                        listState = reviewList,
                                        active = route == screen && primaryPager.currentPage == 1,
                                        onToday = {
                                            val now = LocalDate.now()
                                            month = YearMonth.from(now)
                                            selectedDate = now
                                        })
                                },
                            )
                            JournalPage.SEARCH -> SearchScreen(ordered, back, { entry ->
                                keyboard?.hide()
                                focus.clearFocus()
                                lastRead = entry
                                route = JournalRoute(JournalPage.READ, entry.id, EntryOrigin.SEARCH)
                            }, area)
                            JournalPage.SETTINGS -> JournalSettings(
                                appearance = appearance, wallpaperSupported = Build.VERSION.SDK_INT >= 31,
                                canExport = snapshot.entries.isNotEmpty(), modifier = area, onBack = back,
                                onAppearance = { route = JournalRoute(JournalPage.APPEARANCE) },
                                onExport = { exporter.launch("myjournal-${LocalDate.now()}.md") },
                            )
                            JournalPage.APPEARANCE -> JournalAppearanceScreen(
                                appearance = appearance, dark = dark, wallpaperSupported = Build.VERSION.SDK_INT >= 31,
                                modifier = area, onBack = back,
                                onChange = { persist((data ?: snapshot).copy(appearance = it)) },
                            )
                            JournalPage.READ -> (screenEntry ?: lastRead?.takeIf { it.id == screen.entryId })?.let { entry ->
                                JournalRead(entry, snapshot.edits.containsKey(entry.id), area, back,
                                    onEdit = { composer = snapshot.edits[entry.id] ?: entry; route = screen.copy(page = JournalPage.EDITOR) },
                                    onDelete = { requestDelete = true }, sharedTitle = sharedTitle(entry), tagColors = snapshot.tagColors)
                            }
                            JournalPage.EDITOR -> composer?.let { entry ->
                                fun update(e: JournalEntry) {
                                    if (saving || route != screen) return
                                    composer = e
                                    persist((data ?: snapshot).withDraft(e, screenEntry))
                                }
                                JournalEditor(entry, snapshot.tags, area.imePadding(), back, ::update,
                                    onSave = {
                                        if (!entry.isBlank && !saving && route == screen) {
                                            val next = (data ?: snapshot).saved(entry)
                                            saving = true
                                            scope.launch {
                                                val saved = withContext(DiskWriter.dispatcher) { runCatching { store.write(next) } }
                                                saving = false
                                                if (saved.isSuccess) {
                                                    data = next
                                                    filter = null
                                                    if (screen.entryId != null) lastRead = entry
                                                    else homeList.requestScrollToItem(0)
                                                    goBack(screen)
                                                } else notices.showSnackbar("没有保存成功，请检查存储空间后重试")
                                            }
                                        }
                                    },
                                    tagColors = snapshot.tagColors,
                                    onNewTag = { tag, color ->
                                        val changed = entry.copy(tags = entry.tags + tag)
                                        composer = changed
                                        persist((data ?: snapshot).addTag(tag, color).withDraft(changed, screenEntry))
                                    },
                                    onReplaceTag = { from, to, color ->
                                        val updated = (data ?: snapshot).replaceTag(from, to, color)
                                        if (filter == from) filter = to
                                        val tags = if (from in entry.tags) (entry.tags - from) + listOfNotNull(to) else entry.tags
                                        val changed = entry.copy(tags = tags)
                                        composer = changed
                                        persist(updated.withDraft(changed, updated.entries.firstOrNull { it.id == screen.entryId }))
                                    })
                            }
                        }
                    }
                    if (requestDelete && original != null) {
                        AlertDialog(onDismissRequest = { requestDelete = false }, title = { Text("删除这篇日记？") },
                            text = { Text("正式日记和这篇未保存的修改都会被删除。") },
                            confirmButton = {
                                TextButton(onClick = {
                                    persist((data ?: snapshot).deleted(original.id)); requestDelete = false; goBack(route)
                                }) { Text("删除") }
                            }, dismissButton = { TextButton(onClick = { requestDelete = false }) { Text("取消") } })
                    }
                }
            }
        }
    }
}
