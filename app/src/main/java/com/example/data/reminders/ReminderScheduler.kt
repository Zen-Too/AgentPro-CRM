package com.example.data.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.Reminder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ReminderScheduler(private val appContext: Context) {

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleReminder(reminder: Reminder): Boolean {
        if (!hasNotificationPermission()) return false
        ReminderReceiver.ensureChannel(appContext)
        val effectiveDate = reminder.postponedUntil.ifBlank { reminder.dueDate }
        val triggerMillis = computeTriggerTimeMillis(effectiveDate, hourOfDay = 9, minute = 0)
            ?: return false
        if (triggerMillis <= System.currentTimeMillis()) return false

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = reminder.id.hashCode() and 0x7FFFFFFF
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, reminder.title)
            val detail = buildString {
                if (reminder.customerNameSnapshot.isNotBlank()) append(reminder.customerNameSnapshot)
                if (reminder.policyNumberSnapshot.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append("Policy ${reminder.policyNumberSnapshot}")
                }
                if (isNotEmpty()) append("\n")
                append("Due: $effectiveDate (Reminder only — verify payment separately)")
            }
            putExtra(ReminderReceiver.EXTRA_BODY, detail)
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelReminder(reminderId: String) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = reminderId.hashCode() and 0x7FFFFFFF
        val intent = Intent(appContext, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleTaskReminder(task: com.example.data.model.AgentTask): Boolean {
        if (!hasNotificationPermission()) return false
        ReminderReceiver.ensureChannel(appContext)
        val triggerMillis = computeTriggerTimeMillis(task.dueDate, hourOfDay = 9, minute = 0)
            ?: return false
        if (triggerMillis <= System.currentTimeMillis()) return false

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = ("task_${task.id}").hashCode() and 0x7FFFFFFF
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_TITLE, "${task.taskTypeEnum.label}: ${task.title}")
            putExtra(
                ReminderReceiver.EXTRA_BODY,
                listOfNotNull(
                    task.customerNameSnapshot.takeIf { it.isNotBlank() },
                    "Priority: ${task.priorityEnum.label}",
                    "Due: ${task.dueDate}",
                ).joinToString(" • ")
            )
            putExtra(ReminderReceiver.EXTRA_NOTIF_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelTaskReminder(taskId: String) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = ("task_$taskId").hashCode() and 0x7FFFFFFF
        val intent = Intent(appContext, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun computeTriggerTimeMillis(isoDate: String, hourOfDay: Int, minute: Int): Long? {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = sdf.parse(isoDate) ?: return null
            Calendar.getInstance().apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, hourOfDay)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        } catch (_: Exception) {
            null
        }
    }
}
