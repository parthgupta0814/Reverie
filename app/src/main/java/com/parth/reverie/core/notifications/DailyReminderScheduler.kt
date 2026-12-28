package com.parth.reverie.core.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.parth.reverie.MainActivity
import com.parth.reverie.R
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.repositories.RitualRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

const val DAILY_REMINDER_CHANNEL_ID = "daily_reminders"
const val EXTRA_DAILY_HOUR = "extra_daily_hour"
const val EXTRA_DAILY_MINUTE = "extra_daily_minute"
private const val DAILY_REMINDER_REQUEST_CODE = 710_001

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DailyReminderEntryPoint {
    fun preferencesRepository(): PreferencesRepository
    fun ritualRepository(): RitualRepository
    fun dailyReminderScheduler(): DailyReminderScheduler
    fun ritualReminderScheduler(): RitualReminderScheduler
}

interface DailyReminderScheduler {
    fun scheduleDaily(hour: Int, minute: Int)
    fun cancelDaily()
    fun hasNotificationPermission(): Boolean
    fun areSystemNotificationsEnabled(): Boolean
}

@Singleton
class AlarmManagerDailyReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : DailyReminderScheduler {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    init {
        ensureNotificationChannel(context)
    }

    override fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    override fun areSystemNotificationsEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    override fun scheduleDaily(hour: Int, minute: Int) {
        cancelDaily()
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val triggerAt = nextDailyTriggerEpochMs(safeHour, safeMinute, ZonedDateTime.now())
        val pendingIntent = buildPendingIntent(context, safeHour, safeMinute)

        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canUseExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        }
    }

    override fun cancelDaily() {
        val intent = Intent(context, DailyReminderReceiver::class.java)
        val existing = PendingIntent.getBroadcast(
            context,
            DAILY_REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    companion object {
        fun nextDailyTriggerEpochMs(
            hour: Int,
            minute: Int,
            now: ZonedDateTime,
        ): Long {
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            var candidate = now.withHour(safeHour).withMinute(safeMinute).withSecond(0).withNano(0)
            if (!candidate.isAfter(now)) {
                candidate = candidate.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(DAILY_REMINDER_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    DAILY_REMINDER_CHANNEL_ID,
                    "Daily Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "A gentle daily check-in for your intentions and reflections."
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun buildPendingIntent(context: Context, hour: Int, minute: Int): PendingIntent {
            val intent = Intent(context, DailyReminderReceiver::class.java).apply {
                putExtra(EXTRA_DAILY_HOUR, hour)
                putExtra(EXTRA_DAILY_MINUTE, minute)
            }
            return PendingIntent.getBroadcast(
                context,
                DAILY_REMINDER_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                AlarmManagerDailyReminderScheduler.ensureNotificationChannel(context)
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    DailyReminderEntryPoint::class.java,
                )
                val prefs = entryPoint.preferencesRepository().preferences.first()
                if (!prefs.notificationsEnabled || !prefs.dailyRemindersEnabled) return@launch

                val canNotify = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }

                if (canNotify) {
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val contentIntent = PendingIntent.getActivity(
                        context,
                        DAILY_REMINDER_REQUEST_CODE,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    val notification = NotificationCompat.Builder(context, DAILY_REMINDER_CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_launcher_foreground)
                        .setContentTitle("A quiet moment for you")
                        .setContentText("Take a minute to revisit today's intention and rituals.")
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)
                        .setContentIntent(contentIntent)
                        .build()

                    NotificationManagerCompat.from(context).notify(
                        DAILY_REMINDER_REQUEST_CODE,
                        notification,
                    )
                }

                // Schedule the next day's reminder using the latest saved preference time
                entryPoint.dailyReminderScheduler().scheduleDaily(prefs.reminderHour, prefs.reminderMinute)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
