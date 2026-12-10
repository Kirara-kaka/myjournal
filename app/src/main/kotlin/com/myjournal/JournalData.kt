package com.myjournal

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.util.UUID

data class JournalEntry(
    val id: String,
    val date: LocalDate,
    val title: String,
    val body: String,
    val tags: Set<String>,
    val createdAt: Long,
) {
    val isBlank get() = title.isBlank() && body.isBlank()
    val displayTitle get() = title.trim().ifBlank {
        body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(64).orEmpty()
    }
    companion object {
        fun draft(date: LocalDate = LocalDate.now()) =
            JournalEntry(UUID.randomUUID().toString(), date, "", "", emptySet(), System.currentTimeMillis())
    }
}

enum class JournalDisplayMode(val key: String, val label: String) {
    SYSTEM("system", "跟随系统"), LIGHT("light", "浅色"), DARK("dark", "深色");

    fun isDark(systemDark: Boolean) = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class JournalAppearance(
    val mode: JournalDisplayMode = JournalDisplayMode.SYSTEM,
    val presetId: String = "moss",
    val dynamic: Boolean = false,
) {
    fun useWallpaper(supported: Boolean) = dynamic && supported
    fun choosePreset(id: String) = copy(presetId = id, dynamic = false)
}

data class JournalState(
    val entries: List<JournalEntry> = emptyList(),
    val tags: Set<String> = emptySet(),
    val newDraft: JournalEntry? = null,
    val edits: Map<String, JournalEntry> = emptyMap(),
    val appearance: JournalAppearance = JournalAppearance(),
) {
    fun saved(e: JournalEntry): JournalState {
        require(!e.isBlank)
        return copy(
            entries = entries.filterNot { it.id == e.id } + e,
            tags = tags + e.tags,
            newDraft = newDraft?.takeUnless { it.id == e.id },
            edits = edits - e.id,
        )
    }

    fun withDraft(e: JournalEntry, original: JournalEntry?): JournalState =
        if (original == null) copy(newDraft = e.takeUnless { it.isBlank })
        else copy(edits = if (e == original) edits - e.id else edits + (e.id to e))

    fun deleted(id: String) = copy(entries = entries.filterNot { it.id == id }, edits = edits - id)

    fun replaceTag(from: String, to: String?): JournalState {
        fun change(e: JournalEntry): JournalEntry =
            if (from !in e.tags) e else e.copy(tags = (e.tags - from) + listOfNotNull(to))
        return copy(
            tags = (tags - from) + listOfNotNull(to),
            entries = entries.map(::change),
            newDraft = newDraft?.let(::change),
            edits = edits.mapValues { change(it.value) },
        )
    }

    fun orderedEntries() = entries.sortedWith(
        compareByDescending<JournalEntry> { it.date }.thenByDescending { it.createdAt }.thenBy { it.id }
    )
}

fun buildMarkdown(entries: List<JournalEntry>): String = buildString {
    appendLine("# 日记")
    entries.forEach { e ->
        val name = e.displayTitle.ifBlank { "日记" }.replace("\r", "").replace("\n", " ").replace("#", "\\#")
        appendLine()
        appendLine("## " + name)
        appendLine()
        appendLine(e.date.toString())
        if (e.tags.isNotEmpty()) appendLine(e.tags.joinToString(" · ") { "#$it" })
        appendLine()
        appendLine(e.body.trimEnd())
    }
}

class JournalStore(private val file: File) {
    @Synchronized fun read(): JournalState {
        if (!file.exists()) return JournalState()
        val doc = JSONObject(file.readText())
        check(doc.getInt("version") == 1) { "Unsupported data version" }
        val edits = doc.getJSONArray("edits").objects { it.entry() }.associateBy { it.id }
        return JournalState(
            entries = doc.getJSONArray("entries").objects { it.entry() },
            tags = doc.getJSONArray("tags").strings(),
            newDraft = doc.optJSONObject("newDraft")?.entry(),
            edits = edits,
            appearance = JournalAppearance(
                mode = JournalDisplayMode.fromKey(doc.optString("displayMode")),
                presetId = doc.optString("colorPreset", "moss"),
                dynamic = doc.optBoolean("dynamic"),
            ),
        )
    }

    @Synchronized fun write(data: JournalState) {
        val doc = JSONObject().put("version", 1)
            .put("entries", JSONArray(data.entries.map { it.encode() }))
            .put("tags", JSONArray(data.tags.toList()))
            .put("newDraft", data.newDraft?.encode() ?: JSONObject.NULL)
            .put("edits", JSONArray(data.edits.values.map { it.encode() }))
            .put("dynamic", data.appearance.dynamic)
            .put("displayMode", data.appearance.mode.key)
            .put("colorPreset", data.appearance.presetId)
        val temp = File(file.absoluteFile.parentFile, file.name + ".tmp")
        FileOutputStream(temp).use { stream ->
            stream.write(doc.toString().toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun JournalEntry.encode() = JSONObject().put("id", id).put("date", date.toString())
        .put("title", title).put("body", body).put("tags", JSONArray(tags.toList())).put("createdAt", createdAt)

    private fun JSONObject.entry() = JournalEntry(getString("id"), LocalDate.parse(getString("date")),
        getString("title"), getString("body"), getJSONArray("tags").strings(), getLong("createdAt"))

    private fun JSONArray.strings() = (0 until length()).map { getString(it) }.toSet()
    private fun <T> JSONArray.objects(mapper: (JSONObject) -> T): List<T> =
        (0 until length()).map { mapper(getJSONObject(it)) }
}
