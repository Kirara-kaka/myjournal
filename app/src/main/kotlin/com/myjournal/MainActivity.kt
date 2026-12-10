@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.myjournal

import android.os.Bundle
import android.os.Build
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val colors = if (appearance.useWallpaper(Build.VERSION.SDK_INT >= 31)) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else presetFor(appearance.presetId).colors(dark)
    MaterialExpressiveTheme(colorScheme = colors, content = content)
}

private object DiskWriter {
    val queue = Executors.newSingleThreadExecutor()
    val dispatcher = queue.asCoroutineDispatcher()
}

@Composable
private fun JournalRoot(store: JournalStore, setSystemBarContrast: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notices = remember { SnackbarHostState() }
    var data by remember { mutableStateOf<JournalState?>(null) }
    var readError by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf("home") }
    var returnView by remember { mutableStateOf("home") }
    var filter by remember { mutableStateOf<String?>(null) }
    var openId by remember { mutableStateOf<String?>(null) }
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
    val original = snapshot?.entries?.firstOrNull { it.id == openId }
    fun back() {
        if (saving) return
        when (view) {
            "editor" -> { composer = null; view = if (openId != null) "read" else returnView }
            "read" -> { openId = null; view = returnView }
            "review", "settings" -> view = "home"
            "appearance" -> view = "settings"
        }
    }
    BackHandler(view != "home") { back() }
    val appearance = snapshot?.appearance ?: JournalAppearance()
    val dark = appearance.mode.isDark(isSystemInDarkTheme())
    SideEffect { setSystemBarContrast(dark) }
    JournalTheme(dark, appearance) {
        Scaffold(containerColor = MaterialTheme.colorScheme.surface, snackbarHost = { SnackbarHost(notices) }) { padding ->
            val page = Modifier.fillMaxSize().padding(padding).imePadding()
            if (snapshot == null) {
                Box(page.padding(20.dp)) { Text(if (readError) "无法读取日记。原数据未改动。" else "正在打开日记…") }
            } else {
                when (view) {
                    "home" -> JournalHome(
                        entries = snapshot.orderedEntries(), tags = snapshot.tags, filter = filter, modifier = page,
                        onFilter = { filter = it }, onReview = { view = "review" },
                        onWrite = { openId = null; returnView = "home"; composer = snapshot.newDraft ?: JournalEntry.draft(); view = "editor" },
                        onEntry = { openId = it.id; returnView = "home"; view = "read" },
                        onSettings = { view = "settings" },
                    )
                    "settings" -> JournalSettings(
                        appearance = appearance, wallpaperSupported = Build.VERSION.SDK_INT >= 31,
                        canExport = snapshot.entries.isNotEmpty(), modifier = page, onBack = ::back,
                        onAppearance = { view = "appearance" },
                        onExport = { exporter.launch("myjournal-${LocalDate.now()}.md") },
                    )
                    "appearance" -> JournalAppearanceScreen(
                        appearance = appearance, dark = dark, wallpaperSupported = Build.VERSION.SDK_INT >= 31,
                        modifier = page, onBack = ::back,
                        onChange = { persist((data ?: snapshot).copy(appearance = it)) },
                    )
                    "review" -> JournalReview(snapshot.orderedEntries(), month, selectedDate, page,
                        onBack = ::back, onMonth = { month = it; selectedDate = it.atDay(1) },
                        onSelect = { selectedDate = it }, onEntry = { openId = it.id; returnView = "review"; view = "read" })
                    "read" -> original?.let { entry ->
                        JournalRead(entry, snapshot.edits.containsKey(entry.id), page, ::back,
                            onEdit = { composer = snapshot.edits[entry.id] ?: entry; view = "editor" },
                            onDelete = { requestDelete = true })
                    }
                    "editor" -> composer?.let { entry ->
                        fun update(e: JournalEntry) {
                            if (saving) return
                            composer = e
                            persist((data ?: snapshot).withDraft(e, original))
                        }
                        JournalEditor(entry, snapshot.tags, page, ::back, ::update,
                            onSave = {
                                if (!entry.isBlank && !saving) {
                                    val next = (data ?: snapshot).saved(entry)
                                    saving = true
                                    scope.launch {
                                        val saved = withContext(DiskWriter.dispatcher) { runCatching { store.write(next) } }
                                        saving = false
                                        if (saved.isSuccess) {
                                            data = next
                                            filter = null
                                            composer = null
                                            view = if (openId != null) "read" else "home"
                                        } else notices.showSnackbar("没有保存成功，请检查存储空间后重试")
                                    }
                                }
                            },
                            onNewTag = { tag -> persist((data ?: snapshot).copy(tags = (data ?: snapshot).tags + tag)) },
                            onReplaceTag = { from, to ->
                                val updated = (data ?: snapshot).replaceTag(from, to)
                                if (filter == from) filter = to
                                val tags = if (from in entry.tags) (entry.tags - from) + listOfNotNull(to) else entry.tags
                                val changed = entry.copy(tags = tags)
                                composer = changed
                                persist(updated.withDraft(changed, updated.entries.firstOrNull { it.id == openId }))
                            })
                    }
                }
                if (requestDelete && original != null) {
                    AlertDialog(onDismissRequest = { requestDelete = false }, title = { Text("删除这篇日记？") },
                        text = { Text("正式日记和这篇未保存的修改都会被删除。") },
                        confirmButton = {
                            TextButton(onClick = {
                                persist((data ?: snapshot).deleted(original.id)); requestDelete = false; back()
                            }) { Text("删除") }
                        }, dismissButton = { TextButton(onClick = { requestDelete = false }) { Text("取消") } })
                }
            }
        }
    }
}
