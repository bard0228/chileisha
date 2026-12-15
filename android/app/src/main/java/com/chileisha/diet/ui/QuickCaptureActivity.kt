package com.chileisha.diet.ui

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chileisha.diet.ChileishaApp
import com.chileisha.diet.data.AppSettings
import com.chileisha.diet.data.DietItem
import com.chileisha.diet.data.HistoryMatcher
import com.chileisha.diet.data.PendingEntry
import com.chileisha.diet.data.QuickPreset
import com.chileisha.diet.data.TaiwanTime
import com.chileisha.diet.ui.theme.ChileishaTheme
import com.chileisha.diet.ui.theme.GlassCard
import com.chileisha.diet.ui.theme.LiquidGlassRadii
import com.chileisha.diet.ui.theme.LocalLiquidGlassPalette
import com.chileisha.diet.ui.theme.dropletPress
import com.chileisha.diet.util.ImageCompressor
import com.chileisha.diet.worker.MealUploadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

class QuickCaptureActivity : ComponentActivity() {

    private val initialUris = mutableStateListOf<Uri>()
    private var initialText by mutableStateOf("")
    private var openedFromTile by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply {
                blurBehindRadius = 48
            }
        }

        openedFromTile = intent?.getBooleanExtra("from_tile", false) == true
        extractShareIntent(intent)

        val app = application as ChileishaApp
        setContent {
            ChileishaTheme {
                QuickCaptureSheetScreen(
                    app = app,
                    initialUris = initialUris,
                    initialText = initialText,
                    waitForShadeCollapse = openedFromTile,
                    onDismiss = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openedFromTile = intent.getBooleanExtra("from_tile", false)
        extractShareIntent(intent)
    }

    private fun extractShareIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) initialText = text
                val uri = getParcelableUri(intent, Intent.EXTRA_STREAM)
                if (uri != null && !initialUris.contains(uri)) {
                    initialUris.add(uri)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = getParcelableUriList(intent, Intent.EXTRA_STREAM)
                uris.forEach { u ->
                    if (!initialUris.contains(u)) initialUris.add(u)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUri(intent: Intent, key: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(key, Uri::class.java)
        } else {
            intent.getParcelableExtra(key)
        }
    }

    @Suppress("DEPRECATION")
    private fun getParcelableUriList(intent: Intent, key: String): List<Uri> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(key, Uri::class.java) ?: emptyList()
        } else {
            intent.getParcelableArrayListExtra<Uri>(key) ?: emptyList()
        }
    }
}

@Composable
fun QuickCaptureSheetScreen(
    app: ChileishaApp,
    initialUris: List<Uri>,
    initialText: String,
    waitForShadeCollapse: Boolean,
    onDismiss: () -> Unit
) {
    val p = LocalLiquidGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by app.settingsRepo.settingsFlow.collectAsState(initial = AppSettings())
    val historyItems by app.historyRepo.items.collectAsState()

    var sheetVisible by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(TaiwanTime.todayDate()) }
    var selectedMeal by remember { mutableStateOf(TaiwanTime.defaultMealNow()) }
    var textInput by remember { mutableStateOf(initialText) }
    var selectedHistoryItem by remember { mutableStateOf<DietItem?>(null) }
    var forceAi by remember { mutableStateOf(false) }
    val photoUris = remember { mutableStateListOf<Uri>().apply { addAll(initialUris) } }
    var isSubmitting by remember { mutableStateOf(false) }

    val enterEasing = remember { CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f) }
    val exitEasing = remember { CubicBezierEasing(0.4f, 0f, 1f, 1f) }

    val tempCameraFiles = remember { mutableStateListOf<File>() }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun cleanupTempCameraFiles() {
        tempCameraFiles.forEach { f -> runCatching { f.delete() } }
        tempCameraFiles.clear()
        pendingCameraFile?.let { runCatching { it.delete() } }
        pendingCameraFile = null
        pendingCameraUri = null
    }

    fun closeWithAnimation() {
        scope.launch {
            cleanupTempCameraFiles()
            sheetVisible = false
            delay(170)
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        if (waitForShadeCollapse) {
            delay(260)
        }
        sheetVisible = true
        delay(450)
        app.historyRepo.loadLocalCache()
        app.historyRepo.refreshFromGas(settings.gasUrl)
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        uris.forEach { u -> if (!photoUris.contains(u)) photoUris.add(u) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (success && uri != null && file != null) {
            tempCameraFiles.add(file)
            if (!photoUris.contains(uri)) photoUris.add(uri)
        } else {
            file?.let { runCatching { it.delete() } }
        }
    }

    fun launchCamera() {
        runCatching {
            val dir = File(context.cacheDir, "camera_temp").apply { mkdirs() }
            val tempFile = File.createTempFile("cam_", ".jpg", dir)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            pendingCameraFile = tempFile
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            Toast.makeText(context, "無法啟動相機：${err.message ?: "未知錯誤"}", Toast.LENGTH_SHORT).show()
        }
    }

    val suggestions = remember(textInput, historyItems, selectedHistoryItem) {
        if (selectedHistoryItem != null || textInput.isBlank() || photoUris.isNotEmpty()) {
            emptyList()
        } else {
            HistoryMatcher.suggest(historyItems, textInput, limit = 5)
        }
    }

    fun submitPreset(preset: QuickPreset) {
        if (isSubmitting) return
        isSubmitting = true
        scope.launch {
            val targetMeal = preset.defaultMeal.ifBlank { selectedMeal }
            val entry = PendingEntry(
                id = UUID.randomUUID().toString(),
                date = selectedDate,
                meal = targetMeal,
                textInput = preset.label,
                presetId = preset.id
            )
            app.pendingRepo.enqueue(entry)
            MealUploadWorker.enqueue(context, entry.id)
            Toast.makeText(context, "已送出 ${preset.label}", Toast.LENGTH_SHORT).show()
            closeWithAnimation()
        }
    }

    fun submitManual() {
        if (isSubmitting) return
        if (textInput.isBlank() && photoUris.isEmpty() && selectedHistoryItem == null) {
            Toast.makeText(context, "請輸入飲食或選取圖片", Toast.LENGTH_SHORT).show()
            return
        }
        isSubmitting = true
        scope.launch {
            try {
                val compressedPaths = photoUris.map { uri ->
                    ImageCompressor.copyAndCompressToInternal(context, uri)
                }
                val entry = PendingEntry(
                    id = UUID.randomUUID().toString(),
                    date = selectedDate,
                    meal = selectedMeal,
                    textInput = textInput.trim(),
                    photoPaths = compressedPaths,
                    matchedHistoryItem = selectedHistoryItem,
                    forceAi = forceAi
                )
                app.pendingRepo.enqueue(entry)
                MealUploadWorker.enqueue(context, entry.id)
                Toast.makeText(context, "已送出背景入帳", Toast.LENGTH_SHORT).show()
                closeWithAnimation()
            } catch (e: Exception) {
                isSubmitting = false
                Toast.makeText(context, "圖片處理失敗：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { closeWithAnimation() },
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = sheetVisible,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 360, easing = enterEasing),
                initialOffsetY = { it / 2 }
            ) + scaleIn(
                animationSpec = tween(durationMillis = 360, easing = enterEasing),
                initialScale = 0.94f
            ) + fadeIn(animationSpec = tween(220)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 160, easing = exitEasing),
                targetOffsetY = { it / 3 }
            ) + scaleOut(
                animationSpec = tween(durationMillis = 160, easing = exitEasing),
                targetScale = 0.96f
            ) + fadeOut(animationSpec = tween(150))
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {},
                cornerRadius = LiquidGlassRadii.Sheet,
                containerColor = p.glassSurface,
                borderColor = p.glassHighlight
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "吃了啥",
                                style = MaterialTheme.typography.titleLarge,
                                color = p.textPrimary
                            )
                            Text(
                                text = "${settings.modelName} · ${historyItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.textSecondary
                            )
                        }
                        Row {
                            IconButton(
                                modifier = Modifier.dropletPress(),
                                onClick = {
                                    context.startActivity(Intent(context, MainActivity::class.java))
                                    onDismiss()
                                }
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "設定", tint = p.textSecondary)
                            }
                            IconButton(
                                modifier = Modifier.dropletPress(),
                                onClick = { closeWithAnimation() }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "關閉", tint = p.textSecondary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            modifier = Modifier.dropletPress(),
                            onClick = {
                                val parts = selectedDate.split("-")
                                val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
                                val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
                                val d = parts.getOrNull(2)?.toIntOrNull() ?: 1
                                DatePickerDialog(context, { _, py, pm, pd ->
                                    selectedDate = "%04d-%02d-%02d".format(py, pm + 1, pd)
                                }, y, m, d).show()
                            },
                            shape = RoundedCornerShape(LiquidGlassRadii.Control),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(selectedDate, style = MaterialTheme.typography.labelMedium)
                        }

                        TextButton(
                            modifier = Modifier.dropletPress(),
                            onClick = {
                                selectedDate = LocalDate.parse(selectedDate).minusDays(1).toString()
                            }
                        ) {
                            Text("前一天", style = MaterialTheme.typography.labelMedium, color = p.primarySlate)
                        }

                        listOf("早餐", "午餐", "晚餐", "點心").forEach { meal ->
                            FilterChip(
                                modifier = Modifier.dropletPress(),
                                selected = selectedMeal == meal,
                                onClick = { selectedMeal = meal },
                                shape = RoundedCornerShape(LiquidGlassRadii.Pill),
                                label = { Text(meal, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = p.primarySlate.copy(alpha = 0.22f),
                                    selectedLabelColor = p.textPrimary
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.quickPresets.forEach { preset ->
                            FilterChip(
                                modifier = Modifier.dropletPress(),
                                selected = false,
                                onClick = { submitPreset(preset) },
                                shape = RoundedCornerShape(LiquidGlassRadii.Pill),
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = p.sageGreen
                                    )
                                },
                                label = {
                                    val kcal = preset.items.sumOf { it.kcal }.toInt()
                                    Text("${preset.label} $kcal", style = MaterialTheme.typography.labelMedium)
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = {
                            textInput = it
                            selectedHistoryItem = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("品名、克數或備註", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = p.textPrimary),
                        maxLines = 4,
                        shape = RoundedCornerShape(LiquidGlassRadii.Control),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.primarySlate,
                            unfocusedBorderColor = p.glassBorder
                        )
                    )

                    selectedHistoryItem?.let { item ->
                        GlassCard(
                            cornerRadius = LiquidGlassRadii.Control,
                            containerColor = p.sageGreen.copy(alpha = 0.14f),
                            borderColor = p.sageGreen.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.name} ${item.amount}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = p.sageGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${item.kcal} kcal · 碳 ${item.carb}g · 蛋 ${item.protein}g · 脂 ${item.fat}g · 鈉 ${item.sodium}mg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = p.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { selectedHistoryItem = null },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (suggestions.isNotEmpty()) {
                        GlassCard(cornerRadius = LiquidGlassRadii.Control) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                suggestions.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                textInput = "${item.name} ${item.amount}".trim()
                                                selectedHistoryItem = item
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.History,
                                            contentDescription = null,
                                            tint = p.primarySlate,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${item.name} ${item.amount}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${item.kcal.toInt()} kcal",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = p.sageGreen
                                        )
                                    }
                                    if (idx < suggestions.lastIndex) {
                                        HorizontalDivider(color = p.glassBorder.copy(alpha = 0.35f))
                                    }
                                }
                            }
                        }
                    }

                    if (photoUris.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            photoUris.forEach { uri ->
                                UriThumbnail(uri = uri, onRemove = { photoUris.remove(uri) })
                            }
                        }
                    }

                    if (photoUris.isEmpty() && textInput.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "強制 AI 重算",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.textSecondary
                            )
                            Switch(
                                checked = forceAi,
                                onCheckedChange = { forceAi = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = p.primarySlate)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            modifier = Modifier
                                .height(48.dp)
                                .dropletPress(),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            onClick = { launchCamera() },
                            shape = RoundedCornerShape(LiquidGlassRadii.Control)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = "拍照", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("拍照", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            modifier = Modifier
                                .height(48.dp)
                                .dropletPress(),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            onClick = {
                                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(LiquidGlassRadii.Control)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("圖片 (${photoUris.size})", style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = { submitManual() },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .dropletPress(),
                            shape = RoundedCornerShape(LiquidGlassRadii.Control),
                            colors = ButtonDefaults.buttonColors(containerColor = p.primarySlate)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isSubmitting) "送出中" else "送出",
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 14.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            modifier = Modifier.dropletPress(),
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppSettings.STATS_URL)))
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = p.primarySlate
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "統計網站",
                                style = MaterialTheme.typography.labelMedium,
                                color = p.primarySlate
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UriThumbnail(uri: Uri, onRemove: () -> Unit) {
    val p = LocalLiquidGlassPalette.current
    val context = LocalContext.current
    var bmp by remember(uri) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(uri) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        }
    }

    Box(modifier = Modifier.size(68.dp)) {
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
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.glassCard),
                contentAlignment = Alignment.Center
            ) {
                Text("圖", color = p.textSecondary, fontSize = 12.sp)
            }
        }
        Box(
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
