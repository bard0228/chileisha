package com.chileisha.diet.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class PendingQueueRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()
    private val queueFile: File by lazy { File(context.filesDir, "pending_queue.json") }

    private val _entries = MutableStateFlow<List<PendingEntry>>(emptyList())
    val entries: StateFlow<List<PendingEntry>> = _entries.asStateFlow()

    suspend fun loadFromDisk() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val raw = readFromDisk()
            val pruned = pruneWithCleanup(raw)
            if (pruned.size != raw.size) {
                writeToDisk(pruned)
            } else {
                _entries.value = pruned
            }
        }
    }

    private fun readFromDisk(): List<PendingEntry> {
        if (!queueFile.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<PendingEntry>>(queueFile.readText())
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(list: List<PendingEntry>) {
        queueFile.writeText(json.encodeToString(list))
        _entries.value = list
    }

    private fun pruneWithCleanup(list: List<PendingEntry>): List<PendingEntry> {
        val kept = QueueRetentionPolicy.prune(list)
        val keptIds = kept.map { it.id }.toSet()
        list.filter { it.id !in keptIds }.forEach { expired ->
            expired.photoPaths.forEach { path -> runCatching { File(path).delete() } }
        }
        return kept
    }

    suspend fun enqueue(entry: PendingEntry) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = pruneWithCleanup(readFromDisk()).toMutableList()
            current.add(0, entry)
            writeToDisk(current)
        }
    }

    suspend fun getById(id: String): PendingEntry? = withContext(Dispatchers.IO) {
        mutex.withLock {
            readFromDisk().firstOrNull { it.id == id }
        }
    }

    suspend fun updateStatus(id: String, status: String, errorMessage: String? = null) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = readFromDisk().map {
                if (it.id == id) it.copy(status = status, errorMessage = errorMessage) else it
            }
            writeToDisk(updated)
        }
    }

    suspend fun markCompleted(
        id: String,
        writtenItemNames: List<String>,
        uploadedPhotoIds: List<String>,
        summaryText: String,
        analyzedGroups: List<MealGroupResult> = emptyList()
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            val updated = readFromDisk().map {
                if (it.id == id) {
                    it.copy(
                        status = PendingEntry.STATUS_COMPLETED,
                        errorMessage = null,
                        completedAtMillis = now,
                        writtenItemNames = writtenItemNames,
                        uploadedPhotoIds = uploadedPhotoIds,
                        summaryText = summaryText,
                        analyzedGroups = analyzedGroups,
                        replacePreviousOnResend = false
                    )
                } else it
            }
            writeToDisk(pruneWithCleanup(updated))
        }
    }

    suspend fun updateForResend(
        id: String,
        newText: String,
        newPhotoPaths: List<String>,
        replaceCloudPrevious: Boolean
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = readFromDisk().map {
                if (it.id == id) {
                    it.copy(
                        textInput = newText,
                        photoPaths = newPhotoPaths,
                        presetId = null,
                        matchedHistoryItem = null,
                        status = PendingEntry.STATUS_PENDING,
                        errorMessage = null,
                        replacePreviousOnResend = replaceCloudPrevious || it.writtenItemNames.isNotEmpty() || it.uploadedPhotoIds.isNotEmpty()
                    )
                } else it
            }
            writeToDisk(updated)
        }
    }

    suspend fun remove(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val entry = readFromDisk().firstOrNull { it.id == id }
            entry?.photoPaths?.forEach { path ->
                runCatching { File(path).delete() }
            }
            val filtered = readFromDisk().filterNot { it.id == id }
            writeToDisk(filtered)
        }
    }
}
