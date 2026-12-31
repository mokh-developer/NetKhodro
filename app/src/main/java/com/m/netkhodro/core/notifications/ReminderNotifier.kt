package com.m.netkhodro.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.m.netkhodro.MainActivity
import com.m.netkhodro.R
import com.m.netkhodro.core.database.AppDatabase
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.domain.logic.DueStatus
import com.m.netkhodro.core.domain.logic.MaintenanceScheduler
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import javax.inject.Inject
import javax.inject.Singleton

data class ReminderItem(
    val key: String,
    val vehicleName: String,
    val title: String,
    val detail: String,
    val overdue: Boolean
)

/**
 * Builds maintenance reminders from the local database and posts local notifications.
 * Runs daily via WorkManager.
 */
@Singleton
class ReminderNotifier @Inject constructor(
    private val database: AppDatabase,
    private val preferences: UserPreferences
) {
    companion object {
        const val CHANNEL_ID = "maintenance_reminders"
    }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "یادآوری‌های نگهداری",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "یادآوری سرویس‌ها، بیمه و معاینه فنی" }
            manager.createNotificationChannel(channel)
        }
    }

    suspend fun collectReminders(now: Long = System.currentTimeMillis()): List<ReminderItem> {
        val snapshot = preferences.snapshot()
        val userId = snapshot.userId ?: return emptyList()
        val warnDays = snapshot.reminderDaysBefore.toInt()
        val warnKm = snapshot.reminderKmBefore
        val vehicleList = vehicleDaoList(userId)
        val items = mutableListOf<ReminderItem>()
        for (vehicle in vehicleList) {
            if (vehicle.isArchived) continue
            val plans = database.planDao().getByVehicleOnce(vehicle.id)
            MaintenanceScheduler.evaluateAll(plans, vehicle.currentOdometer, now, warnDays, warnKm).forEach { due ->
                if (due.status == DueStatus.OVERDUE || due.status == DueStatus.DUE_SOON) {
                    items += ReminderItem(
                        key = "plan_${due.planId}",
                        vehicleName = vehicle.nickname,
                        title = if (due.status == DueStatus.OVERDUE) "سرویس عقب‌افتاده: ${due.title}" else "نزدیک موعد سرویس: ${due.title}",
                        detail = detailText(due.remainingDays, due.remainingKm),
                        overdue = due.status == DueStatus.OVERDUE
                    )
                }
            }
            vehicle.insuranceExpiry?.let { expiry ->
                val days = JalaliDateUtils.daysBetween(JalaliDateUtils.today(), JalaliDateUtils.fromMillis(expiry))
                if (days <= 14) {
                    items += ReminderItem(
                        key = "insurance_${vehicle.id}",
                        vehicleName = vehicle.nickname,
                        title = if (days < 0) "بیمه‌نامه منقضی شده" else "نزدیک پایان بیمه‌نامه",
                        detail = if (days < 0) "بیمه‌نامه منقضی شده است." else "${PersianUtils.toPersianDigits(days)} روز مانده.",
                        overdue = days < 0
                    )
                }
            }
            vehicle.inspectionExpiry?.let { expiry ->
                val days = JalaliDateUtils.daysBetween(JalaliDateUtils.today(), JalaliDateUtils.fromMillis(expiry))
                if (days <= 14) {
                    items += ReminderItem(
                        key = "inspection_${vehicle.id}",
                        vehicleName = vehicle.nickname,
                        title = if (days < 0) "معاینه فنی منقضی شده" else "نزدیک موعد معاینه فنی",
                        detail = if (days < 0) "مدت معاینه فنی تمام شده است." else "${PersianUtils.toPersianDigits(days)} روز مانده.",
                        overdue = days < 0
                    )
                }
            }
        }
        return items
    }

    private suspend fun vehicleDaoList(userId: String): List<com.m.netkhodro.core.database.VehicleEntity> {
        // Small helper so reminders are derived from the same source as the dashboard.
        return database.vehicleDao().getActiveOnce(userId)
    }

    private fun detailText(remainingDays: Int?, remainingKm: Long?): String {
        val parts = mutableListOf<String>()
        if (remainingDays != null && remainingDays <= 14) {
            parts += if (remainingDays < 0) "${PersianUtils.toPersianDigits(-remainingDays)} روز گذشته"
            else "${PersianUtils.toPersianDigits(remainingDays)} روز مانده"
        }
        if (remainingKm != null && remainingKm <= 500) {
            parts += if (remainingKm < 0) "${PersianUtils.formatNumber(-remainingKm)} کیلومتر گذشته"
            else "${PersianUtils.formatNumber(remainingKm)} کیلومتر مانده"
        }
        return parts.joinToString(" • ")
    }

    suspend fun notifyAll(context: Context): Int {
        val snapshot = preferences.snapshot()
        if (!snapshot.notificationsEnabled) return 0
        val reminders = collectReminders()
        if (reminders.isEmpty()) return 0
        createChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        reminders.take(6).forEachIndexed { index, item ->
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("${item.vehicleName} • ${item.title}")
                .setContentText(item.detail.ifBlank { "برای جزئیات برنامه را باز کنید." })
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(if (item.overdue) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .build()
            try {
                manager.notify(1000 + index, notification)
            } catch (_: SecurityException) {
                // Notification permission not granted on Android 13+.
                return index
            }
        }
        return reminders.size
    }
}
