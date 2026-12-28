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
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.sessionPlans
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

const val RITUAL_REMINDER_CHANNEL_ID = "ritual_reminders"
const val EXTRA_RITUAL_ID = "extra_ritual_id"
const val EXTRA_SESSION_INDEX = "extra_session_index"
const val EXTRA_RITUAL_TITLE = "extra_ritual_title"
const val EXTRA_SESSION_NAME = "extra_session_name"
const val EXTRA_TIME_24H = "extra_time_24h"
const val EXTRA_DAYS_MASK = "extra_days_mask"

interface RitualReminderScheduler {
    fun scheduleForRitual(ritual: Ritual)
    fun cancelForRitual(ritualId: Long, maxSessions: Int = 12)
    fun hasNotificationPermission(): Boolean
}

@Singleton
class AlarmManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : RitualReminderScheduler {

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

    override fun scheduleForRitual(ritual: Ritual) {
        // Always cancel old alarms for this ritual before scheduling updated times
        cancelForRitual(ritual.id)
        if (!ritual.isEnabled || !ritual.reminderEnabled || ritual.scheduleDaysMask == 0) return

        val now = ZonedDateTime.now()
        ritual.sessionPlans().forEach { plan ->
            val parsed = DateUtils.parseTime24h(plan.reminderTime24h) ?: return@forEach
            val triggerAt = ReminderScheduleCalculator.nextTriggerEpochMs(
                hour = parsed.first,
                minute = parsed.second,
                daysMask = ritual.scheduleDaysMask,
                now = now,
            ) ?: return@forEach

            val pendingIntent = buildPendingIntent(
                context = context,
                ritualId = ritual.id,
                sessionIndex = plan.index,
                ritualTitle = ritual.title,
                sessionName = plan.name,
                time24h = plan.reminderTime24h.orEmpty(),
                daysMask = ritual.scheduleDaysMask,
            )

            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        }
    }

    override fun cancelForRitual(ritualId: Long, maxSessions: Int) {
        for (index in 0 until maxSessions) {
            val intent = Intent(context, RitualReminderReceiver::class.java)
            val requestCode = requestCodeFor(ritualId, index)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }

    companion object {
        fun requestCodeFor(ritualId: Long, sessionIndex: Int): Int =
            ((ritualId * 31L) + sessionIndex).toInt()

        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(RITUAL_REMINDER_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    RITUAL_REMINDER_CHANNEL_ID,
                    "Ritual Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Gentle reminders for your scheduled daily rituals."
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun buildPendingIntent(
            context: Context,
            ritualId: Long,
            sessionIndex: Int,
            ritualTitle: String,
            sessionName: String,
            time24h: String,
            daysMask: Int,
        ): PendingIntent {
            val intent = Intent(context, RitualReminderReceiver::class.java).apply {
                putExtra(EXTRA_RITUAL_ID, ritualId)
                putExtra(EXTRA_SESSION_INDEX, sessionIndex)
                putExtra(EXTRA_RITUAL_TITLE, ritualTitle)
                putExtra(EXTRA_SESSION_NAME, sessionName)
                putExtra(EXTRA_TIME_24H, time24h)
                putExtra(EXTRA_DAYS_MASK, daysMask)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCodeFor(ritualId, sessionIndex),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

class RitualReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmManagerReminderScheduler.ensureNotificationChannel(context)

        val ritualId = intent.getLongExtra(EXTRA_RITUAL_ID, -1L)
        val sessionIndex = intent.getIntExtra(EXTRA_SESSION_INDEX, 0)
        val title = intent.getStringExtra(EXTRA_RITUAL_TITLE).orEmpty().ifBlank { "Time for your ritual" }
        val sessionName = intent.getStringExtra(EXTRA_SESSION_NAME).orEmpty().ifBlank { "Daily Practice" }
        val time24h = intent.getStringExtra(EXTRA_TIME_24H).orEmpty()
        val daysMask = intent.getIntExtra(EXTRA_DAYS_MASK, 127)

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
                AlarmManagerReminderScheduler.requestCodeFor(ritualId, sessionIndex),
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, RITUAL_REMINDER_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText("A quiet moment for $sessionName.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            NotificationManagerCompat.from(context).notify(
                AlarmManagerReminderScheduler.requestCodeFor(ritualId, sessionIndex),
                notification,
            )
        }

        // Schedule next occurrence if valid
        val parsed = DateUtils.parseTime24h(time24h)
        if (ritualId > 0L && parsed != null && daysMask != 0) {
            val nextTrigger = ReminderScheduleCalculator.nextTriggerEpochMs(
                hour = parsed.first,
                minute = parsed.second,
                daysMask = daysMask,
                now = ZonedDateTime.now().plusMinutes(1),
            )
            if (nextTrigger != null) {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val nextIntent = AlarmManagerReminderScheduler.buildPendingIntent(
                    context = context,
                    ritualId = ritualId,
                    sessionIndex = sessionIndex,
                    ritualTitle = title,
                    sessionName = sessionName,
                    time24h = time24h,
                    daysMask = daysMask,
                )
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextTrigger,
                    nextIntent,
                )
            }
        }
    }
}
