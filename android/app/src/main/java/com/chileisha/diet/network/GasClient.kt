package com.chileisha.diet.network

import com.chileisha.diet.data.DietItem
import com.chileisha.diet.data.GasPostResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class GasGroupUpload(
    val name: String,
    val photoBase64List: List<String> = emptyList(),
    val items: List<DietItem>
)

class GasClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun ping(gasUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sep = if (gasUrl.contains("?")) "&" else "?"
            val req = Request.Builder().url("${gasUrl.trim()}${sep}action=ping").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("GAS HTTP ${resp.code}")
                val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                if (obj?.get("hasPost")?.jsonPrimitive?.content == "true") {
                    val driveOk = obj["driveAuthorized"]?.jsonPrimitive?.content == "true"
                    if (driveOk) {
                        "GAS 端點正常（v2.2，試算表與 Drive 皆已授權）"
                    } else {
                        "GAS 試算表正常，但 Drive 尚未授權：請到 Apps Script 編輯器選「authorize」按「執行」完成授權"
                    }
                } else {
                    "GAS 有回應，但尚未部署新版 doPost（請先更新 gas/doGet.gs 並重新部署）"
                }
            }
        }
    }

    suspend fun postMeal(
        gasUrl: String,
        secret: String,
        date: String,
        meal: String,
        groups: List<GasGroupUpload>
    ): Result<GasPostResponse> = withContext(Dispatchers.IO) {
        runCatching {
            require(gasUrl.isNotBlank()) { "尚未設定 GAS 網址" }
            require(secret.isNotBlank()) { "尚未設定 GAS Secret" }

            val payload = buildJsonObject {
                put("secret", secret.trim())
                put("date", date)
                put("meal", meal)
                put("groups", buildJsonArray {
                    for (g in groups) {
                        add(buildJsonObject {
                            put("name", g.name)
                            put("photos", buildJsonArray {
                                g.photoBase64List.forEachIndexed { idx, b64 ->
                                    val suffix = if (idx > 0) "_${idx + 1}" else ""
                                    val safeName = g.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                    add(buildJsonObject {
                                        put("filename", "${date}_${meal}_${safeName}${suffix}.jpg")
                                        put("mimeType", "image/jpeg")
                                        put("base64", b64)
                                    })
                                }
                            })
                            put("items", buildJsonArray {
                                for (it in g.items) {
                                    add(buildJsonArray {
                                        add(JsonPrimitive(it.name))
                                        add(JsonPrimitive(it.amount))
                                        add(JsonPrimitive(it.kcal))
                                        add(JsonPrimitive(it.carb))
                                        add(JsonPrimitive(it.protein))
                                        add(JsonPrimitive(it.fat))
                                        add(JsonPrimitive(it.sodium))
                                        add(JsonPrimitive(it.note))
                                    })
                                }
                            })
                        })
                    }
                })
            }

            val req = Request.Builder()
                .url(gasUrl.trim())
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("GAS 寫入失敗 HTTP ${resp.code}")
                val parsed = json.decodeFromString<GasPostResponse>(body)
                if (!parsed.ok) error(parsed.error ?: "GAS 寫入失敗")
                parsed
            }
        }
    }

    suspend fun deleteMeal(
        gasUrl: String,
        secret: String,
        date: String,
        meal: String,
        itemNames: List<String>,
        photoIds: List<String>
    ): Result<GasPostResponse> = withContext(Dispatchers.IO) {
        runCatching {
            require(gasUrl.isNotBlank()) { "尚未設定 GAS 網址" }
            require(secret.isNotBlank()) { "尚未設定 GAS Secret" }

            val payload = buildJsonObject {
                put("secret", secret.trim())
                put("action", "delete")
                put("date", date)
                put("meal", meal)
                put("itemNames", buildJsonArray { itemNames.forEach { add(JsonPrimitive(it)) } })
                put("photoIds", buildJsonArray { photoIds.forEach { add(JsonPrimitive(it)) } })
            }

            val req = Request.Builder()
                .url(gasUrl.trim())
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("GAS 刪除失敗 HTTP ${resp.code}")
                val parsed = json.decodeFromString<GasPostResponse>(body)
                if (!parsed.ok) error(parsed.error ?: "GAS 刪除失敗")
                parsed
            }
        }
    }
}
