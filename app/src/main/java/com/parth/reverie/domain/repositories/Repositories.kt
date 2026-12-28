package com.parth.reverie.domain.repositories

import com.parth.reverie.domain.models.Affirmation
import com.parth.reverie.domain.models.AudioRecording
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualEntry
import com.parth.reverie.domain.models.RitualSession
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.models.VisionBoard
import com.parth.reverie.domain.models.VisionBoardDetail
import com.parth.reverie.domain.models.VisionSlide
import kotlinx.coroutines.flow.Flow

interface UserProfileRepository {
    fun observeProfile(): Flow<UserProfile?>
    suspend fun getProfile(): UserProfile?
    suspend fun saveProfile(profile: UserProfile)
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun saveOnboardingResult(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
        selectedGoalIds: List<String> = emptyList(),
        avatarUrl: String? = null,
        avatarLocalPath: String? = null,
        uid: String = "",
    )
    suspend fun updateUserProfileSummary(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
        selectedGoalIds: List<String> = emptyList(),
        avatarUrl: String? = null,
        avatarLocalPath: String? = null,
    )
    suspend fun updateAvatar(avatarUrl: String, avatarLocalPath: String) = Unit
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setNotificationsEnabled(enabled: Boolean) = Unit
    suspend fun setNotificationPermissionPrompted(prompted: Boolean) = Unit
    suspend fun setDailyReminders(enabled: Boolean, hour: Int, minute: Int)
    suspend fun setAudioPreferences(ambientEnabled: Boolean, volume: Float)
    suspend fun setBreathingAudioPreferences(
        musicEnabled: Boolean,
        voiceEnabled: Boolean,
        musicVolume: Float,
        voiceVolume: Float,
    )
    suspend fun setCloudSyncMetadata(lastSyncedAtEpochMs: Long, lastSyncError: String)
    suspend fun setCloudAutoSyncEnabled(enabled: Boolean)
    suspend fun setLastAuthenticatedUid(uid: String) = Unit
    suspend fun setOnboardingCompleted(completed: Boolean, uid: String = "") = Unit
    suspend fun clearUserSessionData() = Unit
    suspend fun resetOnboardingForDebug()
}

interface RitualRepository {
    fun observeRituals(): Flow<List<Ritual>>
    fun observeAllRituals(): Flow<List<Ritual>>
    fun observeRitualById(id: Long): Flow<Ritual?>
    suspend fun getRitualById(id: Long): Ritual?
    suspend fun getEnabledRitualsOnce(): List<Ritual>
    suspend fun countRitualsByType(type: RitualType): Int
    suspend fun saveRitual(ritual: Ritual): Long
    suspend fun setRitualEnabled(id: Long, enabled: Boolean)
    suspend fun updateRitualAffirmation(id: Long, affirmation: String)
    suspend fun updateRitualReminders(
        id: Long,
        enabled: Boolean,
        reminderTimesCsv: String,
        scheduleDaysMask: Int,
    )
    suspend fun deleteRitual(id: Long)

    fun observeSessionsForDate(dateIso: String): Flow<List<RitualSession>>
    fun observeSessionsForRitual(ritualId: Long): Flow<List<RitualSession>>
    fun observeSession(ritualId: Long, dateIso: String, sessionIndex: Int): Flow<RitualSession?>
    suspend fun getOrCreateSession(
        ritual: Ritual,
        dateIso: String,
        sessionIndex: Int,
    ): RitualSession
    suspend fun saveSessionDraft(sessionId: Long, draftText: String)
    suspend fun updateSessionStatus(sessionId: Long, status: SessionStatus)
    suspend fun updateSessionAffirmation(sessionId: Long, affirmation: String)
    suspend fun recordRepetition(
        sessionId: Long,
        promptText: String,
        responseText: String,
    ): RitualSession?

    fun observeEntriesForSession(sessionId: Long): Flow<List<RitualEntry>>
    fun observeEntriesForRitual(ritualId: Long): Flow<List<RitualEntry>>

    fun observeDailyProgress(dateIso: String): Flow<DailyProgress?>
    fun observeAllDailyProgress(): Flow<List<DailyProgress>>
    suspend fun upsertDailyProgress(progress: DailyProgress)
}

interface AffirmationRepository {
    fun observeAll(): Flow<List<Affirmation>>
    suspend fun seedDefaultsIfEmpty(defaults: List<Affirmation>)
    suspend fun setFavorite(id: Long, isFavorite: Boolean)
    suspend fun addCustom(text: String, category: String): Long
    suspend fun updateCustom(id: Long, text: String, category: String)
    suspend fun deleteCustom(id: Long)
}

interface VisionBoardRepository {
    fun observeBoards(): Flow<List<VisionBoard>>
    fun observeBoardDetail(boardId: Long): Flow<VisionBoardDetail?>
    suspend fun getBoardById(boardId: Long): VisionBoard?
    suspend fun createBoard(title: String, description: String): Long
    suspend fun updateBoard(board: VisionBoard)
    suspend fun duplicateBoard(boardId: Long): Long?
    suspend fun deleteBoard(boardId: Long)
    suspend fun updateBoardMusic(
        boardId: Long,
        musicPath: String?,
        musicTitle: String,
        enabled: Boolean,
        volume: Float,
    )
    suspend fun updateBoardRepeat(boardId: Long, repeatEnabled: Boolean)

    suspend fun addSlide(
        boardId: Long,
        imagePath: String?,
        thumbnailPath: String?,
        affirmationText: String = "",
        durationSeconds: Int = 8,
    ): Long
    suspend fun updateSlide(
        slideId: Long,
        imagePath: String?,
        thumbnailPath: String?,
        affirmationText: String,
        caption: String,
        durationSeconds: Int,
    )
    suspend fun reorderSlides(boardId: Long, orderedSlideIds: List<Long>)
    suspend fun deleteSlide(slideId: Long)

    suspend fun attachVoiceover(slideId: Long, filePath: String, durationMs: Long, title: String = "Voiceover"): AudioRecording
    suspend fun deleteVoiceover(slideId: Long)
    suspend fun getRecordingById(recordingId: Long): AudioRecording?
}

interface JournalRepository {
    fun observeEntries(): Flow<List<JournalEntry>>
    fun observeDrafts(): Flow<List<JournalEntry>>
    fun observeEntriesByCategory(category: String): Flow<List<JournalEntry>>
    fun observeEntriesByDate(dateIso: String): Flow<List<JournalEntry>>
    fun observeEntriesInRange(startDateIso: String, endDateIso: String): Flow<List<JournalEntry>>
    fun searchEntries(
        query: String,
        categoryId: String?,
        emotionId: String?,
        dateIso: String?,
        sortOrder: com.parth.reverie.domain.models.JournalSortOrder,
    ): Flow<List<JournalEntry>>

    suspend fun getEntryById(id: Long): JournalEntry?
    suspend fun findDraftForCategoryAndDate(category: String, dateIso: String): JournalEntry?
    suspend fun upsertEntry(entry: JournalEntry): Long
    suspend fun deleteEntryById(id: Long)
}

interface TimeCapsuleRepository {
    fun observeCapsules(): Flow<List<FutureCapsule>>
    fun observeCapsuleById(id: Long): Flow<FutureCapsule?>
    fun observeReplies(capsuleId: Long): Flow<List<com.parth.reverie.domain.models.CapsuleReply>>

    suspend fun getCapsuleById(id: Long): FutureCapsule?
    suspend fun getAllCapsulesSnapshot(): List<FutureCapsule>
    suspend fun upsertDraft(capsule: FutureCapsule): Long
    suspend fun sealCapsule(capsule: FutureCapsule, sealedAtEpochMs: Long): Boolean
    suspend fun reconcileReadyCapsules(nowEpochMs: Long): Int
    suspend fun openCapsule(capsuleId: Long, nowEpochMs: Long): Boolean
    suspend fun addReply(capsuleId: Long, body: String, createdAtEpochMs: Long): Long
    suspend fun markNotificationScheduled(capsuleId: Long, scheduled: Boolean)
    suspend fun markNotificationSent(capsuleId: Long, sentAtEpochMs: Long)
    suspend fun deleteCapsuleById(capsuleId: Long)
    suspend fun isVoiceFileReferenced(filePath: String): Boolean
}
