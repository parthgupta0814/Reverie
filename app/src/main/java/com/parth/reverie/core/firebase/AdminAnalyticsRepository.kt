package com.parth.reverie.core.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.parth.reverie.domain.models.AdminAnalyticsCalculator
import com.parth.reverie.domain.models.AdminConstants
import com.parth.reverie.domain.models.AdminDashboardMetrics
import com.parth.reverie.domain.models.AdminUserSummary
import com.parth.reverie.domain.models.UserActivityDayRecord
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Admin analytics repository reading strictly from privacy-safe aggregate collections:
 * - /admin_user_directory/{uid}
 * - /user_activity/{uid}/days/{dateIso} (and collectionGroup("days"))
 *
 * NEVER accesses private journal entries, affirmations, Mind Movie media, or Time Capsules.
 * All requests are doubly guarded by client JWT verification AND Firestore Security Rules.
 */
@Singleton
class AdminAnalyticsRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) {
    /**
     * Checks verified admin status using the signed Firebase Auth ID token (supports both
     * Firebase custom claim `admin == true` and verified designated admin email).
     */
    suspend fun isCurrentUserVerifiedAdmin(forceRefreshToken: Boolean = false): Boolean {
        val user = firebaseAuth.currentUser ?: return false
        if (user.isAnonymous) return false
        return runCatching {
            val token = user.getIdToken(forceRefreshToken).await()
            val hasCustomClaim = token.claims["admin"] == true
            val emailVerified = token.claims["email_verified"] == true || user.isEmailVerified
            val email = (token.claims["email"] as? String) ?: user.email
            AdminConstants.isVerifiedAdmin(
                email = email,
                emailVerified = emailVerified,
                hasAdminCustomClaim = hasCustomClaim,
            )
        }.getOrDefault(false)
    }

    suspend fun loadDashboardMetrics(trendWindowDays: Int = 14): Result<AdminDashboardMetrics> = runCatching {
        requireVerifiedAdmin()
        val today = LocalDate.now()
        val zoneId = ZoneId.systemDefault()
        // Need 30 days prior to the oldest trend point for rolling MAU calculation
        val earliestNeededDate = today.minusDays((trendWindowDays + 29).toLong()).toString()

        val usersSnap = firestore
            .collection(AdminConstants.COLLECTION_ADMIN_USER_DIRECTORY)
            .get()
            .await()
        val users = usersSnap.documents.mapNotNull { it.toAdminUserSummary() }

        // Prefer efficient collectionGroup query; if index is still building, fall back to bounded per-user day reads
        val activityDays = runCatching {
            firestore.collectionGroup(AdminConstants.SUBCOLLECTION_DAYS)
                .whereGreaterThanOrEqualTo("dateIso", earliestNeededDate)
                .get()
                .await()
                .documents
                .mapNotNull { it.toActivityDayRecord() }
        }.getOrElse {
            val fallback = mutableListOf<UserActivityDayRecord>()
            users.take(200).forEach { user ->
                runCatching {
                    val snap = firestore
                        .collection(AdminConstants.COLLECTION_USER_ACTIVITY)
                        .document(user.uid)
                        .collection(AdminConstants.SUBCOLLECTION_DAYS)
                        .whereGreaterThanOrEqualTo("dateIso", earliestNeededDate)
                        .get()
                        .await()
                    fallback.addAll(snap.documents.mapNotNull { it.toActivityDayRecord() })
                }
            }
            fallback
        }

        AdminAnalyticsCalculator.computeDashboardMetrics(
            users = users,
            activityDays = activityDays,
            today = today,
            zoneId = zoneId,
            trendWindowDays = trendWindowDays,
        )
    }

    suspend fun searchUsersByEmail(rawQuery: String): Result<List<AdminUserSummary>> = runCatching {
        requireVerifiedAdmin()
        val query = AdminConstants.normalizeEmail(rawQuery)
        if (query.isEmpty()) return@runCatching emptyList()

        // Prefix range match on emailLower
        val snap = firestore
            .collection(AdminConstants.COLLECTION_ADMIN_USER_DIRECTORY)
            .orderBy("emailLower")
            .startAt(query)
            .endAt("$query\uf8ff")
            .limit(25)
            .get()
            .await()

        snap.documents
            .mapNotNull { it.toAdminUserSummary() }
            .sortedByDescending { it.lastActiveEpochMs }
    }

    suspend fun getUserSummary(uid: String): Result<AdminUserSummary?> = runCatching {
        requireVerifiedAdmin()
        val snap = firestore
            .collection(AdminConstants.COLLECTION_ADMIN_USER_DIRECTORY)
            .document(uid)
            .get()
            .await()
        snap.toAdminUserSummary()
    }

    suspend fun getUserActivityHistory(uid: String): Result<List<UserActivityDayRecord>> = runCatching {
        requireVerifiedAdmin()
        val snap = firestore
            .collection(AdminConstants.COLLECTION_USER_ACTIVITY)
            .document(uid)
            .collection(AdminConstants.SUBCOLLECTION_DAYS)
            .get()
            .await()
        snap.documents
            .mapNotNull { it.toActivityDayRecord() }
            .sortedByDescending { it.dateIso }
    }

    private suspend fun requireVerifiedAdmin() {
        if (!isCurrentUserVerifiedAdmin()) {
            throw SecurityException("Administrator authorization required.")
        }
    }

    private fun DocumentSnapshot.toAdminUserSummary(): AdminUserSummary? {
        if (!exists()) return null
        val uidVal = getString("uid") ?: id
        return AdminUserSummary(
            uid = uidVal,
            displayName = getString("displayName").orEmpty(),
            email = getString("email").orEmpty(),
            photoUrl = getString("photoUrl")?.takeIf { it.isNotBlank() },
            createdAtEpochMs = getLong("createdAtEpochMs") ?: 0L,
            lastActiveEpochMs = getLong("lastActiveEpochMs") ?: 0L,
            lastActiveDateIso = getString("lastActiveDateIso").orEmpty(),
            totalActiveDays = (getLong("totalActiveDays") ?: 0L).toInt().coerceAtLeast(0),
        )
    }

    private fun DocumentSnapshot.toActivityDayRecord(): UserActivityDayRecord? {
        if (!exists()) return null
        val dateIso = getString("dateIso") ?: id
        val uid = getString("uid") ?: reference.parent.parent?.id.orEmpty()
        if (uid.isBlank() || dateIso.isBlank()) return null
        return UserActivityDayRecord(
            uid = uid,
            dateIso = dateIso,
            sessionCount = (getLong("sessionCount") ?: 1L).toInt().coerceAtLeast(1),
            firstSeenEpochMs = getTimestamp("firstSeenAt")?.toDate()?.time ?: 0L,
            lastSeenEpochMs = getTimestamp("lastSeenAt")?.toDate()?.time ?: 0L,
            lastEventType = getString("lastEventType") ?: UserActivityDayRecord.EVENT_APP_FOREGROUND,
            timezoneId = getString("timezoneId").orEmpty(),
        )
    }
}
