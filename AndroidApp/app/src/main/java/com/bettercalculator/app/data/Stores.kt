package com.bettercalculator.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bettercalculator.app.logic.HistoryEntry
import com.bettercalculator.app.logic.HistoryGrouping
import com.bettercalculator.app.logic.HistorySection
import com.bettercalculator.app.logic.MathNoteProcessor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/** Writes small JSON files in the app's private storage, off the main thread. */
private object JsonFiles {
    private val writer = Executors.newSingleThreadExecutor()

    fun read(context: Context, name: String): JSONArray? {
        val file = File(context.filesDir, name)
        if (!file.exists()) return null
        return runCatching { JSONArray(file.readText()) }.getOrNull()
    }

    fun write(context: Context, name: String, data: JSONArray) {
        val text = data.toString()
        val dir = context.filesDir
        writer.execute {
            runCatching {
                val tmp = File(dir, "$name.tmp")
                tmp.writeText(text)
                tmp.renameTo(File(dir, name))
            }
        }
    }
}

// MARK: - History

class HistoryStore(private val context: Context) {
    var entries by mutableStateOf(load())
        private set

    val sections: List<HistorySection> get() = HistoryGrouping.group(entries)

    fun add(expression: String, result: String, value: Double) {
        entries = (listOf(HistoryEntry(expression = expression, result = result, value = value, timestamp = System.currentTimeMillis())) + entries)
            .take(MAX_ENTRIES)
        save()
    }

    fun delete(ids: Set<String>) {
        entries = entries.filterNot { it.id in ids }
        save()
    }

    fun clearAll() {
        entries = emptyList()
        save()
    }

    private fun load(): List<HistoryEntry> {
        val array = JsonFiles.read(context, FILE) ?: return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            HistoryEntry(
                id = o.optString("id", UUID.randomUUID().toString()),
                expression = o.optString("expression"),
                result = o.optString("result"),
                value = o.optDouble("value", 0.0),
                timestamp = o.optLong("timestamp"),
            )
        }
    }

    private fun save() {
        val array = JSONArray()
        entries.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("expression", it.expression)
                put("result", it.result)
                put("value", if (it.value.isFinite()) it.value else 0.0)
                put("timestamp", it.timestamp)
            })
        }
        JsonFiles.write(context, FILE, array)
    }

    private companion object {
        const val FILE = "history.json"
        const val MAX_ENTRIES = 1000
    }
}

// MARK: - Maths Notes

data class Note(
    val id: String = UUID.randomUUID().toString(),
    val body: String,
    val created: Long,
    val modified: Long,
) {
    private val nonEmptyLines: List<String>
        get() = body.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    val title: String get() = nonEmptyLines.firstOrNull() ?: "New Note"
    val preview: String get() = nonEmptyLines.drop(1).firstOrNull() ?: "No additional text"
    val lastResult: String? get() = MathNoteProcessor.results(body).lastOrNull()
    val isBlank: Boolean get() = nonEmptyLines.isEmpty()
}

class NotesStore(private val context: Context) {
    var notes by mutableStateOf(emptyList<Note>())
        private set

    init {
        val saved = JsonFiles.read(context, FILE)
        if (saved != null) {
            notes = (0 until saved.length()).mapNotNull { i ->
                val o = saved.optJSONObject(i) ?: return@mapNotNull null
                Note(o.optString("id"), o.optString("body"), o.optLong("created"), o.optLong("modified"))
            }
        } else {
            notes = listOf(welcomeNote())
            save()
        }
    }

    val sortedNotes: List<Note> get() = notes.sortedByDescending { it.modified }

    fun note(id: String): Note? = notes.firstOrNull { it.id == id }

    fun create(): Note {
        val now = System.currentTimeMillis()
        val note = Note(body = "", created = now, modified = now)
        notes = notes + note
        save()
        return note
    }

    fun update(id: String, body: String) {
        val existing = note(id) ?: return
        if (existing.body == body) return
        notes = notes.map { if (it.id == id) it.copy(body = body, modified = System.currentTimeMillis()) else it }
        save()
    }

    fun delete(id: String) {
        notes = notes.filterNot { it.id == id }
        save()
    }

    fun removeIfBlank(id: String) {
        if (note(id)?.isBlank == true) delete(id)
    }

    private fun save() {
        val array = JSONArray()
        notes.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("body", it.body)
                put("created", it.created)
                put("modified", it.modified)
            })
        }
        JsonFiles.write(context, FILE, array)
    }

    private fun welcomeNote(): Note {
        val now = System.currentTimeMillis()
        return Note(
            body = """
                Welcome to Maths Notes
                Type a sum and finish it with = to see the answer.
                500 × 10 = 5,000
                (1,250 + 750) ÷ 4 = 500
                √144 + 2^3 = 20
                Dinner: £86 + 12.5% = 96.75
                Rent split: 1,850 ÷ 3 = 616.6666667
            """.trimIndent(),
            created = now,
            modified = now,
        )
    }

    private companion object {
        const val FILE = "notes.json"
    }
}
