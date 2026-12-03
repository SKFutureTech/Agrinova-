package com.example.notifications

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
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_REMINDERS = "agrinova_reminders"
    const val CHANNEL_WEATHER = "agrinova_weather"
    const val CHANNEL_CHAT = "agrinova_private_chat"
    const val EXTRA_TARGET_ROUTE = "extra_target_route"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val farmChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Farm Tasks & Irrigation",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily reminders for crop tasks, irrigation, and livestock vaccines"
            }
            val weatherChannel = NotificationChannel(
                CHANNEL_WEATHER,
                "Weather & Frost Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Heavy rain, frost, and heatwave alerts for your farm location"
            }
            val chatChannel = NotificationChannel(
                CHANNEL_CHAT,
                "Farmer Private Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Direct real-time chat messages from connected farmers"
            }
            nm.createNotificationChannel(farmChannel)
            nm.createNotificationChannel(weatherChannel)
            nm.createNotificationChannel(chatChannel)
        }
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

    fun showChatNotification(
        context: Context,
        senderUid: String,
        senderName: String,
        senderFarmerId: String,
        messagePreview: String
    ) {
        val label = if (senderFarmerId.isNotBlank()) "$senderName ($senderFarmerId)" else senderName
        showNotification(
            context = context,
            channelId = CHANNEL_CHAT,
            notificationId = 70000 + (senderUid.hashCode() and 0x7FFF),
            title = "💬 $label",
            body = messagePreview.ifBlank { "New message" },
            targetRoute = "chat/$senderUid"
        )
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        targetRoute: String
    ) {
        if (!hasNotificationPermission(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, targetRoute)
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_WEATHER || channelId == CHANNEL_CHAT) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setContentIntent(pi)
            .setAutoCancel(true)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
