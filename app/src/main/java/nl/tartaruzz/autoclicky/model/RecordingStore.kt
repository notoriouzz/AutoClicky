/* SPDX-License-Identifier: GPL-3.0-or-later */
package nl.tartaruzz.autoclicky.model

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/** Keeps every recording as one JSON file, in the same format as an export. Nothing is ever removed automatically. */
class RecordingStore(
    private val directory: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val lock = Mutex()
    private val _recordings = MutableStateFlow<List<Recording>?>(null)

    /** Newest first, null until [load] is done. */
    val recordings: StateFlow<List<Recording>?> = _recordings

    fun find(id: String?): Recording? = _recordings.value?.firstOrNull { it.id == id }

    suspend fun load() = change {
        directory.listFiles { file -> file.extension == "json" }.orEmpty()
            // A file that can't be read is skipped but stays on disk.
            .mapNotNull { file -> decode(file.readText())?.takeIf { it.id == file.nameWithoutExtension } }
    }

    @Throws(IOException::class)
    suspend fun save(recording: Recording) = change { current ->
        require(recording.isValid()) { "Invalid recording" }
        write(recording)
        current.filter { it.id != recording.id } + recording
    }

    /** Changes the stored version, so two edits shortly after each other never undo one another. */
    @Throws(IOException::class)
    suspend fun update(id: String, edit: (Recording) -> Recording) = change { current ->
        val changed = current.firstOrNull { it.id == id }?.let(edit)
        if (changed == null || !changed.isValid()) return@change current
        write(changed)
        current.map { if (it.id == id) changed else it }
    }

    suspend fun delete(id: String) = change { current ->
        val file = fileOf(id)
        if (!file.delete() && file.exists()) throw IOException("Can't delete $file")
        current.filter { it.id != id }
    }

    private suspend fun change(block: (List<Recording>) -> List<Recording>) = lock.withLock {
        _recordings.value = withContext(io) { block(_recordings.value.orEmpty()) }.sortedByDescending { it.createdAtMs }
    }

    private fun write(recording: Recording) {
        directory.mkdirs()
        val temporary = File(directory, "${recording.id}.tmp")
        temporary.writeText(encode(recording))
        Files.move(
            temporary.toPath(), fileOf(recording.id).toPath(),
            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE,
        )
    }

    private fun fileOf(id: String) = File(directory, "$id.json")

    companion object {
        /** Larger than any real recording: an hour of non stop swiping is a few megabytes. */
        const val MAX_IMPORT_BYTES = 20 * 1024 * 1024

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun newId(): String = UUID.randomUUID().toString()

        fun encode(recording: Recording): String = json.encodeToString(Recording.serializer(), recording)

        /** Null when the text isn't a playable recording. */
        fun decode(text: String): Recording? =
            try {
                json.decodeFromString(Recording.serializer(), text).takeIf { it.isValid() }
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
