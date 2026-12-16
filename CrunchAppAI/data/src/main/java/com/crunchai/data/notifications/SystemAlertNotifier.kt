package com.crunchai.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.crunchai.data.R
import com.example.crunchai.domain.model.SoundType
import com.example.crunchai.domain.port.AlertNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Локальные уведомления о кашле и других важных звуках. */
@Singleton
class SystemAlertNotifier
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : AlertNotifier {
        override fun notifySound(
            type: SoundType,
            title: String,
            body: String,
            notificationId: Int,
        ) {
            ensureChannel()
            val notification =
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setAutoCancel(true)
                    .build()
            runCatching {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            }
        }

        override fun notifyReminder(
            title: String,
            body: String,
        ) {
            ensureChannel()
            val notification =
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .build()
            runCatching {
                NotificationManagerCompat.from(context).notify(REMINDER_ID, notification)
            }
        }

        fun ensureChannel() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.alert_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                )
            manager.createNotificationChannel(channel)
        }

        companion object {
            const val CHANNEL_ID = "crunch_alerts"
            const val REMINDER_ID = 42
        }
    }
