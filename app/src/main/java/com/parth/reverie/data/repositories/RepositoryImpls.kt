package com.parth.reverie.data.repositories

import com.parth.reverie.core.database.dao.CapsuleReplyDao
import com.parth.reverie.core.database.dao.FutureCapsuleDao
import com.parth.reverie.core.database.dao.JournalEntryDao
import com.parth.reverie.core.database.dao.UserProfileDao
import com.parth.reverie.core.database.entity.CapsuleReplyEntity
import com.parth.reverie.core.database.entity.DailyProgressEntity
import com.parth.reverie.core.database.entity.FutureCapsuleEntity
import com.parth.reverie.core.database.entity.JournalEntryEntity
import com.parth.reverie.core.database.entity.UserProfileEntity
import com.parth.reverie.core.datastore.PreferencesDataSource
import com.parth.reverie.data.remote.NoOpSyncBoundary
import com.parth.reverie.data.remote.SyncBoundary
import com.parth.reverie.domain.models.CapsuleReply
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.models.JournalSortOrder
import com.parth.reverie.domain.models.JournalTagCodec
import com.parth.reverie.domain.models.SyncQueueRecord
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.repositories.JournalRepository
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.repositories.TimeCapsuleRepository
import com.parth.reverie.domain.repositories.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Entity <-> Domain mappers
fun UserProfileEntity.toDomain(): UserProfile {
    val goals = GoalSelectionCodec.decode(selectedGoalsCsv, primaryIntention)
    return UserProfile(
        id = id,
        displayName = displayName,
        primaryIntention = goals.firstOrNull().orEmpty(),
        selectedGoalIds = goals,
        customIntention = customIntention,
        avatarUrl = avatarUrl,
        avatarLocalPath = avatarLocalPath,
        email = email,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun UserProfile.toEntity(): UserProfileEntity {
    val goals = effectiveGoalIds
    return UserProfileEntity(
        id = id,
        displayName = displayName,
        primaryIntention = goals.firstOrNull().orEmpty(),
        selectedGoalsCsv = GoalSelectionCodec.encode(goals),
        customIntention = customIntention,
        avatarUrl = avatarUrl,
        avatarLocalPath = avatarLocalPath,
        email = email,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun DailyProgressEntity.toDomain(): DailyProgress = DailyProgress(
    dateIso = dateIso,
    completedRitualsCount = completedRitualsCount,
    totalRitualsCount = totalRitualsCount,
    intentionText = intentionText,
    mindfulMinutes = mindfulMinutes,
)

fun JournalEntryEntity.toDomain(): JournalEntry {
    val decodedTags = JournalTagCodec.decode(emotionTagsCsv)
    val effectiveTags = if (decodedTags.isNotEmpty()) decodedTags else JournalTagCodec.decode(moodTag)
    return JournalEntry(
        id = id,
        category = category,
        title = title,
        body = body,
        moodTag = moodTag ?: effectiveTags.firstOrNull(),
        angelNumber = angelNumber,
        wentWellPrompt = wentWellPrompt,
        tomorrowFocusPrompt = tomorrowFocusPrompt,
        notes = notes,
        entryDateIso = entryDateIso,
        entryTime24h = entryTime24h,
        emotionTags = effectiveTags,
        isPinned = isPinned,
        isDraft = isDraft,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun JournalEntry.toEntity(): JournalEntryEntity {
    val encoded = JournalTagCodec.encode(emotionTags)
    return JournalEntryEntity(
        id = id,
        category = category,
        title = title,
        body = body,
        moodTag = emotionTags.firstOrNull() ?: moodTag,
        angelNumber = angelNumber?.takeIf { it.isNotBlank() },
        wentWellPrompt = wentWellPrompt,
        tomorrowFocusPrompt = tomorrowFocusPrompt,
        notes = notes,
        entryDateIso = entryDateIso,
        entryTime24h = entryTime24h,
        emotionTagsCsv = encoded,
        isPinned = isPinned,
        isDraft = isDraft,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )
}

fun FutureCapsuleEntity.toDomain(): FutureCapsule = FutureCapsule(
    id = id,
    title = title,
    lifeNowText = lifeNowText,
    goalsText = goalsText,
    body = body,
    presetType = presetType,
    unlockAtEpochMs = unlockAtEpochMs,
    status = status,
    voiceRecordingPath = voiceRecordingPath,
    voiceRecordingDurationMs = voiceRecordingDurationMs,
    openingZoneId = openingZoneId,
    sealedAtEpochMs = sealedAtEpochMs,
    notificationScheduled = notificationScheduled,
    notificationSentAtEpochMs = notificationSentAtEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    openedAtEpochMs = openedAtEpochMs,
)

fun FutureCapsule.toEntity(): FutureCapsuleEntity = FutureCapsuleEntity(
    id = id,
    title = title,
    lifeNowText = lifeNowText,
    goalsText = goalsText,
    body = body,
    presetType = presetType,
    unlockAtEpochMs = unlockAtEpochMs,
    status = status,
    voiceRecordingPath = voiceRecordingPath?.takeIf { it.isNotBlank() },
    voiceRecordingDurationMs = voiceRecordingDurationMs,
    openingZoneId = openingZoneId,
    sealedAtEpochMs = sealedAtEpochMs,
    notificationScheduled = notificationScheduled,
    notificationSentAtEpochMs = notificationSentAtEpochMs,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    openedAtEpochMs = openedAtEpochMs,
)

fun CapsuleReplyEntity.toDomain(): CapsuleReply = CapsuleReply(
    id = id,
    capsuleId = capsuleId,
    body = body,
    createdAtEpochMs = createdAtEpochMs,
)

@Singleton
class UserProfileRepositoryImpl @Inject constructor(
    private val userProfileDao: UserProfileDao,
    private val syncBoundary: SyncBoundary,
) : UserProfileRepository {
    constructor(userProfileDao: UserProfileDao) : this(userProfileDao, NoOpSyncBoundary())

    override fun observeProfile(): Flow<UserProfile?> =
        userProfileDao.observeProfile().map { it?.toDomain() }

    override suspend fun getProfile(): UserProfile? =
        userProfileDao.getProfile()?.toDomain()

    override suspend fun saveProfile(profile: UserProfile) {
        userProfileDao.upsertProfile(profile.toEntity())
        syncBoundary.notifyDataChanged()
    }
}

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val preferencesDataSource: PreferencesDataSource,
    private val syncBoundary: SyncBoundary,
) : PreferencesRepository {
    constructor(preferencesDataSource: PreferencesDataSource) : this(preferencesDataSource, NoOpSyncBoundary())

    override val preferences: Flow<UserPreferences> = preferencesDataSource.userPreferences

    override suspend fun saveOnboardingResult(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
        selectedGoalIds: List<String>,
        avatarUrl: String?,
        avatarLocalPath: String?,
        uid: String,
    ) {
        preferencesDataSource.saveOnboardingResult(
            userName = userName,
            primaryIntentionId = primaryIntentionId,
            customIntention = customIntention,
            selectedGoalIds = selectedGoalIds,
            avatarUrl = avatarUrl,
            avatarLocalPath = avatarLocalPath,
            uid = uid,
        )
        syncBoundary.notifyDataChanged()
    }

    override suspend fun updateUserProfileSummary(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
        selectedGoalIds: List<String>,
        avatarUrl: String?,
        avatarLocalPath: String?,
    ) {
        preferencesDataSource.updateUserProfileSummary(
            userName = userName,
            primaryIntentionId = primaryIntentionId,
            customIntention = customIntention,
            selectedGoalIds = selectedGoalIds,
            avatarUrl = avatarUrl,
            avatarLocalPath = avatarLocalPath,
        )
        syncBoundary.notifyDataChanged()
    }

    override suspend fun updateAvatar(avatarUrl: String, avatarLocalPath: String) {
        preferencesDataSource.updateAvatar(avatarUrl, avatarLocalPath)
        syncBoundary.notifyDataChanged()
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        preferencesDataSource.setThemeMode(themeMode)
        syncBoundary.notifyDataChanged()
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        preferencesDataSource.setNotificationsEnabled(enabled)
        syncBoundary.notifyDataChanged()
    }

    override suspend fun setNotificationPermissionPrompted(prompted: Boolean) {
        preferencesDataSource.setNotificationPermissionPrompted(prompted)
    }

    override suspend fun setDailyReminders(enabled: Boolean, hour: Int, minute: Int) {
        preferencesDataSource.setDailyReminders(enabled, hour, minute)
        syncBoundary.notifyDataChanged()
    }

    override suspend fun setAudioPreferences(ambientEnabled: Boolean, volume: Float) {
        preferencesDataSource.setAudioPreferences(ambientEnabled, volume)
        syncBoundary.notifyDataChanged()
    }

    override suspend fun setBreathingAudioPreferences(
        musicEnabled: Boolean,
        voiceEnabled: Boolean,
        musicVolume: Float,
        voiceVolume: Float,
    ) {
        preferencesDataSource.setBreathingAudioPreferences(
            musicEnabled = musicEnabled,
            voiceEnabled = voiceEnabled,
            musicVolume = musicVolume,
            voiceVolume = voiceVolume,
        )
        syncBoundary.notifyDataChanged()
    }

    override suspend fun setCloudSyncMetadata(lastSyncedAtEpochMs: Long, lastSyncError: String) {
        preferencesDataSource.setCloudSyncMetadata(lastSyncedAtEpochMs, lastSyncError)
    }

    override suspend fun setCloudAutoSyncEnabled(enabled: Boolean) {
        preferencesDataSource.setCloudAutoSyncEnabled(enabled)
    }

    override suspend fun setLastAuthenticatedUid(uid: String) {
        preferencesDataSource.setLastAuthenticatedUid(uid)
    }

    override suspend fun setOnboardingCompleted(completed: Boolean, uid: String) {
        preferencesDataSource.setOnboardingCompleted(completed, uid)
    }

    override suspend fun clearUserSessionData() {
        preferencesDataSource.clearUserSessionData()
    }

    override suspend fun resetOnboardingForDebug() {
        preferencesDataSource.setOnboardingCompleted(false)
    }
}

@Singleton
class JournalRepositoryImpl @Inject constructor(
    private val journalEntryDao: JournalEntryDao,
    private val syncBoundary: SyncBoundary,
) : JournalRepository {
    constructor(journalEntryDao: JournalEntryDao) : this(journalEntryDao, NoOpSyncBoundary())

    override fun observeEntries(): Flow<List<JournalEntry>> =
        journalEntryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeDrafts(): Flow<List<JournalEntry>> =
        journalEntryDao.observeDrafts().map { list -> list.map { it.toDomain() } }

    override fun observeEntriesByCategory(category: String): Flow<List<JournalEntry>> =
        journalEntryDao.observeByCategory(category).map { list -> list.map { it.toDomain() } }

    override fun observeEntriesByDate(dateIso: String): Flow<List<JournalEntry>> =
        journalEntryDao.observeByDate(dateIso).map { list -> list.map { it.toDomain() } }

    override fun observeEntriesInRange(startDateIso: String, endDateIso: String): Flow<List<JournalEntry>> =
        journalEntryDao.observeByDateRange(startDateIso, endDateIso).map { list -> list.map { it.toDomain() } }

    override fun searchEntries(
        query: String,
        categoryId: String?,
        emotionId: String?,
        dateIso: String?,
        sortOrder: JournalSortOrder,
    ): Flow<List<JournalEntry>> = journalEntryDao.searchFiltered(
        query = query.trim(),
        category = categoryId?.takeIf { it.isNotBlank() },
        emotion = emotionId?.takeIf { it.isNotBlank() },
        dateIso = dateIso?.takeIf { it.isNotBlank() },
        sortNewest = sortOrder == JournalSortOrder.NEWEST,
    ).map { list -> list.map { it.toDomain() } }

    override suspend fun getEntryById(id: Long): JournalEntry? =
        journalEntryDao.getById(id)?.toDomain()

    override suspend fun findDraftForCategoryAndDate(category: String, dateIso: String): JournalEntry? =
        journalEntryDao.findDraftForCategoryAndDate(category, dateIso)?.toDomain()

    override suspend fun upsertEntry(entry: JournalEntry): Long {
        val id = journalEntryDao.upsert(entry.toEntity())
        syncBoundary.notifyDataChanged()
        return id
    }

    override suspend fun deleteEntryById(id: Long) {
        journalEntryDao.deleteById(id)
        syncBoundary.enqueueDeletion(SyncQueueRecord.TYPE_JOURNAL, id.toString())
    }
}

@Singleton
class TimeCapsuleRepositoryImpl @Inject constructor(
    private val futureCapsuleDao: FutureCapsuleDao,
    private val capsuleReplyDao: CapsuleReplyDao,
    private val syncBoundary: SyncBoundary,
) : TimeCapsuleRepository {
    constructor(
        futureCapsuleDao: FutureCapsuleDao,
        capsuleReplyDao: CapsuleReplyDao,
    ) : this(futureCapsuleDao, capsuleReplyDao, NoOpSyncBoundary())

    override fun observeCapsules(): Flow<List<FutureCapsule>> =
        futureCapsuleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeCapsuleById(id: Long): Flow<FutureCapsule?> =
        futureCapsuleDao.observeById(id).map { it?.toDomain() }

    override fun observeReplies(capsuleId: Long): Flow<List<CapsuleReply>> =
        capsuleReplyDao.observeByCapsule(capsuleId).map { list -> list.map { it.toDomain() } }

    override suspend fun getCapsuleById(id: Long): FutureCapsule? =
        futureCapsuleDao.getById(id)?.toDomain()

    override suspend fun getAllCapsulesSnapshot(): List<FutureCapsule> =
        futureCapsuleDao.getAllSnapshot().map { it.toDomain() }

    override suspend fun upsertDraft(capsule: FutureCapsule): Long {
        if (capsule.id > 0L) {
            val existing = futureCapsuleDao.getById(capsule.id)
            if (existing != null && CapsuleStatus.fromStorage(existing.status) != CapsuleStatus.DRAFT) {
                return existing.id
            }
        }
        val id = futureCapsuleDao.upsert(
            capsule.copy(status = CapsuleStatus.DRAFT.storageValue).toEntity(),
        )
        syncBoundary.notifyDataChanged()
        return id
    }

    override suspend fun sealCapsule(capsule: FutureCapsule, sealedAtEpochMs: Long): Boolean {
        if (capsule.id > 0L) {
            val existing = futureCapsuleDao.getById(capsule.id)
            if (existing != null && !CapsuleStatus.fromStorage(existing.status).canTransitionTo(CapsuleStatus.SEALED)) {
                return false
            }
        }
        futureCapsuleDao.upsert(
            capsule.copy(
                status = CapsuleStatus.SEALED.storageValue,
                sealedAtEpochMs = sealedAtEpochMs,
                updatedAtEpochMs = sealedAtEpochMs,
                openedAtEpochMs = null,
            ).toEntity(),
        )
        syncBoundary.notifyDataChanged()
        return true
    }

    override suspend fun reconcileReadyCapsules(nowEpochMs: Long): Int =
        futureCapsuleDao.markReadyIfDue(nowEpochMs)

    override suspend fun openCapsule(capsuleId: Long, nowEpochMs: Long): Boolean {
        val existing = futureCapsuleDao.getById(capsuleId) ?: return false
        val storedStatus = CapsuleStatus.fromStorage(existing.status)
        if (storedStatus == CapsuleStatus.OPENED) return true
        val eligible = storedStatus == CapsuleStatus.READY_TO_OPEN ||
            (storedStatus == CapsuleStatus.SEALED && nowEpochMs >= existing.unlockAtEpochMs)
        if (!eligible) return false

        futureCapsuleDao.updateStatus(
            id = capsuleId,
            status = CapsuleStatus.OPENED.storageValue,
            openedAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
        syncBoundary.notifyDataChanged()
        return true
    }

    override suspend fun addReply(capsuleId: Long, body: String, createdAtEpochMs: Long): Long {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return -1L
        val id = capsuleReplyDao.insert(
            CapsuleReplyEntity(
                capsuleId = capsuleId,
                body = trimmed,
                createdAtEpochMs = createdAtEpochMs,
            ),
        )
        syncBoundary.notifyDataChanged()
        return id
    }

    override suspend fun markNotificationScheduled(capsuleId: Long, scheduled: Boolean) {
        futureCapsuleDao.markNotificationScheduled(capsuleId, scheduled)
    }

    override suspend fun markNotificationSent(capsuleId: Long, sentAtEpochMs: Long) {
        futureCapsuleDao.markNotificationSent(capsuleId, sentAtEpochMs)
    }

    override suspend fun deleteCapsuleById(capsuleId: Long) {
        val existing = futureCapsuleDao.getById(capsuleId)
        futureCapsuleDao.deleteById(capsuleId)
        val voicePath = existing?.voiceRecordingPath
        if (!voicePath.isNullOrBlank() && futureCapsuleDao.countUsingVoicePath(voicePath) == 0) {
            runCatching { java.io.File(voicePath).delete() }
        }
        syncBoundary.enqueueDeletion(SyncQueueRecord.TYPE_TIME_CAPSULE, capsuleId.toString())
    }

    override suspend fun isVoiceFileReferenced(filePath: String): Boolean =
        futureCapsuleDao.countUsingVoicePath(filePath) > 0
}
