package com.nongyu.appplus.secondclass.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nongyu.appplus.MainActivity
import com.nongyu.appplus.R

/**
 * 二课报名开始/截止提醒通知接收器。
 *
 * 通知点击打开对应活动详情深链 `nongyu://page/second_class/detail/<actId>`。
 */
class SecondClassActivityReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ACTIVITY_REMINDER) return
        val actId = intent.getStringExtra(EXTRA_ACT_ID).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "二课活动" }
        val kind = intent.getStringExtra(EXTRA_KIND).orEmpty()
        val eventTime = intent.getStringExtra(EXTRA_EVENT_TIME).orEmpty()
        val isStart = kind == "SIGNUP_START"
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "二课报名提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "二课活动报名开始 / 截止前提醒"
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("nongyu://page/second_class/detail/$actId")
        }
        val openPending = PendingIntent.getActivity(
            context,
            actId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val contentText = buildString {
            append(if (isStart) "报名即将开始" else "报名即将截止")
            if (eventTime.isNotBlank()) append("：$eventTime")
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${if (isStart) "报名开始提醒" else "报名截止提醒"}：$title")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val ACTION_ACTIVITY_REMINDER = "com.nongyu.appplus.action.SECONDCLASS_ACTIVITY_REMINDER"
        const val EXTRA_ACT_ID = "act_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_KIND = "kind"
        const val EXTRA_EVENT_TIME = "event_time"
        private const val CHANNEL_ID = "secondclass_activity_reminder"
        private const val NOTIFICATION_ID = 42002
    }
}
