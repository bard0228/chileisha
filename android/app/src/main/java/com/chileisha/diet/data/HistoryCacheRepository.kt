package com.chileisha.diet.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object HistoryMatcher {
    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeKey(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), "")

    fun parseRowsToRecentItems(rawJson: String): List<DietItem> {
        val root = json.parseToJsonElement(rawJson)
        if (root !is JsonArray) return emptyList()

        val seen = LinkedHashMap<String, DietItem>()
        for (i in root.size - 1 downTo 0) {
            val row = root[i] as? JsonArray ?: continue
            if (row.size < 9) continue
            val name = row[2].asStringSafe().trim()
            if (name.isBlank()) continue
            val amount = row[3].asStringSafe().trim()
            val item = DietItem(
                name = name,
                amount = amount,
                kcal = row[4].asDoubleSafe(),
                carb = row[5].asDoubleSafe(),
                protein = row[6].asDoubleSafe(),
                fat = row[7].asDoubleSafe(),
                sodium = row[8].asDoubleSafe(),
                note = if (row.size > 9) row[9].asStringSafe().trim() else ""
            )
            val key = "${normalizeKey(name)}|${normalizeKey(amount)}"
            if (!seen.containsKey(key)) {
                seen[key] = item
            }
        }
        return seen.values.toList()
    }

    fun suggest(items: List<DietItem>, query: String, limit: Int = 8): List<DietItem> {
        val q = normalizeKey(query)
        if (q.isEmpty()) return emptyList()
        val startsWith = mutableListOf<DietItem>()
        val contains = mutableListOf<DietItem>()
        for (item in items) {
            val full = normalizeKey("${item.name}${item.amount}")
            val nameOnly = normalizeKey(item.name)
            when {
                nameOnly.startsWith(q) || full.startsWith(q) -> startsWith.add(item)
                nameOnly.contains(q) || full.contains(q) -> contains.add(item)
            }
            if (startsWith.size >= limit) break
        }
        return (startsWith + contains).take(limit)
    }

    fun findExact(items: List<DietItem>, query: String): DietItem? {
        val q = normalizeKey(query)
        if (q.isEmpty()) return null
        return items.firstOrNull { item ->
            normalizeKey(item.name) == q || normalizeKey("${item.name}${item.amount}") == q
        }
    }

    private fun JsonElement.asStringSafe(): String =
        runCatching { jsonPrimitive.content }.getOrDefault("")

    private fun JsonElement.asDoubleSafe(): Double =
        runCatching { jsonPrimitive.doubleOrNull ?: jsonPrimitive.content.toDoubleOrNull() ?: 0.0 }
            .getOrDefault(0.0)
}

class HistoryCacheRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val cacheFile: File by lazy { File(context.filesDir, "history_cache.json") }
    private val _items = MutableStateFlow<List<DietItem>>(emptyList())
    val items: StateFlow<List<DietItem>> = _items.asStateFlow()

    suspend fun loadLocalCache() = withContext(Dispatchers.IO) {
        if (cacheFile.exists()) {
            runCatching {
                val decoded = json.decodeFromString<List<DietItem>>(cacheFile.readText())
                _items.value = decoded
            }
        }
    }

    suspend fun refreshFromGas(gasUrl: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(gasUrl).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("讀取歷史失敗 HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val parsed = HistoryMatcher.parseRowsToRecentItems(body)
                _items.value = parsed
                cacheFile.writeText(json.encodeToString(parsed))
                parsed.size
            }
        }
    }
}
