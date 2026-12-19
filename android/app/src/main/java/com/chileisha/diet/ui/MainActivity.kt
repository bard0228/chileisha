package com.chileisha.diet.ui

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.chileisha.diet.util.ImageCompressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chileisha.diet.ChileishaApp
import com.chileisha.diet.R
import com.chileisha.diet.data.AppSettings
import com.chileisha.diet.data.PendingEntry
import com.chileisha.diet.data.ThinkingTierPolicy
import com.chileisha.diet.network.GasClient
import com.chileisha.diet.network.GeminiClient
import com.chileisha.diet.service.NotificationHelper
import com.chileisha.diet.service.QuickCaptureTileService
import com.chileisha.diet.ui.theme.ChileishaTheme
import com.chileisha.diet.ui.theme.GlassCard
import com.chileisha.diet.ui.theme.LiquidGlassBackground
import com.chileisha.diet.ui.theme.LiquidGlassRadii
import com.chileisha.diet.ui.theme.LocalLiquidGlassPalette
import com.chileisha.diet.ui.theme.dropletPress
import com.chileisha.diet.worker.MealUploadWorker
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as ChileishaApp
        setContent {
            ChileishaTheme {
                MainScreen(app = app)
            }
        }
    }
}

@Composable
fun MainScreen(app: ChileishaApp) {
    val p = LocalLiquidGlassPalette.current
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val pendingEntries by app.pendingRepo.entries.collectAsState()

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "未授予通知權限", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LiquidGlassBackground(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "吃了啥",
                    style = MaterialTheme.typography.titleLarge,
                    color = p.textPrimary
                )
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = p.primarySlate
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        val badge = if (pendingEntries.isNotEmpty()) " (${pendingEntries.size})" else ""
                        Text("控制台$badge", style = MaterialTheme.typography.labelMedium)
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("API 與模型", style = MaterialTheme.typography.labelMedium) }
                )
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(340)) { dir * 54 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(260)) { -dir * 54 } + fadeOut(tween(200)))
                },
                label = "tab_slide"
            ) { tab ->
                if (tab == 0) {
                    DashboardTab(app = app, pendingEntries = pendingEntries)
                } else {
                    SettingsTab(app = app)
                }
            }
        }
    }
}

@Composable
private fun DashboardTab(app: ChileishaApp, pendingEntries: List<PendingEntry>) {
    val p = LocalLiquidGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepo.settingsFlow.collectAsState(initial = AppSettings())
    val historyItems by app.historyRepo.items.collectAsState()
    var refreshing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        context.startActivity(Intent(context, QuickCaptureActivity::class.java))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .dropletPress(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    colors = ButtonDefaults.buttonColors(containerColor = p.primarySlate)
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("快速記飲食", style = MaterialTheme.typography.titleMedium, fontSize = 15.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppSettings.STATS_URL)))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .dropletPress(),
                        shape = RoundedCornerShape(LiquidGlassRadii.Control)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("統計網站", style = MaterialTheme.typography.labelMedium)
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(
                            onClick = {
                                val sbm = context.getSystemService(StatusBarManager::class.java)
                                sbm?.requestAddTileService(
                                    ComponentName(context, QuickCaptureTileService::class.java),
                                    "記飲食",
                                    Icon.createWithResource(context, R.drawable.ic_tile_diet),
                                    context.mainExecutor
                                ) { status ->
                                    if (status == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) {
                                        Toast.makeText(context, "已加入通知欄快速磚", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .dropletPress(),
                            shape = RoundedCornerShape(LiquidGlassRadii.Control)
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("通知欄磚", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "歷史快取 ${historyItems.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textSecondary
                    )
                    OutlinedButton(
                        modifier = Modifier.dropletPress(),
                        onClick = {
                            if (refreshing) return@OutlinedButton
                            refreshing = true
                            scope.launch {
                                val res = app.historyRepo.refreshFromGas(settings.gasUrl)
                                refreshing = false
                                res.onSuccess {
                                    Toast.makeText(context, "已同步 $it 筆", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, "同步失敗：${it.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(LiquidGlassRadii.Control)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (refreshing) "同步中" else "刷新", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Text(
            text = "近 24 小時紀錄與佇列 (${pendingEntries.size})",
            style = MaterialTheme.typography.titleMedium,
            color = p.textPrimary
        )

        var editingEntry by remember { mutableStateOf<PendingEntry?>(null) }
        var deletingEntry by remember { mutableStateOf<PendingEntry?>(null) }
        val gasClient = remember { GasClient() }

        if (pendingEntries.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = p.sageGreen)
                    Spacer(Modifier.width(8.dp))
                    Text("無待處理或近 24 小時紀錄", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                }
            }
        } else {
            pendingEntries.forEach { entry ->
                val isCompleted = entry.status == PendingEntry.STATUS_COMPLETED
                val isFailed = entry.status == PendingEntry.STATUS_FAILED
                val statusLabel = when (entry.status) {
                    PendingEntry.STATUS_COMPLETED -> "已入帳"
                    PendingEntry.STATUS_FAILED -> "失敗"
                    PendingEntry.STATUS_RUNNING -> "處理中"
                    else -> "等待中"
                }
                val statusColor = when {
                    isCompleted -> p.sageGreen
                    isFailed -> p.dustyRose
                    else -> p.primarySlate
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${entry.date} ${entry.meal} · $statusLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                            Row {
                                IconButton(
                                    modifier = Modifier.dropletPress(),
                                    onClick = { editingEntry = entry }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "編輯", tint = p.primarySlate)
                                }
                                IconButton(
                                    modifier = Modifier.dropletPress(),
                                    onClick = {
                                        scope.launch {
                                            app.pendingRepo.updateForResend(
                                                id = entry.id,
                                                newText = entry.textInput,
                                                newPhotoPaths = entry.photoPaths,
                                                replaceCloudPrevious = isCompleted
                                            )
                                            MealUploadWorker.enqueue(context, entry.id)
                                            Toast.makeText(context, "已重新送出", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "重送", tint = p.sageGreen)
                                }
                                IconButton(
                                    modifier = Modifier.dropletPress(),
                                    onClick = {
                                        if (isCompleted || entry.writtenItemNames.isNotEmpty() || entry.uploadedPhotoIds.isNotEmpty()) {
                                            deletingEntry = entry
                                        } else {
                                            scope.launch { app.pendingRepo.remove(entry.id) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "移除", tint = p.dustyRose)
                                }
                            }
                        }
                        if (!entry.summaryText.isNullOrBlank()) {
                            Text(
                                text = entry.summaryText,
                                style = MaterialTheme.typography.labelMedium,
                                color = p.sageGreen
                            )
                        }
                        if (entry.textInput.isNotBlank()) {
                            Text(entry.textInput, style = MaterialTheme.typography.bodyMedium, color = p.textPrimary)
                        }
                        if (entry.analyzedGroups.isNotEmpty()) {
                            AnalyzedBreakdownSection(groups = entry.analyzedGroups)
                        }
                        if (entry.photoPaths.isNotEmpty()) {
                            Text("圖片 ${entry.photoPaths.size}", style = MaterialTheme.typography.labelSmall, color = p.textSecondary)
                        }
                        if (!entry.errorMessage.isNullOrBlank()) {
                            Text(
                                text = entry.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = p.dustyRose
                            )
                        }
                    }
                }
            }
        }

        editingEntry?.let { target ->
            EditEntryDialog(
                entry = target,
                onDismiss = { editingEntry = null },
                onSaveAndResend = { newText, newPaths ->
                    scope.launch {
                        app.pendingRepo.updateForResend(
                            id = target.id,
                            newText = newText,
                            newPhotoPaths = newPaths,
                            replaceCloudPrevious = target.status == PendingEntry.STATUS_COMPLETED
                        )
                        MealUploadWorker.enqueue(context, target.id)
                        editingEntry = null
                        Toast.makeText(context, "已更新並重新送出", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        deletingEntry?.let { target ->
            AlertDialog(
                onDismissRequest = { deletingEntry = null },
                title = { Text("移除紀錄") },
                text = { Text("是否同時從 Google 試算表與 Drive 雲端硬碟移除這筆「${target.date} ${target.meal}」紀錄？") },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            val res = gasClient.deleteMeal(
                                gasUrl = settings.gasUrl,
                                secret = settings.gasSecret,
                                date = target.date,
                                meal = target.meal,
                                itemNames = target.writtenItemNames,
                                photoIds = target.uploadedPhotoIds
                            )
                            res.onSuccess {
                                app.pendingRepo.remove(target.id)
                                app.historyRepo.refreshFromGas(settings.gasUrl)
                                deletingEntry = null
                                Toast.makeText(context, "已同步移除雲端紀錄", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, "雲端移除失敗：${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }) {
                        Text("同步移除雲端", color = p.dustyRose)
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            scope.launch {
                                app.pendingRepo.remove(target.id)
                                deletingEntry = null
                            }
                        }) {
                            Text("僅移除本機")
                        }
                        TextButton(onClick = { deletingEntry = null }) {
                            Text("取消")
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun EditEntryDialog(
    entry: PendingEntry,
    onDismiss: () -> Unit,
    onSaveAndResend: (String, List<String>) -> Unit
) {
    val p = LocalLiquidGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editText by remember(entry.id) { mutableStateOf(entry.textInput) }
    var editPaths by remember(entry.id) { mutableStateOf(entry.photoPaths) }
    var processing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        processing = true
        scope.launch {
            val added = uris.mapNotNull { u ->
                runCatching { ImageCompressor.copyAndCompressToInternal(context, u) }.getOrNull()
            }
            editPaths = editPaths + added
            processing = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("編輯 ${entry.date} ${entry.meal}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (entry.analyzedGroups.isNotEmpty()) {
                    Text(
                        text = "上次分析明細（對照微調用）",
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textSecondary
                    )
                    AnalyzedBreakdownSection(groups = entry.analyzedGroups, maxHeightDp = 200)
                }
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    label = { Text("文字與備註") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                if (editPaths.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        editPaths.forEach { path ->
                            LocalPathThumbnail(path = path, onRemove = {
                                editPaths = editPaths - path
                            })
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !processing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (processing) "處理圖片中..." else "新增圖片 (${editPaths.size})")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !processing && (editText.isNotBlank() || editPaths.isNotEmpty()),
                onClick = { onSaveAndResend(editText.trim(), editPaths) },
                colors = ButtonDefaults.buttonColors(containerColor = p.primarySlate)
            ) {
                Text("儲存並重送")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun AnalyzedBreakdownSection(
    groups: List<com.chileisha.diet.data.MealGroupResult>,
    maxHeightDp: Int? = null
) {
    val p = LocalLiquidGlassPalette.current
    val scrollState = rememberScrollState()
    val baseMod = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    val containerMod = if (maxHeightDp != null) {
        baseMod
            .heightIn(max = maxHeightDp.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    } else {
        baseMod.padding(horizontal = 10.dp, vertical = 8.dp)
    }

    Column(
        modifier = containerMod,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        groups.forEachIndexed { gIdx, g ->
            if (groups.size > 1) {
                Text(
                    text = g.name.ifBlank { "餐點 ${gIdx + 1}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = p.primarySlate,
                    fontWeight = FontWeight.Bold
                )
            }
            g.items.forEach { item ->
                val amtText = item.amount.trim()
                val titleText = if (amtText.isNotEmpty()) "${item.name}  $amtText" else item.name
                val macroText = "${fmtMacro(item.kcal)}kcal · 碳${fmtMacro(item.carb)}g 蛋${fmtMacro(item.protein)}g 脂${fmtMacro(item.fat)}g 鈉${fmtMacro(item.sodium)}mg"
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.textPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = macroText,
                        style = MaterialTheme.typography.labelSmall,
                        color = p.textSecondary
                    )
                }
            }
        }
    }
}

private fun fmtMacro(v: Double): String {
    val r = kotlin.math.round(v * 10.0) / 10.0
    return if (kotlin.math.abs(r - r.toLong()) < 0.05) r.toLong().toString() else r.toString()
}

@Composable
private fun LocalPathThumbnail(path: String, onRemove: () -> Unit) {
    var bmp by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(path)
                if (f.exists()) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeFile(f.absolutePath, opts)
                } else null
            }.getOrNull()
        }
    }
    androidx.compose.foundation.layout.Box(modifier = Modifier.size(64.dp)) {
        val current = bmp
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable { onRemove() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "移除", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
private fun SettingsTab(app: ChileishaApp) {
    val p = LocalLiquidGlassPalette.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepo.settingsFlow.collectAsState(initial = AppSettings())

    var apiKey by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var modelName by remember(settings.modelName) { mutableStateOf(settings.modelName) }
    var desiredThinkingLevel by remember(settings.desiredThinkingLevel) {
        mutableStateOf(ThinkingTierPolicy.normalizeTier(settings.desiredThinkingLevel).ifBlank { AppSettings.THINKING_AUTO })
    }
    var thinkingInput by remember(settings.desiredThinkingLevel) {
        mutableStateOf(desiredThinkingLevel)
    }
    var clampResult by remember(settings.modelName, settings.desiredThinkingLevel) {
        mutableStateOf(ThinkingTierPolicy.clamp(settings.modelName, desiredThinkingLevel))
    }
    var thinkingLevel by remember(settings.modelName, settings.desiredThinkingLevel) {
        mutableStateOf(clampResult.effectiveTier)
    }
    var modelFieldHadFocus by remember { mutableStateOf(false) }
    var thinkingFieldHadFocus by remember { mutableStateOf(false) }
    var forceDesiredOverride by remember { mutableStateOf(false) }

    var gasUrl by remember(settings.gasUrl) { mutableStateOf(settings.gasUrl) }
    var gasSecret by remember(settings.gasSecret) { mutableStateOf(settings.gasSecret) }
    var showSecret by remember { mutableStateOf(false) }
    var ongoingNotif by remember(settings.ongoingNotificationEnabled) { mutableStateOf(settings.ongoingNotificationEnabled) }
    var customRules by remember(settings.customRules) { mutableStateOf(settings.customRules) }

    var testResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    val geminiClient = remember { GeminiClient() }
    val gasClient = remember { GasClient() }

    fun applyClamp(currentModel: String = modelName, targetDesired: String = desiredThinkingLevel) {
        val normDesired = ThinkingTierPolicy.normalizeTier(targetDesired).ifBlank { AppSettings.THINKING_AUTO }
        desiredThinkingLevel = normDesired
        thinkingInput = normDesired
        val res = ThinkingTierPolicy.clamp(currentModel, normDesired)
        clampResult = res
        thinkingLevel = res.effectiveTier
        forceDesiredOverride = false
    }

    fun commitThinkingInput() {
        val norm = ThinkingTierPolicy.normalizeTier(thinkingInput).ifBlank { AppSettings.THINKING_AUTO }
        applyClamp(modelName, norm)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Gemini API", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    }
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("模型名稱") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                modelFieldHadFocus = true
                            } else if (modelFieldHadFocus) {
                                modelFieldHadFocus = false
                                applyClamp(modelName, desiredThinkingLevel)
                            }
                        },
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            applyClamp(modelName, desiredThinkingLevel)
                            focusManager.clearFocus()
                        }
                    )
                )

                Text(
                    "Thinking Level",
                    style = MaterialTheme.typography.labelMedium,
                    color = p.textSecondary
                )

                OutlinedTextField(
                    value = thinkingInput,
                    onValueChange = { thinkingInput = it },
                    label = { Text("思考程度（auto / minimal / low / medium / high / xhigh）") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                thinkingFieldHadFocus = true
                            } else if (thinkingFieldHadFocus) {
                                thinkingFieldHadFocus = false
                                commitThinkingInput()
                            }
                        },
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            commitThinkingInput()
                            focusManager.clearFocus()
                        }
                    )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppSettings.THINKING_OPTIONS.forEach { opt ->
                        val label = if (opt == AppSettings.THINKING_AUTO) "自動" else opt
                        FilterChip(
                            modifier = Modifier.dropletPress(),
                            selected = thinkingLevel == opt,
                            onClick = { applyClamp(modelName, opt) },
                            shape = RoundedCornerShape(LiquidGlassRadii.Pill),
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.primarySlate.copy(alpha = 0.22f),
                                selectedLabelColor = p.textPrimary
                            )
                        )
                    }
                }

                clampResult.message?.let { hint ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = hint,
                            color = if (clampResult.wasAdjusted) p.dustyRose else p.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (clampResult.wasAdjusted && !forceDesiredOverride) {
                            TextButton(
                                onClick = {
                                    // Keep desiredTier visible; switching back to a supporting model re-applies automatically.
                                    forceDesiredOverride = true
                                    thinkingLevel = clampResult.desiredTier
                                    clampResult = clampResult.copy(
                                        effectiveTier = clampResult.desiredTier,
                                        wasAdjusted = false,
                                        message = "已恢復期望檔位 ${clampResult.desiredTier}（送出前仍會依模型檢核）"
                                    )
                                }
                            ) {
                                Text(
                                    text = "恢復 ${clampResult.desiredTier}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (isTesting) return@OutlinedButton
                        val normInput = ThinkingTierPolicy.normalizeTier(thinkingInput)
                            .ifBlank { AppSettings.THINKING_AUTO }
                        applyClamp(modelName, normInput)
                        isTesting = true
                        testResult = Pair(true, "測試中...")
                        scope.launch {
                            val res = geminiClient.testConnection(
                                apiKey = apiKey,
                                modelName = modelName,
                                thinkingLevel = desiredThinkingLevel
                            )
                            isTesting = false
                            testResult = res.fold(
                                onSuccess = { Pair(true, it) },
                                onFailure = { Pair(false, it.message ?: "連線失敗") }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .dropletPress(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control)
                ) {
                    Text("測試模型連線", style = MaterialTheme.typography.labelMedium)
                }

                testResult?.let { (ok, msg) ->
                    Text(
                        text = msg,
                        color = if (ok) p.sageGreen else p.dustyRose,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("GAS 寫入端點", style = MaterialTheme.typography.titleMedium, color = p.textPrimary)

                OutlinedTextField(
                    value = gasUrl,
                    onValueChange = { gasUrl = it },
                    label = { Text("GAS URL") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    maxLines = 3
                )

                OutlinedTextField(
                    value = gasSecret,
                    onValueChange = { gasSecret = it },
                    label = { Text("GAS Secret") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    }
                )

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val res = gasClient.ping(gasUrl)
                            Toast.makeText(
                                context,
                                res.getOrElse { "連線失敗：${it.message}" },
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .dropletPress(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control)
                ) {
                    Text("測試 GAS 端點", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("通知欄常駐入口", style = MaterialTheme.typography.bodyLarge, color = p.textPrimary)
                    Switch(
                        checked = ongoingNotif,
                        onCheckedChange = { ongoingNotif = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = p.primarySlate)
                    )
                }

                OutlinedTextField(
                    value = customRules,
                    onValueChange = { customRules = it },
                    label = { Text("拆解規則") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LiquidGlassRadii.Control),
                    minLines = 4,
                    maxLines = 8
                )
            }
        }

        Button(
            onClick = {
                val normInput = ThinkingTierPolicy.normalizeTier(thinkingInput)
                    .ifBlank { AppSettings.THINKING_AUTO }
                val res = ThinkingTierPolicy.clamp(modelName, normInput)
                desiredThinkingLevel = res.desiredTier
                thinkingInput = res.desiredTier
                clampResult = res
                thinkingLevel = res.effectiveTier
                forceDesiredOverride = false

                scope.launch {
                    app.settingsRepo.saveSettings(
                        geminiApiKey = apiKey,
                        modelName = modelName,
                        thinkingLevel = res.effectiveTier,
                        desiredThinkingLevel = res.desiredTier,
                        gasUrl = gasUrl,
                        gasSecret = gasSecret,
                        ongoingNotificationEnabled = ongoingNotif,
                        customRules = customRules,
                        quickPresets = settings.quickPresets
                    )
                    NotificationHelper.setOngoingCaptureNotification(context, ongoingNotif)
                    Toast.makeText(context, "已儲存", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .dropletPress(),
            shape = RoundedCornerShape(LiquidGlassRadii.Control),
            colors = ButtonDefaults.buttonColors(containerColor = p.sageGreen)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("儲存", style = MaterialTheme.typography.titleMedium)
        }
    }
}
