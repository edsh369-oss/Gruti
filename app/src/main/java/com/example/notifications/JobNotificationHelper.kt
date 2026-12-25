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

sealed interface JobNotificationEvent {
    val notificationId: Int
    val title: String
    val body: String

    data class NewJobForBoss(
        val jobId: String,
        override val title: String,
        override val body: String,
    ) : JobNotificationEvent {
        override val notificationId: Int = ("new_$jobId").hashCode()
    }

    data class JobReviewedForEmployee(
        val jobId: String,
        override val title: String,
        override val body: String,
    ) : JobNotificationEvent {
        override val notificationId: Int = ("rev_$jobId").hashCode()
    }
}

class NotificationPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getSeenBossPendingIds(): Set<String> =
        prefs.getStringSet(KEY_SEEN_BOSS_PENDING, emptySet())?.toSet().orEmpty()

    fun saveSeenBossPendingIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_SEEN_BOSS_PENDING, ids.toList().takeLast(MAX_STORED_IDS).toSet()).apply()
    }

    fun getSeenEmployeeReviewedKeys(): Set<String> =
        prefs.getStringSet(KEY_SEEN_EMP_REVIEWED, emptySet())?.toSet().orEmpty()

    fun saveSeenEmployeeReviewedKeys(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_SEEN_EMP_REVIEWED, keys.toList().takeLast(MAX_STORED_IDS).toSet()).apply()
    }

    private companion object {
        const val PREFS_NAME = "job_notifications_prefs"
        const val KEY_ENABLED = "notifications_enabled"
        const val KEY_SEEN_BOSS_PENDING = "seen_boss_pending_ids"
        const val KEY_SEEN_EMP_REVIEWED = "seen_emp_reviewed_keys"
        const val MAX_STORED_IDS = 500
    }
}

object JobNotificationHelper {
    private const val CHANNEL_ID = "comisiones_trabajos_channel"
    private const val CHANNEL_NAME = "Trabajos y comisiones"
    private const val CHANNEL_DESC = "Avisos cuando el empleado sube un trabajo o el jefe lo revisa."

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = CHANNEL_DESC
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(context: Context, event: JobNotificationEvent) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(
            context,
            event.notificationId,
            tapIntent,
            pendingFlags,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(event.title)
            .setContentText(event.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(event.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!canPost) return

        try {
            NotificationManagerCompat.from(context).notify(event.notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently in system settings.
        }
    }
}
