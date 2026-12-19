package com.chileisha.diet.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.chileisha.diet.ChileishaApp
import com.chileisha.diet.data.HistoryMatcher
import com.chileisha.diet.data.PendingEntry
import com.chileisha.diet.network.GasClient
import com.chileisha.diet.network.GasGroupUpload
import com.chileisha.diet.network.GeminiClient
import com.chileisha.diet.service.NotificationHelper
import com.chileisha.diet.util.ImageCompressor
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

object RetryClassifier {
    private const val MAX_AUTO_RETRIES = 3

    fun shouldRetry(error: Throwable, runAttemptCount: Int): Boolean {
        if (runAttemptCount >= MAX_AUTO_RETRIES) return false
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is UnknownHostException || cur is SocketTimeoutException || cur is ConnectException || cur is IOException) {
                return true
            }
            cur = cur.cause
        }
        return false
    }
}

class MealUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val app = appContext.applicationContext as ChileishaApp
    private val geminiClient = GeminiClient()
    private val gasClient = GasClient()

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo("正在準備飲食紀錄…")
    }

    private fun createForegroundInfo(statusText: String): ForegroundInfo {
        val notif = NotificationHelper.buildProgressNotification(
            context = applicationContext,
            title = "吃了啥背景處理中",
            body = statusText
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(FOREGROUND_NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(FOREGROUND_NOTIF_ID, notif)
        }
    }

    override suspend fun doWork(): Result {
        val entryId = inputData.getString(KEY_ENTRY_ID) ?: return Result.failure()
        val entry = app.pendingRepo.getById(entryId) ?: return Result.success()

        runCatching { setForeground(createForegroundInfo("${entry.meal}｜正在啟動分析…")) }
        app.pendingRepo.updateStatus(entryId, PendingEntry.STATUS_RUNNING, null)

        return try {
            val settings = app.settingsRepo.getCurrentSettings()
            if (entry.replacePreviousOnResend && (entry.writtenItemNames.isNotEmpty() || entry.uploadedPhotoIds.isNotEmpty())) {
                runCatching { setForeground(createForegroundInfo("${entry.meal}｜正在移除雲端舊紀錄…")) }
                gasClient.deleteMeal(
                    gasUrl = settings.gasUrl,
                    secret = settings.gasSecret,
                    date = entry.date,
                    meal = entry.meal,
                    itemNames = entry.writtenItemNames,
                    photoIds = entry.uploadedPhotoIds
                ).getOrThrow()
            }

            val groups = resolveMealGroups(entry, settings)

            runCatching { setForeground(createForegroundInfo("${entry.meal}｜正在寫入試算表與 Drive…")) }
            val postResult = gasClient.postMeal(
                gasUrl = settings.gasUrl,
                secret = settings.gasSecret,
                date = entry.date,
                meal = entry.meal,
                groups = groups
            ).getOrThrow()

            val mealKcal = groups.flatMap { it.items }.sumOf { it.kcal }
            val summaryTitle = "${groups.joinToString("、") { it.name }} · ${fmt(mealKcal)} kcal"
            app.pendingRepo.markCompleted(
                id = entryId,
                writtenItemNames = postResult.writtenItemNames,
                uploadedPhotoIds = postResult.uploadedPhotoIds,
                summaryText = summaryTitle,
                analyzedGroups = groups.map { com.chileisha.diet.data.MealGroupResult(name = it.name, items = it.items) }
            )
            app.historyRepo.refreshFromGas(settings.gasUrl)

            val totals = postResult.totals
            val rem = postResult.remaining
            val remText = if (rem != null) {
                if (rem.kcal >= 0) "剩餘 ${fmt(rem.kcal)} kcal" else "超過 ${fmt(-rem.kcal)} kcal"
            } else ""
            val summaryBody = buildString {
                append("${entry.date} ${entry.meal}｜本餐約 ${fmt(mealKcal)} kcal")
                if (totals != null) {
                    append("\n當日累計 ${fmt(totals.kcal)} kcal（$remText）")
                    append("\n碳 ${fmt(totals.carb)}g・蛋 ${fmt(totals.protein)}g・脂 ${fmt(totals.fat)}g・鈉 ${fmt(totals.sodium)}mg")
                }
            }

            NotificationHelper.notifyResult(
                context = applicationContext,
                idSeed = entryId.hashCode(),
                title = "已入帳：${groups.joinToString("、") { it.name }}",
                body = summaryBody,
                openMainOnTap = true
            )
            Result.success()
        } catch (e: Exception) {
            if (RetryClassifier.shouldRetry(e, runAttemptCount)) {
                val msg = "網路不穩，等待自動重試 (${runAttemptCount + 1}/3)"
                app.pendingRepo.updateStatus(entryId, PendingEntry.STATUS_PENDING, msg)
                NotificationHelper.notifyResult(
                    context = applicationContext,
                    idSeed = entryId.hashCode(),
                    title = "背景入帳暫緩（將自動重試）",
                    body = "${entry.date} ${entry.meal}：$msg",
                    openMainOnTap = true
                )
                return Result.retry()
            }
            val errMsg = e.message ?: "未知錯誤"
            app.pendingRepo.updateStatus(entryId, PendingEntry.STATUS_FAILED, errMsg)
            NotificationHelper.notifyResult(
                context = applicationContext,
                idSeed = entryId.hashCode(),
                title = "入帳失敗（已保留待重試）",
                body = "${entry.date} ${entry.meal}：$errMsg",
                openMainOnTap = true
            )
            Result.failure()
        }
    }

    private suspend fun resolveMealGroups(
        entry: PendingEntry,
        settings: com.chileisha.diet.data.AppSettings
    ): List<GasGroupUpload> {
        if (!entry.presetId.isNullOrBlank()) {
            val preset = settings.quickPresets.firstOrNull { it.id == entry.presetId }
                ?: error("找不到快捷餐設定：${entry.presetId}")
            return listOf(
                GasGroupUpload(
                    name = preset.label,
                    photoBase64List = emptyList(),
                    items = preset.items
                )
            )
        }

        if (entry.matchedHistoryItem != null && !entry.forceAi && entry.photoPaths.isEmpty()) {
            val item = entry.matchedHistoryItem
            return listOf(
                GasGroupUpload(
                    name = item.name,
                    photoBase64List = emptyList(),
                    items = listOf(item)
                )
            )
        }

        if (!entry.forceAi && entry.photoPaths.isEmpty() && entry.textInput.isNotBlank()) {
            app.historyRepo.loadLocalCache()
            val exact = HistoryMatcher.findExact(app.historyRepo.items.value, entry.textInput)
            if (exact != null) {
                return listOf(
                    GasGroupUpload(
                        name = exact.name,
                        photoBase64List = emptyList(),
                        items = listOf(exact)
                    )
                )
            }
        }

        runCatching { setForeground(createForegroundInfo("${entry.meal}｜正在呼叫 Gemini 分析…")) }
        val photoBase64List = entry.photoPaths.map { ImageCompressor.fileToBase64(it) }
        val analyzed = geminiClient.analyzeMeal(
            apiKey = settings.geminiApiKey,
            modelName = settings.modelName,
            thinkingLevel = settings.desiredThinkingLevel,
            customRules = settings.customRules,
            meal = entry.meal,
            userText = entry.textInput,
            imageBase64List = photoBase64List
        ).getOrThrow()

        if (analyzed.isEmpty()) error("Gemini 未回傳任何食物細項")

        return analyzed.mapIndexed { idx, g ->
            val validIndices = g.photoIndexes.filter { it in photoBase64List.indices }.distinct()
            val groupPhotos = when {
                photoBase64List.isEmpty() -> emptyList()
                validIndices.isNotEmpty() -> validIndices.map { photoBase64List[it] }
                analyzed.size == 1 -> photoBase64List
                analyzed.size == photoBase64List.size -> listOf(photoBase64List[idx])
                idx < analyzed.lastIndex && idx < photoBase64List.size -> listOf(photoBase64List[idx])
                idx == analyzed.lastIndex && idx < photoBase64List.size -> photoBase64List.subList(idx, photoBase64List.size)
                else -> emptyList()
            }
            val taggedItems = g.items.mapIndexed { itemIdx, item ->
                val cleanName = g.name.trim()
                val isMeaningful = cleanName.isNotEmpty() && !Regex("^餐點\\s*\\d*$").matches(cleanName)
                if (itemIdx == 0 && isMeaningful && !item.note.startsWith("[")) {
                    val newNote = if (item.note.isBlank()) "[$cleanName]" else "[$cleanName] ${item.note}"
                    item.copy(note = newNote)
                } else item
            }
            GasGroupUpload(
                name = g.name,
                photoBase64List = groupPhotos,
                items = taggedItems
            )
        }
    }

    private fun fmt(v: Double): String {
        val r = (v * 10.0).roundToInt() / 10.0
        return if (abs(r - r.toLong()) < 0.05) r.toLong().toString() else r.toString()
    }

    companion object {
        private const val KEY_ENTRY_ID = "entry_id"
        private const val FOREGROUND_NOTIF_ID = 4001

        fun enqueue(context: Context, entryId: String) {
            val req = OneTimeWorkRequestBuilder<MealUploadWorker>()
                .setInputData(workDataOf(KEY_ENTRY_ID to entryId))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("meal_$entryId", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
