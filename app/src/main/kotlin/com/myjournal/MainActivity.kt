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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
        setContent { JournalRoot(store) }
    }
}

@Composable
fun JournalTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        dynamic && Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = Color(0xffafd5b8), onPrimary = Color(0xff173824),
            surface = Color(0xff161f19), onSurface = Color(0xffe1ebe2),
            onSurfaceVariant = Color(0xffb5c5b8), surfaceContainer = Color(0xff24332a),
            surfaceContainerHigh = Color(0xff2a3d30), secondaryContainer = Color(0xff365140),
            onSecondaryContainer = Color(0xffdceee0),
        )
        else -> lightColorScheme(
            primary = Color(0xff355a45), onPrimary = Color.White,
            surface = Color(0xfff3f6ee), onSurface = Color(0xff1b2a20),
            onSurfaceVariant = Color(0xff465a4c), surfaceContainer = Color(0xffe6eee2),
            surfaceContainerHigh = Color(0xffdce8d9), secondaryContainer = Color(0xffd7ead8),
            onSecondaryContainer = Color(0xff183925),
        )
    }
    MaterialExpressiveTheme(colorScheme = colors, content = content)
}

private object DiskWriter {
    val queue = Executors.newSingleThreadExecutor()
    val dispatcher = queue.asCoroutineDispatcher()
}

@Composable
private fun JournalRoot(store: JournalStore) {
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
    var themePanel by remember { mutableStateOf(false) }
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
            "review" -> view = "home"
        }
    }
    BackHandler(view != "home") { back() }
    JournalTheme(dynamic = snapshot?.dynamic == true) {
        Scaffold(snackbarHost = { SnackbarHost(notices) }) { padding ->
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
                        onExport = { exporter.launch("myjournal-${LocalDate.now()}.md") },
                        onTheme = { themePanel = true },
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
                if (themePanel) {
                    AlertDialog(onDismissRequest = { themePanel = false }, title = { Text("主题") },
                        text = {
                            Column {
                                Text("明暗随系统")
                                if (Build.VERSION.SDK_INT >= 31) {
                                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("跟随系统配色", Modifier.padding(top = 10.dp))
                                        Switch(checked = snapshot.dynamic, onCheckedChange = { persist((data ?: snapshot).copy(dynamic = it)) })
                                    }
                                } else Text("此设备使用固定配色。")
                            }
                        }, confirmButton = { TextButton(onClick = { themePanel = false }) { Text("完成") } })
                }
            }
        }
    }
}
