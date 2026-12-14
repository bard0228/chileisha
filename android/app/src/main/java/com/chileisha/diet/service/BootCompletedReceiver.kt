package com.chileisha.diet.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.chileisha.diet.ChileishaApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as ChileishaApp
                val settings = app.settingsRepo.getCurrentSettings()
                NotificationHelper.setOngoingCaptureNotification(
                    context,
                    settings.ongoingNotificationEnabled
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
