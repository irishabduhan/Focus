package com.aegis.app.enforcement

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.aegis.app.AegisApplication
import com.aegis.app.R
import com.aegis.app.ui.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Firebase Cloud Messaging Service for handling push notifications
 * regarding unlock requests and approver assignments.
 */
class AegisFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID = "ekagra_approvals"
        const val EXTRA_REQUEST_ID = "extra_request_id"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? AegisApplication ?: return
        CoroutineScope(Dispatchers.IO).launch {
            app.authRepository.updateFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title ?: message.data["title"] ?: "Ekagra Approval Request"
        val body = message.notification?.body ?: message.data["body"] ?: "A new temporary unlock request requires your approval."
        val requestId = message.data["requestId"]

        showNotification(title, body, requestId)
    }

    private fun showNotification(title: String, body: String, requestId: String?) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Approval Requests",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications for Ekagra trusted approver unlock requests"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_REQUEST_ID, requestId)
            putExtra("route", "approver_dashboard")
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            (System.currentTimeMillis() % 10000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify((System.currentTimeMillis() % 100000).toInt(), notification)
    }
}
