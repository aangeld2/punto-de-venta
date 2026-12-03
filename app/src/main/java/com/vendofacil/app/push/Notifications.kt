package com.vendofacil.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.vendofacil.app.MainActivity
import com.vendofacil.app.R

/** Canales de notificación de Android (RF-NOT-06) con nombres en el idioma del teléfono. */
object Notifications {
    const val CH_SUBSCRIPTION = "subscription"
    const val CH_DAILY = "daily_summary"
    const val CH_ANNOUNCEMENTS = "announcements"
    const val CH_APPOINTMENTS = "appointments"
    const val CH_PROMOTIONS = "promotions"

    /** Canal según el tipo de aviso que manda el servidor. */
    fun channelFor(kind: String?): String = when (kind) {
        "subscription" -> CH_SUBSCRIPTION
        "daily_summary" -> CH_DAILY
        "appointment", "reminder", "membership" -> CH_APPOINTMENTS
        "promotion" -> CH_PROMOTIONS
        else -> CH_ANNOUNCEMENTS
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(listOf(
            NotificationChannel(CH_SUBSCRIPTION, context.getString(R.string.channel_subscription), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = context.getString(R.string.channel_subscription_desc) },
            NotificationChannel(CH_DAILY, context.getString(R.string.channel_daily), NotificationManager.IMPORTANCE_LOW)
                .apply { description = context.getString(R.string.channel_daily_desc) },
            NotificationChannel(CH_ANNOUNCEMENTS, context.getString(R.string.channel_announcements), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_announcements_desc) },
            NotificationChannel(CH_APPOINTMENTS, context.getString(R.string.channel_appointments), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = context.getString(R.string.channel_appointments_desc) },
            NotificationChannel(CH_PROMOTIONS, context.getString(R.string.channel_promotions), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_promotions_desc) },
        ))
    }

    /** Con la app abierta FCM no muestra la notificación: la mostramos nosotros, con el mismo canal y destino. */
    fun show(context: Context, id: Int, channel: String, title: String, body: String, deeplink: String?, private: Boolean, businessId: String? = null) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("deeplink", deeplink)
            putExtra("business_id", businessId)
        }
        val pi = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setVisibility(if (private) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }   // sin permiso, no se muestra
    }
}
