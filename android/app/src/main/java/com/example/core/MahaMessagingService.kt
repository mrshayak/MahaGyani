package com.example.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

private const val TAG = "MahaFCM"

object MahaNotificationChannels {
    const val SQUAD_JAGAO = "squad_jagao"
    const val EXAM_ALERTS = "exam_alerts"
    const val DAILY_STREAK = "daily_streak"

    fun ensureAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(
                SQUAD_JAGAO,
                context.getString(R.string.notification_channel_squad),
                NotificationManager.IMPORTANCE_HIGH,
            ),
            NotificationChannel(
                EXAM_ALERTS,
                context.getString(R.string.notification_channel_alerts),
                NotificationManager.IMPORTANCE_HIGH,
            ),
            NotificationChannel(
                DAILY_STREAK,
                context.getString(R.string.notification_channel_streak),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }
}

class MahaMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        try {
            val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            val deviceDoc = "android_${token.takeLast(12).replace(Regex("[^A-Za-z0-9_-]"), "")}"
            db.collection("users").document(uid)
                .collection("devices").document(deviceDoc)
                .set(
                    mapOf(
                        "fcmToken" to token.take(500),
                        "platform" to "android",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync FCM token", e)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        MahaNotificationChannels.ensureAll(this)

        val kind = message.data["kind"].orEmpty()
        val channelId = when (kind) {
            "jagao", "squad" -> MahaNotificationChannels.SQUAD_JAGAO
            "streak" -> MahaNotificationChannels.DAILY_STREAK
            else -> MahaNotificationChannels.EXAM_ALERTS
        }

        val title = message.notification?.title ?: message.data["title"] ?: getString(R.string.app_name)
        val body = message.notification?.body ?: message.data["body"] ?: ""
        if (body.isBlank()) return

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
