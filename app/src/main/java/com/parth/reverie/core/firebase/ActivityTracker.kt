package com.parth.reverie.core.firebase

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.parth.reverie.domain.models.AdminConstants
import com.parth.reverie.domain.models.UserActivityDayRecord
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Privacy-safe activity tracker recording meaningful authenticated user activity:
 * - Successful login / registration
 * - Application foreground session start (throttled to avoid noisy writes)
 *
 * Writes ONLY non-private metadata:
 * - /user_activity/{uid}/days/{YYYY-MM-DD} using serverTimestamp()
 * - /admin_user_directory/{uid} summary record (no journals, affirmations, media, or capsules)
 *
 * Queues an offline WorkManager retry whenever a network write cannot complete immediately.
 */
@Singleton
class ActivityTracker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastForegroundTrackEpochMs = AtomicLong(0L)
    private val minForegroundIntervalMs = 30L * 60L * 1000L // 30 minutes

    fun trackLoginAsync() {
        val user = firebaseAuth.currentUser ?: return
        if (user.isAnonymous) return
        lastForegroundTrackEpochMs.set(System.currentTimeMillis())
        scope.launch {
            recordActivity(
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                photoUrl = user.photoUrl?.toString().orEmpty(),
                createdAtEpochMs = user.metadata?.creationTimestamp ?: System.currentTimeMillis(),
                eventType = UserActivityDayRecord.EVENT_LOGIN,
            )
        }
    }

    fun trackAppForegroundAsync() {
        val user = firebaseAuth.currentUser ?: return
        if (user.isAnonymous) return
        val now = System.currentTimeMillis()
        val prev = lastForegroundTrackEpochMs.get()
        if (prev > 0L && (now - prev) < minForegroundIntervalMs) {
            return
        }
        if (!lastForegroundTrackEpochMs.compareAndSet(prev, now)) return

        scope.launch {
            recordActivity(
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                photoUrl = user.photoUrl?.toString().orEmpty(),
                createdAtEpochMs = user.metadata?.creationTimestamp ?: now,
                eventType = UserActivityDayRecord.EVENT_APP_FOREGROUND,
            )
        }
    }

    suspend fun syncDirectoryProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?,
        createdAtEpochMs: Long,
    ) {
        if (uid.isBlank() || email.isBlank()) return
        val todayIso = LocalDate.now().toString()
        val now = System.currentTimeMillis()
        val dirRef = firestore.collection(AdminConstants.COLLECTION_ADMIN_USER_DIRECTORY).document(uid)
        runCatching {
            val snap = dirRef.get().await()
            if (!snap.exists()) {
                dirRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName.take(100),
                        "email" to email.take(320),
                        "emailLower" to AdminConstants.normalizeEmail(email).take(320),
                        "photoUrl" to photoUrl.orEmpty().take(80_000),
                        "createdAtEpochMs" to createdAtEpochMs.coerceAtLeast(0L),
                        "lastActiveEpochMs" to now,
                        "lastActiveDateIso" to todayIso,
                        "totalActiveDays" to 1,
                    ),
                ).await()
            } else {
                dirRef.set(
                    mapOf(
                        "displayName" to displayName.take(100),
                        "email" to email.take(320),
                        "emailLower" to AdminConstants.normalizeEmail(email).take(320),
                        "photoUrl" to photoUrl.orEmpty().take(80_000),
                    ),
                    SetOptions.merge(),
                ).await()
            }
        }
    }

    private suspend fun recordActivity(
        uid: String,
        email: String,
        displayName: String,
        photoUrl: String,
        createdAtEpochMs: Long,
        eventType: String,
    ) {
        val success = writeActivityToFirestore(
            firestore = firestore,
            uid = uid,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl,
            createdAtEpochMs = createdAtEpochMs,
            eventType = eventType,
            dateIso = LocalDate.now().toString(),
            timezoneId = ZoneId.systemDefault().id,
        )
        if (!success) {
            enqueueRetryWorker(
                context = context,
                eventType = eventType,
                dateIso = LocalDate.now().toString(),
                timezoneId = ZoneId.systemDefault().id,
            )
        }
    }

    companion object {
        private const val WORK_NAME = "reverie_activity_retry"

        internal suspend fun writeActivityToFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            email: String,
            displayName: String,
            photoUrl: String,
            createdAtEpochMs: Long,
            eventType: String,
            dateIso: String,
            timezoneId: String,
        ): Boolean = runCatching {
            val nowMs = System.currentTimeMillis()
            val dayRef = firestore
                .collection(AdminConstants.COLLECTION_USER_ACTIVITY)
                .document(uid)
                .collection(AdminConstants.SUBCOLLECTION_DAYS)
                .document(dateIso)

            val existingDay = dayRef.get().await()
            val isNewActiveDay = !existingDay.exists()
            if (isNewActiveDay) {
                dayRef.set(
                    mapOf(
                        "uid" to uid,
                        "dateIso" to dateIso,
                        "firstSeenAt" to FieldValue.serverTimestamp(),
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "sessionCount" to 1,
                        "lastEventType" to eventType,
                        "timezoneId" to timezoneId.take(64),
                    ),
                ).await()
            } else {
                val nextCount = ((existingDay.getLong("sessionCount") ?: 1L) + 1L).coerceAtMost(5000L)
                dayRef.update(
                    mapOf(
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "sessionCount" to nextCount,
                        "lastEventType" to eventType,
                        "timezoneId" to timezoneId.take(64),
                    ),
                ).await()
            }

            // Update privacy-safe directory document
            val dirRef = firestore
                .collection(AdminConstants.COLLECTION_ADMIN_USER_DIRECTORY)
                .document(uid)
            val existingDir = dirRef.get().await()
            val totalDays = if (!existingDir.exists()) {
                1
            } else {
                val current = (existingDir.getLong("totalActiveDays") ?: 0L).toInt()
                if (isNewActiveDay) current + 1 else current.coerceAtLeast(1)
            }

            val cleanEmail = email.take(320)
            val cleanPhoto = photoUrl.take(80_000)
            if (!existingDir.exists()) {
                dirRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName.take(100),
                        "email" to cleanEmail,
                        "emailLower" to AdminConstants.normalizeEmail(cleanEmail).take(320),
                        "photoUrl" to cleanPhoto,
                        "createdAtEpochMs" to createdAtEpochMs.coerceAtLeast(0L),
                        "lastActiveEpochMs" to nowMs,
                        "lastActiveDateIso" to dateIso,
                        "totalActiveDays" to totalDays,
                    ),
                ).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "lastActiveEpochMs" to nowMs,
                    "lastActiveDateIso" to dateIso,
                    "totalActiveDays" to totalDays,
                )
                if (cleanEmail.isNotBlank()) {
                    updates["email"] = cleanEmail
                    updates["emailLower"] = AdminConstants.normalizeEmail(cleanEmail).take(320)
                }
                if (displayName.isNotBlank()) {
                    updates["displayName"] = displayName.take(100)
                }
                if (cleanPhoto.isNotBlank() && existingDir.getString("photoUrl").isNullOrBlank()) {
                    updates["photoUrl"] = cleanPhoto
                }
                dirRef.update(updates).await()
            }
            true
        }.getOrDefault(false)

        private fun enqueueRetryWorker(
            context: Context,
            eventType: String,
            dateIso: String,
            timezoneId: String,
        ) {
            val request = OneTimeWorkRequestBuilder<ActivityTrackingRetryWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .setInputData(
                    Data.Builder()
                        .putString("eventType", eventType)
                        .putString("dateIso", dateIso)
                        .putString("timezoneId", timezoneId)
                        .build(),
                )
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    WORK_NAME,
                    ExistingWorkPolicy.KEEP,
                    request,
                )
            }
        }
    }
}

/**
 * Offline-safe WorkManager retry worker ensuring activity events eventually reach Firestore
 * when connectivity returns.
 */
class ActivityTrackingRetryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val user = FirebaseAuth.getInstance().currentUser ?: return Result.success()
        if (user.isAnonymous) return Result.success()
        val eventType = inputData.getString("eventType") ?: UserActivityDayRecord.EVENT_APP_FOREGROUND
        val dateIso = inputData.getString("dateIso") ?: LocalDate.now().toString()
        val timezoneId = inputData.getString("timezoneId") ?: ZoneId.systemDefault().id

        val firestore = FirebaseFirestore.getInstance(
            FirebaseApp.getInstance(),
            REVERIE_FIRESTORE_DATABASE_ID,
        )
        val ok = ActivityTracker.writeActivityToFirestore(
            firestore = firestore,
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName.orEmpty(),
            photoUrl = user.photoUrl?.toString().orEmpty(),
            createdAtEpochMs = user.metadata?.creationTimestamp ?: System.currentTimeMillis(),
            eventType = eventType,
            dateIso = dateIso,
            timezoneId = timezoneId,
        )
        return if (ok) Result.success() else Result.retry()
    }
}
