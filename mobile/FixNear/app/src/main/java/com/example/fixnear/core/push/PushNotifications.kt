package com.example.fixnear.core.push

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
import com.example.fixnear.R

object PushNotifications {
    const val CHANNEL = "fixnear_updates"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26)
            context
                .getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(
                            CHANNEL,
                            "Cập nhật dịch vụ",
                            NotificationManager.IMPORTANCE_HIGH,
                        )
                        .apply {
                            description = "Công việc, lịch hẹn và thông báo tài khoản FixNear"
                        }
                )
    }

    fun show(context: Context, id: Int, uid: Int) {
        createChannel(context)
        if (
            Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
        )
            return
        val intent =
            Intent(
                    context,
                    com.example.fixnear.features.shared.notification
                            .NotificationRouteActivity::class
                        .java,
                )
                .putExtra("notificationId", id)
                .putExtra("userId", uid)
        val pending =
            PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        NotificationManagerCompat.from(context)
            .notify(
                "fixnear_$id",
                id,
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.fn_ic_notification)
                    .setContentTitle("FixNear")
                    .setContentText("Bạn có thông báo mới.")
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setContentIntent(pending)
                    .setAutoCancel(true)
                    .build(),
            )
    }
}
