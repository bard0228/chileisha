package com.chileisha.diet.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.chileisha.diet.R
import com.chileisha.diet.ui.MainActivity
import com.chileisha.diet.ui.QuickCaptureActivity

object NotificationHelper {
    const val CHANNEL_ONGOING = "chileisha_ongoing"
    const val CHANNEL_RESULTS = "chileisha_results"
    private const val ONGOING_ID = 1001

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            "快速記飲食常駐入口",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "在通知欄保留一鍵開啟吃了啥輸入面板的固定按鈕"
            setShowBadge(false)
        }
        val results = NotificationChannel(
            CHANNEL_RESULTS,
            "飲食入帳通知",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "顯示背景分析與寫入試算表的完成或失敗通知"
        }
        nm.createNotificationChannel(ongoing)
        nm.createNotificationChannel(results)
    }

    fun setOngoingCaptureNotification(context: Context, enabled: Boolean) {
        ensureChannels(context)
        val nm = NotificationManagerCompat.from(context)
        if (!enabled) {
            nm.cancel(ONGOING_ID)
            return
        }
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, QuickCaptureActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_tile_diet)
            .setContentTitle("吃了啥・快速記飲食")
            .setContentText("點擊立即輸入文字、拍照或點選快捷餐")
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(pi)
            .build()

        nm.notify(ONGOING_ID, notif)
    }

    fun notifyResult(context: Context, idSeed: Int, title: String, body: String, openMainOnTap: Boolean) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val targetClass = if (openMainOnTap) MainActivity::class.java else QuickCaptureActivity::class.java
        val intent = Intent(context, targetClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            idSeed,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_RESULTS)
            .setSmallIcon(R.drawable.ic_tile_diet)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(context).notify(2000 + (idSeed and 0x7FFF), notif)
    }

    fun buildProgressNotification(context: Context, title: String, body: String): android.app.Notification {
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            3001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_tile_diet)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(0, 0, true)
            .setContentIntent(pi)
            .build()
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
