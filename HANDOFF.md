# 「吃了啥 (Chileisha Diet)」專案開發與接手指南 (AI Handoff Guide)

本文件專為未來接手修改本專案的 AI 工程師或開發者撰寫，涵蓋雲端資源 ID、架構設計、GAS 權限機制、Android 編譯與簽章流程。

---

## 1. 雲端資源與固定識別碼（Sources of Truth）
- **Google 試算表「吃了啥」**：`1J-x0j28NAYFO6hp1FGoy5IMOX3Vlg6XmA89voImYk14`
  - 工作表 `紀錄`（A:K）：`[日期, 餐別, 品名, 份量, 熱量, 碳水, 蛋白, 脂肪, 鈉, 備註, 照片DriveID]`
  - 工作表 `目標設定`（A:F）：`[生效日, 熱量目標, 碳水目標, 蛋白目標, 脂肪目標, 鈉目標]`
- **Google Drive 資料夾「鮪魚握壽司」**：`1CoU1vEjEBoXvvcp6CrIpDbzuai-CSaJ4`
  - 存放食物原圖（`YYYY-MM-DD_餐別_說明.jpg`）、APK 安裝檔、專案程式碼備份壓縮檔與共用簽章金鑰。
- **Android 共用除錯/簽章金鑰（`android_debug.keystore`）**：
  - Drive ID：`1sT5aDzab8MWRSto4IrgnXBI-_gkRtK87`
  - 編譯前需下載至 `~/.android/debug.keystore`，`android/app/build.gradle.kts` 已自動讀取此路徑簽章。
- **GAS Live Sync & Mobile Capture URL**：
  - `https://script.google.com/macros/s/AKfycbyXZIpcM41Lu-BZIp_O1giD99sOpipcCH2vdUAuQi9uq7_P74-VGIJrPGwrG9q-nZu5YQ/exec`
- **Firebase Hosting 統計網站**：`https://chileisha-bard.web.app`（專案 `iron-ledger-bard`，前端位於 `public/`）

---

## 2. 專案目錄與架構圖譜
- 修改核心檔案前可先執行靜態圖譜查詢影響範圍：
  ```bash
  python3 ~/.gemini/skills/code-graph/scripts/build_graph.py impact <關鍵字> --root . --depth 2
  ```
- **關鍵檔案**：
  - `gas/doGet.gs`：GAS Web App（含 `doGet` 讀取與 `?action=ping` 診斷、`doPost` 寫入試算表與上傳 Drive、`authorize()` 權限觸發）。
  - `android/app/src/main/java/com/chileisha/diet/service/QuickCaptureTileService.kt`：下拉通知欄快速設定磚入口（帶 `from_tile=true`）。
  - `android/app/src/main/java/com/chileisha/diet/ui/QuickCaptureActivity.kt`：獨立 `taskAffinity`（`singleInstance`、`noHistory`）透明底部工作表，不拉起主 App；通知欄收起後以回彈動畫顯示。
  - `android/app/src/main/java/com/chileisha/diet/ui/MainActivity.kt`：控制台（待重試佇列、刷新歷史）與後台設定（API Key 加密存 Keystore、**自由輸入模型名稱**、Thinking Level、`GAS Secret`、個人拆解規則）。
  - `android/app/src/main/java/com/chileisha/diet/worker/MealUploadWorker.kt`：以 `FOREGROUND_SERVICE_TYPE_DATA_SYNC` + `setExpedited` 執行背景入帳（快捷餐/歷史複製免 AI、多圖 Gemini 拆解、暫時性網路錯誤自動重試 3 次），並即時更新通知欄進度。
  - `android/app/src/main/java/com/chileisha/diet/ui/theme/LiquidGlassTheme.kt`：Liquid Glass 2.0（`Plus Jakarta Sans` + `tnum`、淺/深低飽和雙主題、無 Emoji、水滴膨脹阻尼彈簧 `dropletPress`）。

---

## 3. GAS 部署與 Drive 寫入權限注意事項
1. `gas/doGet.gs` 的 `doPost` 內 `DriveApp.getFolderById` 採**延遲載入**（僅在 `photos.length > 0` 時呼叫），確保純文字紀錄不受 Drive 權限影響。
2. **首次部署或新增 Drive 權限時**：必須在 Apps Script 編輯器上方選單選擇 `authorize` 並點「執行」，因為 `authorize()` 會實際呼叫 `folder.createFile(...)` + `setTrashed(true)`，才能強制觸發完整的 `https://www.googleapis.com/auth/drive` 讀寫授權（僅 `.getName()` 只會拿到 `drive.readonly`）。
3. 需於 Apps Script「專案設定 > 指令碼屬性」設定 `CHILEISHA_SECRET`，與 App 設定的 `GAS Secret` 一致。

---

## 4. 編譯、簽章與測試指令
1. **下載共用簽章金鑰**：
   ```bash
   mkdir -p ~/.android
   gdrive readonly download 1sT5aDzab8MWRSto4IrgnXBI-_gkRtK87 --out ~/.android/debug.keystore
   ```
2. **執行回歸測試與編譯 APK**：
   > 注意：`android/settings.gradle.kts` 已優先設定 Google Maven Central 鏡像（`https://maven-central.storage-download.googleapis.com/maven2`），可避免雲端 VM 遇 `repo.maven.apache.org` 429 限流。
   ```bash
   python3 -m unittest discover -s tests -p "test_*.py"
   cd android && gradle testDebugUnitTest assembleDebug --no-daemon
   ```
3. **產出 APK 路徑**：`android/app/build/outputs/apk/debug/app-debug.apk`
