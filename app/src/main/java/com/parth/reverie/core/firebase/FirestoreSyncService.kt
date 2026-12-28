package com.parth.reverie.core.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.database.entity.AffirmationEntity
import com.parth.reverie.core.database.entity.CapsuleReplyEntity
import com.parth.reverie.core.database.entity.DailyProgressEntity
import com.parth.reverie.core.database.entity.FutureCapsuleEntity
import com.parth.reverie.core.database.entity.JournalEntryEntity
import com.parth.reverie.core.database.entity.RitualEntity
import com.parth.reverie.core.database.entity.RitualSessionEntity
import com.parth.reverie.core.database.entity.VisionBoardEntity
import com.parth.reverie.domain.models.AuthAccountState
import com.parth.reverie.domain.models.CloudMediaSyncPolicy
import com.parth.reverie.domain.models.CloudSyncConflictResolver
import com.parth.reverie.domain.models.ProEntitlement
import com.parth.reverie.domain.models.SyncConflictResolution
import com.parth.reverie.domain.models.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

const val REVERIE_FIRESTORE_DATABASE_ID = "reverie-db"

data class CloudSyncCounts(
    val uploaded: Int,
    val restored: Int,
    val syncedAtEpochMs: Long,
)

/**
 * Cloud Firestore synchronization service backed by the named database "reverie-db".
 *
 * Design guarantees:
 * - Room remains the single local source of truth; Firestore provides backup & cross-device sync.
 * - Every document lives strictly under /users/{uid}/... (isolated by Firebase Auth UID).
 * - Vision board media files stay local-only (metadata synced with mediaSyncStatus = "LOCAL_ONLY").
 * - Time Capsule sealed letters are never overwritten once sealed; replies sync as immutable docs.
 * - Pro entitlements are READ-ONLY from /users/{uid}/entitlements/current.
 */
@Singleton
class FirestoreSyncService @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val database: ReverieDatabase,
) {
    suspend fun syncUserData(
        uid: String,
        accountState: AuthAccountState,
        preferences: UserPreferences,
        nowEpochMs: Long,
    ): CloudSyncCounts {
        val userRef = firestore.collection("users").document(uid)
        var uploaded = 0
        var restored = 0

        // 1. User profile & preferences (non-sensitive settings only)
        val profileDoc = mapOf(
            "uid" to uid,
            "displayName" to (preferences.userName.ifBlank { accountState.displayName.orEmpty() }).take(100),
            "email" to accountState.email?.take(320),
            "primaryIntention" to preferences.primaryIntentionId.take(64),
            "customIntention" to preferences.customIntention.take(200),
            "isAnonymous" to accountState.isAnonymous,
            "onboardingCompleted" to preferences.onboardingCompleted,
            "themeMode" to preferences.themeMode.storageValue,
            "remindersEnabled" to preferences.dailyRemindersEnabled,
            "audioEnabled" to preferences.audioAmbientEnabled,
            "breathingMusicEnabled" to preferences.breathingMusicEnabled,
            "breathingVoiceEnabled" to preferences.breathingVoiceEnabled,
            "breathingMusicVolume" to preferences.breathingMusicVolume.toDouble(),
            "breathingVoiceVolume" to preferences.breathingVoiceVolume.toDouble(),
            "lastSyncedAtEpochMs" to nowEpochMs,
            "schemaVersion" to ReverieDatabase.DATABASE_VERSION,
            "updatedAtEpochMs" to nowEpochMs,
        )
        userRef.set(profileDoc, SetOptions.merge()).await()
        uploaded++

        // 2. Journal entries (published + drafts) with timestamp conflict resolution
        val localJournal = database.journalEntryDao().observeAll().first() +
            database.journalEntryDao().observeDrafts().first()
        val remoteJournalSnap = userRef.collection("journalEntries").get().await()
        val remoteJournalMap = remoteJournalSnap.documents.associateBy { it.id }

        localJournal.forEach { entry ->
            val docId = entry.id.toString()
            val remote = remoteJournalMap[docId]
            val remoteUpdated = remote?.getLong("updatedAtEpochMs") ?: -1L
            val remoteVersion = (remote?.getLong("version") ?: 0L).toInt()
            val decision = if (remote == null) {
                SyncConflictResolution.LOCAL_WINS
            } else {
                CloudSyncConflictResolver.resolve(entry.updatedAtEpochMs, 1, remoteUpdated, remoteVersion)
            }
            if (decision == SyncConflictResolution.LOCAL_WINS) {
                userRef.collection("journalEntries").document(docId).set(
                    mapOf(
                        "id" to entry.id,
                        "category" to entry.category.take(64),
                        "title" to entry.title.take(300),
                        "body" to entry.body.take(20_000),
                        "moodTag" to entry.moodTag?.take(64),
                        "angelNumber" to entry.angelNumber?.take(20),
                        "wentWellPrompt" to entry.wentWellPrompt.take(5_000),
                        "tomorrowFocusPrompt" to entry.tomorrowFocusPrompt.take(5_000),
                        "notes" to entry.notes.take(5_000),
                        "entryDateIso" to entry.entryDateIso.take(20),
                        "entryTime24h" to entry.entryTime24h.take(10),
                        "emotionTagsCsv" to entry.emotionTagsCsv.take(300),
                        "isPinned" to entry.isPinned,
                        "isDraft" to entry.isDraft,
                        "createdAtEpochMs" to entry.createdAtEpochMs,
                        "updatedAtEpochMs" to entry.updatedAtEpochMs,
                        "version" to (remoteVersion + 1).coerceAtLeast(1),
                    ),
                ).await()
                uploaded++
            }
        }
        val localJournalIds = localJournal.map { it.id.toString() }.toSet()
        remoteJournalSnap.documents.forEach { doc ->
            val id = doc.getLong("id") ?: return@forEach
            val remoteUpdated = doc.getLong("updatedAtEpochMs") ?: 0L
            val localExisting = localJournal.firstOrNull { it.id == id }
            if (doc.id !in localJournalIds || (localExisting != null && remoteUpdated > localExisting.updatedAtEpochMs)) {
                database.journalEntryDao().upsert(
                    JournalEntryEntity(
                        id = id,
                        category = doc.getString("category").orEmpty(),
                        title = doc.getString("title").orEmpty(),
                        body = doc.getString("body").orEmpty(),
                        moodTag = doc.getString("moodTag"),
                        angelNumber = doc.getString("angelNumber"),
                        wentWellPrompt = doc.getString("wentWellPrompt").orEmpty(),
                        tomorrowFocusPrompt = doc.getString("tomorrowFocusPrompt").orEmpty(),
                        notes = doc.getString("notes").orEmpty(),
                        entryDateIso = doc.getString("entryDateIso").orEmpty(),
                        entryTime24h = doc.getString("entryTime24h") ?: "09:00",
                        emotionTagsCsv = doc.getString("emotionTagsCsv").orEmpty(),
                        isPinned = doc.getBoolean("isPinned") ?: false,
                        isDraft = doc.getBoolean("isDraft") ?: false,
                        createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: nowEpochMs,
                        updatedAtEpochMs = remoteUpdated,
                    ),
                )
                restored++
            }
        }

        // 3. Rituals & History
        val localRituals = database.ritualDao().observeAll().first()
        localRituals.forEach { ritual ->
            userRef.collection("rituals").document(ritual.id.toString()).set(
                mapOf(
                    "id" to ritual.id,
                    "title" to ritual.title.take(200),
                    "description" to ritual.description.take(1_000),
                    "ritualType" to ritual.ritualType.take(64),
                    "promptText" to ritual.promptText.take(2_000),
                    "affirmationText" to ritual.affirmationText.take(2_000),
                    "scheduledTimeOfDay" to ritual.scheduledTimeOfDay.take(32),
                    "durationMinutes" to ritual.durationMinutes.coerceIn(0, 480),
                    "isEnabled" to ritual.isEnabled,
                    "repetitionsPerSession" to ritual.repetitionsPerSession.coerceIn(0, 1000),
                    "sessionsPerDay" to ritual.sessionsPerDay.coerceIn(0, 24),
                    "sessionNamesCsv" to ritual.sessionNamesCsv.take(1_000),
                    "sessionRepetitionsCsv" to ritual.sessionRepetitionsCsv.take(200),
                    "scheduleDaysMask" to ritual.scheduleDaysMask.coerceIn(0, 127),
                    "reminderEnabled" to ritual.reminderEnabled,
                    "reminderTimesCsv" to ritual.reminderTimesCsv.take(200),
                    "startDateIso" to ritual.startDateIso.take(20),
                    "endDateIso" to ritual.endDateIso?.take(20),
                    "updatedAtEpochMs" to nowEpochMs,
                    "version" to 1,
                ),
                SetOptions.merge(),
            ).await()
            uploaded++
        }

        val remoteRituals = userRef.collection("rituals").get().await()
        val localRitualIds = localRituals.map { it.id }.toSet()
        remoteRituals.documents.forEach { doc ->
            val id = doc.getLong("id") ?: return@forEach
            if (id !in localRitualIds) {
                database.ritualDao().upsert(
                    RitualEntity(
                        id = id,
                        title = doc.getString("title").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        scheduledTimeOfDay = doc.getString("scheduledTimeOfDay") ?: "MORNING",
                        durationMinutes = (doc.getLong("durationMinutes") ?: 10L).toInt(),
                        isEnabled = doc.getBoolean("isEnabled") ?: true,
                        ritualType = doc.getString("ritualType") ?: "CUSTOM",
                        promptText = doc.getString("promptText").orEmpty(),
                        affirmationText = doc.getString("affirmationText").orEmpty(),
                        repetitionsPerSession = (doc.getLong("repetitionsPerSession") ?: 3L).toInt(),
                        sessionsPerDay = (doc.getLong("sessionsPerDay") ?: 1L).toInt(),
                        sessionNamesCsv = doc.getString("sessionNamesCsv") ?: "Session 1",
                        sessionRepetitionsCsv = doc.getString("sessionRepetitionsCsv").orEmpty(),
                        scheduleDaysMask = (doc.getLong("scheduleDaysMask") ?: 127L).toInt(),
                        reminderEnabled = doc.getBoolean("reminderEnabled") ?: false,
                        reminderTimesCsv = doc.getString("reminderTimesCsv").orEmpty(),
                        startDateIso = doc.getString("startDateIso").orEmpty(),
                        endDateIso = doc.getString("endDateIso"),
                        createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: nowEpochMs,
                        updatedAtEpochMs = doc.getLong("updatedAtEpochMs") ?: nowEpochMs,
                    ),
                )
                restored++
            }
        }

        // 4. Affirmations (custom + favorited)
        val localAffirmations = database.affirmationDao().observeAll().first()
            .filter { it.isCustom || it.isFavorite }
        localAffirmations.forEach { aff ->
            userRef.collection("affirmations").document(aff.id.toString()).set(
                mapOf(
                    "id" to aff.id,
                    "text" to aff.text.take(1_000),
                    "category" to aff.category.take(64),
                    "isFavorite" to aff.isFavorite,
                    "isCustom" to aff.isCustom,
                    "createdAtEpochMs" to aff.createdAtEpochMs,
                    "updatedAtEpochMs" to nowEpochMs,
                    "version" to 1,
                ),
                SetOptions.merge(),
            ).await()
            uploaded++
        }

        val remoteAffirmations = userRef.collection("affirmations").get().await()
        val localAffIds = database.affirmationDao().observeAll().first().map { it.id }.toSet()
        remoteAffirmations.documents.forEach { doc ->
            val id = doc.getLong("id") ?: return@forEach
            if (id !in localAffIds) {
                database.affirmationDao().upsert(
                    AffirmationEntity(
                        id = id,
                        text = doc.getString("text").orEmpty(),
                        category = doc.getString("category") ?: "wellbeing",
                        isFavorite = doc.getBoolean("isFavorite") ?: false,
                        isCustom = doc.getBoolean("isCustom") ?: true,
                        createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: nowEpochMs,
                    ),
                )
                restored++
            }
        }

        // 5. Daily Progress & Streaks
        val localProgress = database.dailyProgressDao().observeAll().first().take(365)
        localProgress.forEach { progress ->
            userRef.collection("dailyProgress").document(progress.dateIso).set(
                mapOf(
                    "dateIso" to progress.dateIso,
                    "completedRitualsCount" to progress.completedRitualsCount,
                    "totalRitualsCount" to progress.totalRitualsCount,
                    "intentionText" to progress.intentionText.take(500),
                    "mindfulMinutes" to progress.mindfulMinutes,
                    "updatedAtEpochMs" to progress.updatedAtEpochMs,
                    "version" to 1,
                ),
                SetOptions.merge(),
            ).await()
            uploaded++
        }
        val remoteProgress = userRef.collection("dailyProgress").get().await()
        val localProgressDates = localProgress.map { it.dateIso }.toSet()
        remoteProgress.documents.forEach { doc ->
            val dateIso = doc.getString("dateIso") ?: return@forEach
            if (dateIso !in localProgressDates) {
                database.dailyProgressDao().upsert(
                    DailyProgressEntity(
                        dateIso = dateIso,
                        completedRitualsCount = (doc.getLong("completedRitualsCount") ?: 0L).toInt(),
                        totalRitualsCount = (doc.getLong("totalRitualsCount") ?: 0L).toInt(),
                        intentionText = doc.getString("intentionText").orEmpty(),
                        mindfulMinutes = (doc.getLong("mindfulMinutes") ?: 0L).toInt(),
                        updatedAtEpochMs = doc.getLong("updatedAtEpochMs") ?: nowEpochMs,
                    ),
                )
                restored++
            }
        }

        // 6. Vision Boards metadata ONLY (large local media stays on device safely!)
        val localBoards = database.visionBoardDao().observeAll().first()
        localBoards.forEach { board ->
            val slides = database.visionSlideDao().observeByBoard(board.id).first()
            val hasLocalMedia = slides.any { !it.imagePath.isNullOrBlank() }
            val slidesMeta = JSONArray()
            slides.forEach { s ->
                slidesMeta.put(
                    JSONObject()
                        .put("id", s.id)
                        .put("sortOrder", s.sortOrder)
                        .put("affirmationText", s.affirmationText)
                        .put("caption", s.caption)
                        .put("durationSeconds", s.durationSeconds)
                        .put("hasLocalImage", !s.imagePath.isNullOrBlank()),
                )
            }
            userRef.collection("visionBoards").document(board.id.toString()).set(
                mapOf(
                    "id" to board.id,
                    "title" to board.title.take(200),
                    "description" to board.description.take(1_000),
                    "slideDurationSeconds" to board.slideDurationSeconds,
                    "backgroundMusicTitle" to board.backgroundMusicTitle.take(200),
                    "backgroundMusicEnabled" to board.backgroundMusicEnabled,
                    "repeatEnabled" to board.repeatEnabled,
                    "slideCount" to slides.size,
                    "slidesMetaJson" to slidesMeta.toString().take(CloudMediaSyncPolicy.MAX_INLINE_METADATA_BYTES),
                    "mediaSyncStatus" to CloudMediaSyncPolicy.resolveBoardMediaStatus(hasLocalMedia),
                    "createdAtEpochMs" to board.createdAtEpochMs,
                    "updatedAtEpochMs" to board.updatedAtEpochMs,
                    "version" to 1,
                ),
                SetOptions.merge(),
            ).await()
            uploaded++
        }

        // 7. Time Capsules & Immutable Replies
        val localCapsules = database.futureCapsuleDao().getAllSnapshot()
        val remoteCapsulesSnap = userRef.collection("timeCapsules").get().await()
        val remoteCapsuleMap = remoteCapsulesSnap.documents.associateBy { it.getLong("id") }

        localCapsules.forEach { capsule ->
            val docRef = userRef.collection("timeCapsules").document(capsule.id.toString())
            val remoteDoc = remoteCapsuleMap[capsule.id]
            val remoteStatus = remoteDoc?.getString("status")
            if (remoteDoc == null || (remoteStatus == "DRAFT" && capsule.status in listOf("DRAFT", "SEALED"))) {
                docRef.set(
                    mapOf(
                        "id" to capsule.id,
                        "title" to capsule.title.take(300),
                        "lifeNowText" to capsule.lifeNowText.take(15_000),
                        "goalsText" to capsule.goalsText.take(15_000),
                        "body" to capsule.body.take(20_000),
                        "presetType" to capsule.presetType.take(32),
                        "unlockAtEpochMs" to capsule.unlockAtEpochMs,
                        "status" to capsule.status,
                        "openingZoneId" to capsule.openingZoneId.take(64),
                        "hasVoiceNote" to !capsule.voiceRecordingPath.isNullOrBlank(),
                        "voiceRecordingDurationMs" to capsule.voiceRecordingDurationMs.coerceIn(0L, 15_000L),
                        "sealedAtEpochMs" to capsule.sealedAtEpochMs,
                        "openedAtEpochMs" to capsule.openedAtEpochMs,
                        "createdAtEpochMs" to capsule.createdAtEpochMs,
                        "updatedAtEpochMs" to capsule.updatedAtEpochMs,
                        "version" to 1,
                    ),
                ).await()
                uploaded++
            } else if (remoteStatus != "OPENED" && capsule.status != "DRAFT") {
                // Only advance non-immutable lifecycle fields on already-sealed capsules
                docRef.set(
                    mapOf(
                        "status" to capsule.status,
                        "openedAtEpochMs" to capsule.openedAtEpochMs,
                        "updatedAtEpochMs" to capsule.updatedAtEpochMs,
                    ),
                    SetOptions.merge(),
                ).await()
            }

            // Replies are strictly immutable once created — skip IDs already stored remotely
            val remoteReplyIds = docRef.collection("replies").get().await()
                .documents.mapTo(mutableSetOf()) { it.id }
            val replies = database.capsuleReplyDao().observeByCapsule(capsule.id).first()
            replies.forEach { reply ->
                val replyDocId = reply.id.toString()
                if (replyDocId !in remoteReplyIds) {
                    docRef.collection("replies").document(replyDocId).set(
                        mapOf(
                            "id" to reply.id,
                            "capsuleId" to reply.capsuleId,
                            "body" to reply.body.take(10_000),
                            "createdAtEpochMs" to reply.createdAtEpochMs,
                        ),
                    ).await()
                    uploaded++
                }
            }
        }

        val localCapsuleIds = localCapsules.map { it.id }.toSet()
        remoteCapsulesSnap.documents.forEach { doc ->
            val id = doc.getLong("id") ?: return@forEach
            if (id !in localCapsuleIds) {
                database.futureCapsuleDao().upsert(
                    FutureCapsuleEntity(
                        id = id,
                        title = doc.getString("title").orEmpty(),
                        lifeNowText = doc.getString("lifeNowText").orEmpty(),
                        goalsText = doc.getString("goalsText").orEmpty(),
                        body = doc.getString("body").orEmpty(),
                        presetType = doc.getString("presetType") ?: "DAYS_30",
                        unlockAtEpochMs = doc.getLong("unlockAtEpochMs") ?: nowEpochMs,
                        status = doc.getString("status") ?: "SEALED",
                        openingZoneId = doc.getString("openingZoneId").orEmpty(),
                        sealedAtEpochMs = doc.getLong("sealedAtEpochMs"),
                        openedAtEpochMs = doc.getLong("openedAtEpochMs"),
                        createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: nowEpochMs,
                        updatedAtEpochMs = doc.getLong("updatedAtEpochMs") ?: nowEpochMs,
                    ),
                )
                restored++
            }
            val remoteReplies = userRef.collection("timeCapsules").document(id.toString())
                .collection("replies").get().await()
            remoteReplies.documents.forEach { rDoc ->
                val replyId = rDoc.getLong("id") ?: return@forEach
                database.capsuleReplyDao().insert(
                    CapsuleReplyEntity(
                        id = replyId,
                        capsuleId = id,
                        body = rDoc.getString("body").orEmpty(),
                        createdAtEpochMs = rDoc.getLong("createdAtEpochMs") ?: nowEpochMs,
                    ),
                )
            }
        }

        // Clear processed queue items after successful full sync
        database.syncQueueDao().clearAll()

        return CloudSyncCounts(
            uploaded = uploaded,
            restored = restored,
            syncedAtEpochMs = nowEpochMs,
        )
    }

    /**
     * Strictly read-only fetch of server-managed Pro entitlement state.
     * Clients can NEVER create or modify entitlement documents.
     */
    suspend fun fetchProEntitlement(uid: String): ProEntitlement = runCatching {
        val snap = firestore.collection("users").document(uid)
            .collection("entitlements").document("current")
            .get().await()
        if (!snap.exists()) {
            ProEntitlement(isPro = false, tier = "FREE", source = "SERVER")
        } else {
            val isPro = snap.getBoolean("isPro") ?: false
            val tier = snap.getString("tier") ?: if (isPro) "PRO" else "FREE"
            val expiresAt = snap.getLong("expiresAtEpochMs")
            val active = isPro && (expiresAt == null || expiresAt > System.currentTimeMillis())
            ProEntitlement(
                isPro = active,
                tier = if (active) tier else "FREE",
                expiresAtEpochMs = expiresAt,
                verifiedAtEpochMs = snap.getLong("verifiedAtEpochMs"),
                source = "SERVER",
            )
        }
    }.getOrDefault(ProEntitlement(isPro = false, tier = "FREE", source = "SERVER"))

    /**
     * Deletes all user-owned Firestore documents prior to Firebase Auth account deletion.
     */
    suspend fun deleteAllUserCloudData(uid: String) {
        val userRef = firestore.collection("users").document(uid)
        val collections = listOf(
            "journalEntries",
            "rituals",
            "ritualHistory",
            "affirmations",
            "dailyProgress",
            "visionBoards",
        )
        collections.forEach { name ->
            val snap = userRef.collection(name).get().await()
            snap.documents.forEach { it.reference.delete().await() }
        }
        val capsulesSnap = userRef.collection("timeCapsules").get().await()
        capsulesSnap.documents.forEach { capsuleDoc ->
            val repliesSnap = capsuleDoc.reference.collection("replies").get().await()
            repliesSnap.documents.forEach { it.reference.delete().await() }
            capsuleDoc.reference.delete().await()
        }
        userRef.delete().await()
    }
}
