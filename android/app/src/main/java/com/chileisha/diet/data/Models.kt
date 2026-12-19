package com.chileisha.diet.data

import kotlinx.serialization.Serializable
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class DietItem(
    val name: String,
    val amount: String,
    val kcal: Double,
    val carb: Double,
    val protein: Double,
    val fat: Double,
    val sodium: Double,
    val note: String = ""
)

@Serializable
data class MealGroupResult(
    val name: String,
    val items: List<DietItem>,
    val photoIndexes: List<Int> = emptyList()
)

@Serializable
data class QuickPreset(
    val id: String,
    val label: String,
    val defaultMeal: String = "",
    val items: List<DietItem>
)

@Serializable
data class PendingEntry(
    val id: String,
    val date: String,
    val meal: String,
    val textInput: String = "",
    val photoPaths: List<String> = emptyList(),
    val presetId: String? = null,
    val matchedHistoryItem: DietItem? = null,
    val forceAi: Boolean = false,
    val status: String = STATUS_PENDING,
    val errorMessage: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null,
    val writtenItemNames: List<String> = emptyList(),
    val uploadedPhotoIds: List<String> = emptyList(),
    val summaryText: String? = null,
    val analyzedGroups: List<MealGroupResult> = emptyList(),
    val replacePreviousOnResend: Boolean = false
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_RUNNING = "RUNNING"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_COMPLETED = "COMPLETED"
    }
}

object QueueRetentionPolicy {
    private const val RETENTION_MS = 24L * 3600_000L

    fun prune(entries: List<PendingEntry>, nowMillis: Long = System.currentTimeMillis()): List<PendingEntry> {
        return entries.filter { entry ->
            if (entry.status != PendingEntry.STATUS_COMPLETED) {
                true
            } else {
                val ts = entry.completedAtMillis ?: entry.createdAtMillis
                (nowMillis - ts) <= RETENTION_MS
            }
        }
    }
}

@Serializable
data class NutrientsSummary(
    val kcal: Double = 0.0,
    val carb: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val sodium: Double = 0.0
)

@Serializable
data class GasPostResponse(
    val ok: Boolean,
    val error: String? = null,
    val writtenRange: String? = null,
    val rowCount: Int? = null,
    val writtenItemNames: List<String> = emptyList(),
    val uploadedPhotoIds: List<String> = emptyList(),
    val deletedRows: Int? = null,
    val trashedPhotoCount: Int? = null,
    val totals: NutrientsSummary? = null,
    val goals: NutrientsSummary? = null,
    val remaining: NutrientsSummary? = null
)

data class AppSettings(
    val geminiApiKey: String = "",
    val modelName: String = DEFAULT_MODEL_NAME,
    val thinkingLevel: String = THINKING_AUTO,
    val desiredThinkingLevel: String = thinkingLevel,
    val gasUrl: String = DEFAULT_GAS_URL,
    val gasSecret: String = "",
    val ongoingNotificationEnabled: Boolean = false,
    val customRules: String = DEFAULT_CUSTOM_RULES,
    val quickPresets: List<QuickPreset> = defaultQuickPresets()
) {
    companion object {
        const val DEFAULT_MODEL_NAME = "gemini-2.5-flash"
        const val DEFAULT_GAS_URL =
            "https://script.google.com/macros/s/AKfycbyXZIpcM41Lu-BZIp_O1giD99sOpipcCH2vdUAuQi9uq7_P74-VGIJrPGwrG9q-nZu5YQ/exec"
        const val STATS_URL = "https://chileisha-bard.web.app"

        const val THINKING_AUTO = "auto"
        val THINKING_TIERS = ThinkingTierPolicy.THINKING_TIERS
        val THINKING_OPTIONS = listOf(THINKING_AUTO) + THINKING_TIERS

        const val DEFAULT_CUSTOM_RULES = """1. 像牛當豬：我不吃牛肉，外觀疑似牛肉或絞肉一律判定為豬肉。
2. 獨立分列與完整營養素：嚴禁合併一整份便當，必須逐項拆解（白飯/主菜/配菜各自克數），推估 kcal、碳水 g、蛋白質 g、脂肪 g、鈉 mg。
3. 常用餐具比例尺：圓形透明玻璃碗（內徑直徑 15cm、高度 6cm），常用於午餐自備便當底層飯菜比例估算。
4. 尊重補充備註（例如去皮、沒沾醬、飯吃一半）。"""
    }
}

data class ThinkingTierClampResult(
    val modelNormalized: String,
    val desiredTier: String,
    val effectiveTier: String,
    val isKnownModel: Boolean,
    val wasAdjusted: Boolean,
    val message: String? = null
)

object ThinkingTierPolicy {
    val THINKING_TIERS = listOf("minimal", "low", "medium", "high", "xhigh")

    val MODEL_SUPPORTED_TIERS: List<Pair<String, List<String>>> = listOf(
        "gemini-helium" to listOf("minimal", "low", "medium", "high", "xhigh"),
        "gemini-3.8-flash" to listOf("low", "medium", "high"),
        "gemini-4-hydrogen" to listOf("low", "medium", "high")
    )

    fun normalizeModel(raw: String): String = raw.trim().lowercase()

    fun normalizeTier(raw: String): String = raw.trim().lowercase()

    fun supportedTiersFor(modelName: String): List<String>? {
        val norm = normalizeModel(modelName)
        if (norm.isEmpty()) return null
        return MODEL_SUPPORTED_TIERS.firstOrNull { (prefix, _) ->
            norm.startsWith(prefix)
        }?.second
    }

    fun pickNearestSupported(desiredTier: String, supportedTiers: List<String>): String? {
        val desiredNorm = normalizeTier(desiredTier)
        val desiredIdx = THINKING_TIERS.indexOf(desiredNorm)
        if (desiredIdx < 0) return null

        val supportedIndices = supportedTiers.mapNotNull { tier ->
            val idx = THINKING_TIERS.indexOf(normalizeTier(tier))
            if (idx >= 0) idx to THINKING_TIERS[idx] else null
        }.sortedBy { it.first }

        // On equal distance, lower index (downgrade) wins for conservative cost control.
        return supportedIndices.minWithOrNull(
            compareBy<Pair<Int, String>>(
                { kotlin.math.abs(it.first - desiredIdx) },
                { it.first }
            )
        )?.second
    }

    fun clamp(modelName: String, desiredTierRaw: String): ThinkingTierClampResult {
        val modelNorm = normalizeModel(modelName)
        val desiredNorm = normalizeTier(desiredTierRaw).ifBlank { AppSettings.THINKING_AUTO }
        val supported = supportedTiersFor(modelNorm)

        if (supported == null) {
            return ThinkingTierClampResult(
                modelNormalized = modelNorm,
                desiredTier = desiredNorm,
                effectiveTier = desiredNorm,
                isKnownModel = false,
                wasAdjusted = false,
                message = if (modelNorm.isNotEmpty()) "未收錄此模型檔位表，將以伺服器驗證為準" else null
            )
        }

        if (desiredNorm == AppSettings.THINKING_AUTO || desiredNorm in supported) {
            return ThinkingTierClampResult(
                modelNormalized = modelNorm,
                desiredTier = desiredNorm,
                effectiveTier = desiredNorm,
                isKnownModel = true,
                wasAdjusted = false,
                message = null
            )
        }

        val nearest = pickNearestSupported(desiredNorm, supported)
            ?: return ThinkingTierClampResult(
                modelNormalized = modelNorm,
                desiredTier = desiredNorm,
                effectiveTier = desiredNorm,
                isKnownModel = true,
                wasAdjusted = false,
                message = "自訂思考檔位「$desiredNorm」未在預設清單內，將以伺服器驗證為準"
            )

        return ThinkingTierClampResult(
            modelNormalized = modelNorm,
            desiredTier = desiredNorm,
            effectiveTier = nearest,
            isKnownModel = true,
            wasAdjusted = true,
            message = "$modelNorm 不支援 $desiredNorm，已自動調整為 $nearest"
        )
    }
}

object TaiwanTime {
    private val zone = ZoneId.of("Asia/Taipei")
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun todayDate(): String = ZonedDateTime.now(zone).format(dateFmt)

    fun defaultMealNow(): String {
        val hour = ZonedDateTime.now(zone).hour
        return when (hour) {
            in 5..10 -> "早餐"
            in 11..15 -> "午餐"
            in 16..21 -> "晚餐"
            else -> "點心"
        }
    }
}

fun defaultQuickPresets(): List<QuickPreset> {
    val baseItems = listOf(
        DietItem("水煮全蛋", "50g", 72.0, 0.4, 6.3, 4.8, 70.0),
        DietItem("水煮蛋白", "70g", 35.0, 0.5, 7.5, 0.1, 115.0),
        DietItem("蘋果", "80g", 42.0, 11.0, 0.2, 0.1, 1.0),
        DietItem("芭樂", "80g", 33.0, 8.0, 0.6, 0.4, 2.0),
        DietItem("藍莓", "30g", 17.0, 4.3, 0.2, 0.1, 0.0),
        DietItem("無糖無脂優格", "150g", 89.0, 7.95, 14.1, 0.0, 0.0)
    )
    return listOf(
        QuickPreset(
            id = "oatmeal",
            label = "燕麥餐",
            defaultMeal = "早餐",
            items = baseItems + DietItem("桂格有機大燕麥片", "46g", 172.0, 30.7, 5.9, 1.2, 0.0)
        ),
        QuickPreset(
            id = "regular",
            label = "一般餐",
            defaultMeal = "早餐",
            items = baseItems
        ),
        QuickPreset(
            id = "sesame",
            label = "芝麻餐",
            defaultMeal = "早餐",
            items = baseItems + DietItem("有機黑芝麻粉", "10g", 59.0, 2.2, 2.0, 5.2, 1.0)
        ),
        QuickPreset(
            id = "shrimp_43",
            label = "水煮蝦仁 43g",
            defaultMeal = "",
            items = listOf(DietItem("水煮蝦仁", "43g", 43.0, 0.0, 9.2, 0.5, 98.0))
        ),
        QuickPreset(
            id = "anchovy_20",
            label = "小魚乾 20g",
            defaultMeal = "",
            items = listOf(DietItem("小魚乾", "20g", 72.2, 4.8, 11.0, 1.0, 265.4))
        )
    )
}
