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
import com.parth.reverie.core.database.entity.UserProfileEntity
import com.parth.reverie.core.database.entity.VisionBoardEntity
import com.parth.reverie.domain.models.AuthAccountState
import com.parth.reverie.domain.models.CloudMediaSyncPolicy
import com.parth.reverie.domain.models.CloudSyncConflictResolver
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.ProEntitlement
import com.parth.reverie.domain.models.SyncConflictResolution
import com.parth.reverie.domain.models.SyncOperation
import com.parth.reverie.domain.models.SyncQueueRecord
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.repositories.PreferencesRepository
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
    val remoteOnboardingCompleted: Boolean = false,
)

/**
 * Cloud Firestore synchronization service backed by the named database "reverie-db".
 *
 * Design guarantees:
 * - Every document lives strictly under /users/{uid}/... (isolated by Firebase Auth UID).
 * - Automatically restores profile (name, email, avatar URL, multiple goals, onboarding flag),
 *   preferences, journal entries, rituals, affirmations, daily progress, vision board metadata,
 *   and time capsules + immutable replies on sign-in.
 * - Propagates queued DELETE operations so removed records do not reappear on future syncs.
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
        preferencesRepository: PreferencesRepository,
        nowEpochMs: Long,
    ): CloudSyncCounts {
        val userRef = firestore.collection("users").document(uid)
        var uploaded = 0
        var restored = 0

        // 0. Apply queued DELETE operations first so deleted records are not resurrected
        val queuedDeletes = database.syncQueueDao().getAll()
            .filter { SyncOperation.fromStorage(it.operation) == SyncOperation.DELETE }
        val deletedKeys = queuedDeletes.map { it.entityType to it.entityId }.toSet()
        queuedDeletes.forEach { item ->
            val collectionName = when (item.entityType) {
                SyncQueueRecord.TYPE_JOURNAL -> "journalEntries"
                SyncQueueRecord.TYPE_RITUAL -> "rituals"
                SyncQueueRecord.TYPE_AFFIRMATION -> "affirmations"
                SyncQueueRecord.TYPE_VISION_BOARD -> "visionBoards"
                SyncQueueRecord.TYPE_TIME_CAPSULE -> "timeCapsules"
                else -> null
            }
            if (collectionName != null) {
                runCatching {
                    val docRef = userRef.collection(collectionName).document(item.entityId)
                    if (collectionName == "timeCapsules") {
                        docRef.collection("replies").get().await().documents.forEach {
                            it.reference.delete().await()
                        }
                    }
                    docRef.delete().await()
                }
            }
        }

        // 1. User profile & preferences (bidirectional merge by updatedAtEpochMs)
        val localProfile = database.userProfileDao().getProfile()
        val remoteProfileSnap = userRef.get().await()
        val remoteProfileUpdated = remoteProfileSnap.getLong("updatedAtEpochMs") ?: -1L
        val localProfileUpdated = localProfile?.updatedAtEpochMs ?: 0L
        val remoteOnboardingDone = remoteProfileSnap.getBoolean("onboardingCompleted") == true

        val shouldRestoreProfile = remoteProfileSnap.exists() &&
            (localProfile == null || remoteProfileUpdated > localProfileUpdated)

        var effectivePrefs = preferences
        if (shouldRestoreProfile) {
            val remoteName = remoteProfileSnap.getString("displayName").orEmpty()
                .ifBlank { accountState.displayName.orEmpty() }
            val remotePrimary = remoteProfileSnap.getString("primaryIntention").orEmpty()
            val remoteGoalsCsv = remoteProfileSnap.getString("selectedGoalsCsv").orEmpty()
            val remoteGoals = GoalSelectionCodec.decode(remoteGoalsCsv, remotePrimary)
            val remoteCustom = remoteProfileSnap.getString("customIntention").orEmpty()
            val remotePhotoUrl = remoteProfileSnap.getString("photoUrl").orEmpty()
            val remoteTheme = ThemeMode.fromStorageValue(remoteProfileSnap.getString("themeMode"))
            val remoteNotifEnabled = remoteProfileSnap.getBoolean("notificationsEnabled") ?: preferences.notificationsEnabled
            val remoteRemindersEnabled = remoteProfileSnap.getBoolean("remindersEnabled") ?: preferences.dailyRemindersEnabled
            val remoteHour = (remoteProfileSnap.getLong("reminderHour") ?: preferences.reminderHour.toLong()).toInt().coerceIn(0, 23)
            val remoteMinute = (remoteProfileSnap.getLong("reminderMinute") ?: preferences.reminderMinute.toLong()).toInt().coerceIn(0, 59)
            val remoteAudioEnabled = remoteProfileSnap.getBoolean("audioEnabled") ?: preferences.audioAmbientEnabled
            val remoteAudioVol = (remoteProfileSnap.getDouble("audioVolume") ?: preferences.audioVolume.toDouble()).toFloat().coerceIn(0f, 1f)
            val remoteBreathMusic = remoteProfileSnap.getBoolean("breathingMusicEnabled") ?: preferences.breathingMusicEnabled
            val remoteBreathVoice = remoteProfileSnap.getBoolean("breathingVoiceEnabled") ?: preferences.breathingVoiceEnabled
            val remoteBreathMusicVol = (remoteProfileSnap.getDouble("breathingMusicVolume") ?: preferences.breathingMusicVolume.toDouble()).toFloat().coerceIn(0f, 1f)
            val remoteBreathVoiceVol = (remoteProfileSnap.getDouble("breathingVoiceVolume") ?: preferences.breathingVoiceVolume.toDouble()).toFloat().coerceIn(0f, 1f)

            database.userProfileDao().upsertProfile(
                UserProfileEntity(
                    id = UserProfileEntity.DEFAULT_PROFILE_ID,
                    displayName = remoteName,
                    primaryIntention = remoteGoals.firstOrNull().orEmpty(),
                    selectedGoalsCsv = GoalSelectionCodec.encode(remoteGoals),
                    customIntention = remoteCustom.ifBlank { null },
                    avatarUrl = remotePhotoUrl.ifBlank { null },
                    avatarLocalPath = localProfile?.avatarLocalPath,
                    email = accountState.email,
                    createdAtEpochMs = localProfile?.createdAtEpochMs ?: nowEpochMs,
                    updatedAtEpochMs = remoteProfileUpdated.coerceAtLeast(nowEpochMs),
                ),
            )
            if (remoteOnboardingDone) {
                preferencesRepository.saveOnboardingResult(
                    userName = remoteName,
                    primaryIntentionId = remoteGoals.firstOrNull().orEmpty(),
                    customIntention = remoteCustom,
                    selectedGoalIds = remoteGoals,
                    avatarUrl = remotePhotoUrl,
                    avatarLocalPath = localProfile?.avatarLocalPath.orEmpty(),
                    uid = uid,
                )
            } else {
                preferencesRepository.updateUserProfileSummary(
                    userName = remoteName,
                    primaryIntentionId = remoteGoals.firstOrNull().orEmpty(),
                    customIntention = remoteCustom,
                    selectedGoalIds = remoteGoals,
                    avatarUrl = remotePhotoUrl,
                    avatarLocalPath = localProfile?.avatarLocalPath.orEmpty(),
                )
            }
            preferencesRepository.setThemeMode(remoteTheme)
            preferencesRepository.setNotificationsEnabled(remoteNotifEnabled)
            preferencesRepository.setDailyReminders(remoteRemindersEnabled, remoteHour, remoteMinute)
            preferencesRepository.setAudioPreferences(remoteAudioEnabled, remoteAudioVol)
            preferencesRepository.setBreathingAudioPreferences(
                remoteBreathMusic,
                remoteBreathVoice,
                remoteBreathMusicVol,
                remoteBreathVoiceVol,
            )
            effectivePrefs = preferencesRepository.preferences.first()
            restored++
        } else {
            val goals = localProfile?.let {
                GoalSelectionCodec.decode(it.selectedGoalsCsv, it.primaryIntention)
            } ?: effectivePrefs.effectiveGoalIds
            val photoUrl = (localProfile?.avatarUrl ?: effectivePrefs.avatarUrl).take(80_000)
            val profileDoc = mapOf(
                "uid" to uid,
                "displayName" to (localProfile?.displayName?.ifBlank { effectivePrefs.userName }
                    ?: effectivePrefs.userName.ifBlank { accountState.displayName.orEmpty() }).take(100),
                "email" to accountState.email?.take(320),
                "photoUrl" to photoUrl.ifBlank { null },
                "primaryIntention" to goals.firstOrNull().orEmpty().take(64),
                "selectedGoalsCsv" to GoalSelectionCodec.encode(goals).take(500),
                "customIntention" to (localProfile?.customIntention ?: effectivePrefs.customIntention).take(200),
                "isAnonymous" to false,
                "onboardingCompleted" to (effectivePrefs.onboardingCompleted || remoteOnboardingDone),
                "themeMode" to effectivePrefs.themeMode.storageValue,
                "notificationsEnabled" to effectivePrefs.notificationsEnabled,
                "remindersEnabled" to effectivePrefs.dailyRemindersEnabled,
                "reminderHour" to effectivePrefs.reminderHour.coerceIn(0, 23),
                "reminderMinute" to effectivePrefs.reminderMinute.coerceIn(0, 59),
                "audioEnabled" to effectivePrefs.audioAmbientEnabled,
                "audioVolume" to effectivePrefs.audioVolume.toDouble().coerceIn(0.0, 1.0),
                "breathingMusicEnabled" to effectivePrefs.breathingMusicEnabled,
                "breathingVoiceEnabled" to effectivePrefs.breathingVoiceEnabled,
                "breathingMusicVolume" to effectivePrefs.breathingMusicVolume.toDouble().coerceIn(0.0, 1.0),
                "breathingVoiceVolume" to effectivePrefs.breathingVoiceVolume.toDouble().coerceIn(0.0, 1.0),
                "lastSyncedAtEpochMs" to nowEpochMs,
                "schemaVersion" to ReverieDatabase.DATABASE_VERSION,
                "updatedAtEpochMs" to localProfileUpdated.coerceAtLeast(nowEpochMs),
            )
            userRef.set(profileDoc, SetOptions.merge()).await()
            uploaded++
        }

        // 2. Journal entries (published + drafts) with timestamp conflict resolution
        val localJournal = database.journalEntryDao().observeAll().first() +
            database.journalEntryDao().observeDrafts().first()
        val remoteJournalSnap = userRef.collection("journalEntries").get().await()
        val remoteJournalMap = remoteJournalSnap.documents.associateBy { it.id }

        localJournal.forEach { entry ->
            val docId = entry.id.toString()
            if ((SyncQueueRecord.TYPE_JOURNAL to docId) in deletedKeys) return@forEach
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
            if ((SyncQueueRecord.TYPE_JOURNAL to doc.id) in deletedKeys) return@forEach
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

        // 3. Rituals
        val localRituals = database.ritualDao().observeAll().first()
        val remoteRituals = userRef.collection("rituals").get().await()
        val remoteRitualMap = remoteRituals.documents.associateBy { it.id }
        localRituals.forEach { ritual ->
            val docId = ritual.id.toString()
            if ((SyncQueueRecord.TYPE_RITUAL to docId) in deletedKeys) return@forEach
            val remote = remoteRitualMap[docId]
            val remoteUpdated = remote?.getLong("updatedAtEpochMs") ?: -1L
            if (remote == null || ritual.updatedAtEpochMs >= remoteUpdated) {
                userRef.collection("rituals").document(docId).set(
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
                        "updatedAtEpochMs" to ritual.updatedAtEpochMs.coerceAtLeast(nowEpochMs),
                        "version" to 1,
                    ),
                    SetOptions.merge(),
                ).await()
                uploaded++
            }
        }
        val localRitualIds = localRituals.map { it.id }.toSet()
        remoteRituals.documents.forEach { doc ->
            if ((SyncQueueRecord.TYPE_RITUAL to doc.id) in deletedKeys) return@forEach
            val id = doc.getLong("id") ?: return@forEach
            val remoteUpdated = doc.getLong("updatedAtEpochMs") ?: nowEpochMs
            val localExisting = localRituals.firstOrNull { it.id == id }
            if (id !in localRitualIds || (localExisting != null && remoteUpdated > localExisting.updatedAtEpochMs)) {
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
                        updatedAtEpochMs = remoteUpdated,
                    ),
                )
                restored++
            }
        }

        // 4. Affirmations (custom + favorited)
        val localAffirmations = database.affirmationDao().observeAll().first()
            .filter { it.isCustom || it.isFavorite }
        localAffirmations.forEach { aff ->
            val docId = aff.id.toString()
            if ((SyncQueueRecord.TYPE_AFFIRMATION to docId) in deletedKeys) return@forEach
            userRef.collection("affirmations").document(docId).set(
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
            if ((SyncQueueRecord.TYPE_AFFIRMATION to doc.id) in deletedKeys) return@forEach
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

        // 6. Vision Boards metadata
        val localBoards = database.visionBoardDao().observeAll().first()
        val remoteBoards = userRef.collection("visionBoards").get().await()
        localBoards.forEach { board ->
            val docId = board.id.toString()
            if ((SyncQueueRecord.TYPE_VISION_BOARD to docId) in deletedKeys) return@forEach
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
            userRef.collection("visionBoards").document(docId).set(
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
        val localBoardIds = localBoards.map { it.id }.toSet()
        remoteBoards.documents.forEach { doc ->
            if ((SyncQueueRecord.TYPE_VISION_BOARD to doc.id) in deletedKeys) return@forEach
            val id = doc.getLong("id") ?: return@forEach
            if (id !in localBoardIds) {
                database.visionBoardDao().upsert(
                    VisionBoardEntity(
                        id = id,
                        title = doc.getString("title").orEmpty(),
                        description = doc.getString("description").orEmpty(),
                        slideDurationSeconds = (doc.getLong("slideDurationSeconds") ?: 8L).toInt(),
                        backgroundMusicTitle = doc.getString("backgroundMusicTitle").orEmpty(),
                        backgroundMusicEnabled = doc.getBoolean("backgroundMusicEnabled") ?: false,
                        repeatEnabled = doc.getBoolean("repeatEnabled") ?: false,
                        createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: nowEpochMs,
                        updatedAtEpochMs = doc.getLong("updatedAtEpochMs") ?: nowEpochMs,
                    ),
                )
                restored++
            }
        }

        // 7. Time Capsules & Immutable Replies
        val localCapsules = database.futureCapsuleDao().getAllSnapshot()
        val remoteCapsulesSnap = userRef.collection("timeCapsules").get().await()
        val remoteCapsuleMap = remoteCapsulesSnap.documents.associateBy { it.getLong("id") }

        localCapsules.forEach { capsule ->
            val docId = capsule.id.toString()
            if ((SyncQueueRecord.TYPE_TIME_CAPSULE to docId) in deletedKeys) return@forEach
            val docRef = userRef.collection("timeCapsules").document(docId)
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
                docRef.set(
                    mapOf(
                        "status" to capsule.status,
                        "openedAtEpochMs" to capsule.openedAtEpochMs,
                        "updatedAtEpochMs" to capsule.updatedAtEpochMs,
                    ),
                    SetOptions.merge(),
                ).await()
            }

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
            if ((SyncQueueRecord.TYPE_TIME_CAPSULE to doc.id) in deletedKeys) return@forEach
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

        database.syncQueueDao().clearAll()

        return CloudSyncCounts(
            uploaded = uploaded,
            restored = restored,
            syncedAtEpochMs = nowEpochMs,
            remoteOnboardingCompleted = remoteOnboardingDone,
        )
    }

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

        // Also remove privacy-safe analytics metadata for GDPR/account deletion
        runCatching {
            val activityRef = firestore.collection(com.parth.reverie.domain.models.AdminConstants.COLLECTION_USER_ACTIVITY).document(uid)
            val daysSnap = activityRef.collection(com.parth.reverie.domain.models.AdminConstants.SUBCOLLECTION_DAYS).get().await()
            daysSnap.documents.forEach { it.reference.delete().await() }
        }
        runCatching {
            firestore.collection(com.parth.reverie.domain.models.AdminConstants.COLLECTION_ADMIN_USER_DIRECTORY)
                .document(uid)
                .delete()
                .await()
        }
    }
}
