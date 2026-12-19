package com.chileisha.diet.network

import com.chileisha.diet.data.AppSettings
import com.chileisha.diet.data.DietItem
import com.chileisha.diet.data.MealGroupResult
import com.chileisha.diet.data.ThinkingTierPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
data class GeminiAnalysisPayload(
    val groups: List<MealGroupResult> = emptyList()
)

object GeminiParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun buildMealPrompt(
        customRules: String,
        meal: String,
        userText: String,
        photoCount: Int
    ): String {
        val photoHint = if (photoCount > 0) {
            """
本次共附帶 $photoCount 張照片（編號依序為 0 到 ${photoCount - 1}）。
【極重要・防重複計算規則】
1. 多張照片可能拍攝的是「同一份餐點的不同角度」、「包裝營養成分表＋實體照」，或是「整份餐點 A（內含 B、C）的全貌照，另外再分開特寫拍攝 B 與 C」。
2. 遇到上述情況，必須辨識出它們屬於同一份餐點，合併為 1 個 group，只計算 A（內含 B、C）一次，嚴禁把 B、C 重複計算成多份！除非使用者文字備註明確說明吃了多份。
3. 若一張為包裝營養成分表、另一張為實體食物，營養素請直接以包裝上的「營養成分表」標示數值為準（若無額外備註多份，預設即為 1 份）。
4. 只有當照片明顯是「不同道菜／不同餐點」時，才拆分為多個 groups，並在每個 group 的 "photoIndexes" 填入屬於該組的照片編號陣列（例如合併圖 0、1、2 時填 [0, 1, 2]）。
            """.trimIndent()
        } else {
            "本次為純文字飲食紀錄，請依描述拆解為 1 個或多個合理的 groups。"
        }

        return """
你是一位精準的台灣飲食營養分析師。請根據以下個人規則與輸入內容，拆解本次「$meal」的食材與五大營養素。

【個人規則】
$customRules

【分析核心原則】
1. 圖片與文字合併（聯集不重複）：若圖片中有食物 A、B，而文字備註提到 B、C，最終分析結果必須包含 A、B、C 三者（文字額外提到的 C 不可遺漏，圖片與文字同時提到的 B 不可重複計算）。
2. 實際攝取份量估算：請依照片中食物的實際外觀與剩餘狀態推測可能重量（例如蛋糕杯只剩一半或已吃一半，應估算實際吃下的半份重量，不可照整份估算）；若使用者文字備註有明確提供重量、數量或比例（例如「飯只吃一半」「干貝 5 顆」「鮭魚 120g」），一律以文字備註為主。
3. 餐點名稱命名：每個 group 的 "name" 請給簡短明確的餐點名稱（例如「自製便當」「蝦仁炒飯」「乾煎鮭魚排」）；僅在照片內容過於雜亂、難以歸納名稱時才寫「餐點」。

【補充說明】
$photoHint
${if (userText.isNotBlank()) "使用者文字描述：$userText" else "（無額外文字描述，請直接依圖片分析）"}

【輸出格式規定】
請只輸出純 JSON，結構如下：
{
  "groups": [
    {
      "name": "簡短明確的餐點名稱（例如 自製便當、蝦仁炒飯；內容過於雜亂才寫 餐點）",
      "photoIndexes": [0],
      "items": [
        {
          "name": "單一食材名稱",
          "amount": "估算重量（一律以克數 g 或毫升 ml 表示，例如 90g、100g、250ml，嚴禁省略或只寫 1份）",
          "kcal": 數字,
          "carb": 數字,
          "protein": 數字,
          "fat": 數字,
          "sodium": 數字,
          "note": ""
        }
      ]
    }
  ]
}
        """.trimIndent()
    }

    fun buildRequestJson(
        promptText: String,
        imageBase64List: List<String>,
        thinkingLevel: String,
        expectJson: Boolean
    ): String {
        val parts = buildJsonArray {
            add(buildJsonObject { put("text", promptText) })
            for (b64 in imageBase64List) {
                add(buildJsonObject {
                    put("inlineData", buildJsonObject {
                        put("mimeType", "image/jpeg")
                        put("data", b64)
                    })
                })
            }
        }

        val genConfig = buildJsonObject {
            put("temperature", 0.2)
            if (expectJson) {
                put("responseMimeType", "application/json")
            }
            val normalizedThinking = ThinkingTierPolicy.normalizeTier(thinkingLevel)
            if (normalizedThinking.isNotBlank() && normalizedThinking != AppSettings.THINKING_AUTO) {
                put("thinkingConfig", buildJsonObject {
                    put("thinkingLevel", normalizedThinking)
                })
            }
        }

        val root = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", parts)
                })
            })
            put("generationConfig", genConfig)
        }
        return root.toString()
    }

    fun extractCandidateText(rawResponse: String): String {
        val root = json.parseToJsonElement(rawResponse).jsonObject
        val candidates = root["candidates"]?.jsonArray
            ?: error("Gemini 未回傳 candidates：$rawResponse")
        val first = candidates.firstOrNull()?.jsonObject
            ?: error("Gemini candidates 為空")
        val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray
            ?: error("Gemini 回應缺少 parts")
        return parts.mapNotNull { part ->
            val obj = part.jsonObject
            if (obj["thought"]?.jsonPrimitive?.content == "true") null
            else obj["text"]?.jsonPrimitive?.content
        }.joinToString("\n").trim()
    }

    fun parseAnalysisResponse(rawResponse: String): List<MealGroupResult> {
        val text = extractCandidateText(rawResponse)
        val cleaned = text
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val root = json.parseToJsonElement(cleaned).jsonObject
        val groupsArr = root["groups"]?.jsonArray ?: error("JSON 缺少 groups 欄位")
        return groupsArr.map { gEl ->
            val gObj = gEl.jsonObject
            val gName = gObj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "餐點" }
            val photoIndexes = gObj["photoIndexes"]?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.intOrNull }
                .orEmpty()
            val itemsArr = gObj["items"]?.jsonArray ?: JsonArray(emptyList())
            val items = itemsArr.map { itEl ->
                val itObj = itEl.jsonObject
                DietItem(
                    name = itObj["name"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "食材" },
                    amount = itObj["amount"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "1份" },
                    kcal = itObj.num("kcal"),
                    carb = itObj.num("carb"),
                    protein = itObj.num("protein"),
                    fat = itObj.num("fat"),
                    sodium = itObj.num("sodium"),
                    note = itObj["note"]?.jsonPrimitive?.content?.trim().orEmpty()
                )
            }
            MealGroupResult(name = gName, items = items, photoIndexes = photoIndexes)
        }
    }

    private fun JsonObject.num(key: String): Double {
        val prim = this[key]?.jsonPrimitive ?: return 0.0
        return prim.doubleOrNull ?: prim.content.toDoubleOrNull() ?: 0.0
    }
}

class GeminiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnection(
        apiKey: String,
        modelName: String,
        thinkingLevel: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "請先輸入 Gemini API Key" }
            require(modelName.isNotBlank()) { "請先輸入模型名稱" }

            val clamped = ThinkingTierPolicy.clamp(modelName, thinkingLevel)
            val bodyJson = GeminiParser.buildRequestJson(
                promptText = "Reply with OK only.",
                imageBase64List = emptyList(),
                thinkingLevel = clamped.effectiveTier,
                expectJson = false
            )
            val url =
                "https://generativelanguage.googleapis.com/v1beta/models/${modelName.trim()}:generateContent?key=${apiKey.trim()}"
            val req = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}：${extractApiError(respBody)}")
                }
                val text = GeminiParser.extractCandidateText(respBody)
                val suffix = if (clamped.wasAdjusted) "｜${clamped.message}" else ""
                "連線成功（模型 ${modelName.trim()} 回覆：$text$suffix）"
            }
        }
    }

    suspend fun analyzeMeal(
        apiKey: String,
        modelName: String,
        thinkingLevel: String,
        customRules: String,
        meal: String,
        userText: String,
        imageBase64List: List<String>
    ): Result<List<MealGroupResult>> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "尚未設定 Gemini API Key" }
            require(modelName.isNotBlank()) { "尚未設定模型名稱" }

            val prompt = GeminiParser.buildMealPrompt(
                customRules = customRules,
                meal = meal,
                userText = userText,
                photoCount = imageBase64List.size
            )

            val clamped = ThinkingTierPolicy.clamp(modelName, thinkingLevel)
            val bodyJson = GeminiParser.buildRequestJson(
                promptText = prompt,
                imageBase64List = imageBase64List,
                thinkingLevel = clamped.effectiveTier,
                expectJson = true
            )
            val url =
                "https://generativelanguage.googleapis.com/v1beta/models/${modelName.trim()}:generateContent?key=${apiKey.trim()}"
            val req = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Gemini HTTP ${resp.code}：${extractApiError(respBody)}")
                }
                GeminiParser.parseAnalysisResponse(respBody)
            }
        }
    }

    private fun extractApiError(body: String): String {
        return runCatching {
            val obj = Json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content ?: body.take(200)
        }.getOrDefault(body.take(200))
    }
}
