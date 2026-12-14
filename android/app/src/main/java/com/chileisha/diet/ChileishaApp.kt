package com.chileisha.diet

import android.app.Application
import com.chileisha.diet.data.HistoryCacheRepository
import com.chileisha.diet.data.PendingQueueRepository
import com.chileisha.diet.data.SettingsRepository
import com.chileisha.diet.service.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ChileishaApp : Application() {
    lateinit var settingsRepo: SettingsRepository
        private set
    lateinit var historyRepo: HistoryCacheRepository
        private set
    lateinit var pendingRepo: PendingQueueRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepo = SettingsRepository(this)
        historyRepo = HistoryCacheRepository(this)
        pendingRepo = PendingQueueRepository(this)

        NotificationHelper.ensureChannels(this)

        CoroutineScope(Dispatchers.IO).launch {
            pendingRepo.loadFromDisk()
            historyRepo.loadLocalCache()
            val settings = settingsRepo.getCurrentSettings()
            NotificationHelper.setOngoingCaptureNotification(
                this@ChileishaApp,
                settings.ongoingNotificationEnabled
            )
        }
    }
}
