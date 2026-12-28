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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.parth.reverie.MainActivity
import com.parth.reverie.R
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.domain.repositories.TimeCapsuleRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

const val TIME_CAPSULE_CHANNEL_ID = "time_capsule_unlocks"
const val EXTRA_CAPSULE_ID = "extra_capsule_id"
const val EXTRA_CAPSULE_TITLE = "extra_capsule_title"
const val TIME_CAPSULE_NOTIFICATION_TITLE = "Your past self left you a letter."
private const val MAINTENANCE_WORK_NAME = "time_capsule_maintenance_periodic"

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TimeCapsuleEntryPoint {
    fun timeCapsuleRepository(): TimeCapsuleRepository
    fun timeCapsuleNotificationScheduler(): TimeCapsuleNotificationScheduler
}

interface TimeCapsuleNotificationScheduler {
    fun scheduleUnlockNotification(capsule: FutureCapsule)
    fun cancelForCapsule(capsuleId: Long)
    fun hasNotificationPermission(): Boolean
    fun ensureMaintenanceScheduled()
}

@Singleton
class AlarmManagerTimeCapsuleScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : TimeCapsuleNotificationScheduler {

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

    override fun scheduleUnlockNotification(capsule: FutureCapsule) {
        cancelForCapsule(capsule.id)
        if (capsule.id <= 0L) return
        if (capsule.resolvedStatus() != CapsuleStatus.SEALED) return
        if (capsule.notificationSentAtEpochMs != null) return

        val now = System.currentTimeMillis()
        if (capsule.unlockAtEpochMs <= now) {
            // Due now — enqueue immediate reconciliation so duplicate checks run cleanly
            enqueueImmediateReconciliation(context)
            return
        }

        val pendingIntent = buildPendingIntent(
            context = context,
            capsuleId = capsule.id,
            title = capsule.displayTitle(),
        )

        // Respect Android exact-alarm restrictions (never assume exact delivery is permitted)
        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canUseExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    capsule.unlockAtEpochMs,
                    pendingIntent,
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    capsule.unlockAtEpochMs,
                    pendingIntent,
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                capsule.unlockAtEpochMs,
                pendingIntent,
            )
        }
    }

    override fun cancelForCapsule(capsuleId: Long) {
        if (capsuleId <= 0L) return
        val intent = Intent(context, TimeCapsuleNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(capsuleId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    override fun ensureMaintenanceScheduled() {
        runCatching {
            val request = PeriodicWorkRequestBuilder<TimeCapsuleMaintenanceWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                MAINTENANCE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    companion object {
        fun requestCodeFor(capsuleId: Long): Int = (50_000L + capsuleId).toInt()

        fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(TIME_CAPSULE_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    TIME_CAPSULE_CHANNEL_ID,
                    "Time Capsule Unlocks",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Gentle notification when a sealed letter to your future self is ready to open."
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun buildPendingIntent(
            context: Context,
            capsuleId: Long,
            title: String,
        ): PendingIntent {
            val intent = Intent(context, TimeCapsuleNotificationReceiver::class.java).apply {
                putExtra(EXTRA_CAPSULE_ID, capsuleId)
                putExtra(EXTRA_CAPSULE_TITLE, title)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCodeFor(capsuleId),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun postUnlockNotificationIfAllowed(
            context: Context,
            capsuleId: Long,
            title: String,
        ): Boolean {
            ensureNotificationChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return false
            }
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CAPSULE_ID, capsuleId)
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                requestCodeFor(capsuleId),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, TIME_CAPSULE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(TIME_CAPSULE_NOTIFICATION_TITLE)
                .setContentText("\"$title\" is ready to open.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .build()

            NotificationManagerCompat.from(context).notify(requestCodeFor(capsuleId), notification)
            return true
        }

        fun enqueueImmediateReconciliation(context: Context) {
            runCatching {
                val request = OneTimeWorkRequestBuilder<TimeCapsuleMaintenanceWorker>().build()
                WorkManager.getInstance(context).enqueue(request)
            }
        }
    }
}

class TimeCapsuleNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val capsuleId = intent.getLongExtra(EXTRA_CAPSULE_ID, -1L)
        if (capsuleId <= 0L) return

        val pendingResult = goAsync()
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TimeCapsuleEntryPoint::class.java,
        )
        val repository = entryPoint.timeCapsuleRepository()
        val scheduler = entryPoint.timeCapsuleNotificationScheduler()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                repository.reconcileReadyCapsules(now)
                val capsule = repository.getCapsuleById(capsuleId) ?: return@launch
                if (capsule.notificationSentAtEpochMs != null) return@launch
                val effective = capsule.effectiveStatus(now)
                if (effective == CapsuleStatus.READY_TO_OPEN) {
                    val posted = AlarmManagerTimeCapsuleScheduler.postUnlockNotificationIfAllowed(
                        context = context,
                        capsuleId = capsule.id,
                        title = capsule.displayTitle(),
                    )
                    if (posted) {
                        repository.markNotificationSent(capsule.id, now)
                    }
                } else if (effective == CapsuleStatus.SEALED) {
                    // Device clock/timezone moved earlier — reschedule accurately
                    scheduler.scheduleUnlockNotification(capsule)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class TimeCapsuleRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            AlarmManagerTimeCapsuleScheduler.enqueueImmediateReconciliation(context)
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val entry = EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        DailyReminderEntryPoint::class.java,
                    )
                    val prefs = entry.preferencesRepository().preferences.firstOrNull()
                    if (prefs != null && prefs.notificationsEnabled && prefs.dailyRemindersEnabled) {
                        entry.dailyReminderScheduler().scheduleDaily(prefs.reminderHour, prefs.reminderMinute)
                    } else {
                        entry.dailyReminderScheduler().cancelDaily()
                    }
                    val rituals = entry.ritualRepository().getEnabledRitualsOnce()
                    rituals.filter { it.reminderEnabled }.forEach { ritual ->
                        entry.ritualReminderScheduler().scheduleForRitual(ritual)
                    }
                } catch (_: Exception) {
                    // Best effort inside broadcast receiver (e.g., Robolectric test contexts)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

/**
 * Background maintenance worker reconciling due capsules, preventing duplicate notifications,
 * and re-scheduling alarms after reboot, app update, or timezone changes.
 */
class TimeCapsuleMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            TimeCapsuleEntryPoint::class.java,
        )
        val repository = entryPoint.timeCapsuleRepository()
        val scheduler = entryPoint.timeCapsuleNotificationScheduler()
        val now = System.currentTimeMillis()

        repository.reconcileReadyCapsules(now)
        val capsules = repository.getAllCapsulesSnapshot()
        capsules.forEach { capsule ->
            when (capsule.effectiveStatus(now)) {
                CapsuleStatus.SEALED -> {
                    scheduler.scheduleUnlockNotification(capsule)
                    repository.markNotificationScheduled(capsule.id, true)
                }
                CapsuleStatus.READY_TO_OPEN -> {
                    if (capsule.notificationSentAtEpochMs == null) {
                        val posted = AlarmManagerTimeCapsuleScheduler.postUnlockNotificationIfAllowed(
                            context = applicationContext,
                            capsuleId = capsule.id,
                            title = capsule.displayTitle(),
                        )
                        if (posted) {
                            repository.markNotificationSent(capsule.id, now)
                        }
                    }
                }
                else -> scheduler.cancelForCapsule(capsule.id)
            }
        }
        return Result.success()
    }
}
