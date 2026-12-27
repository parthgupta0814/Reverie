package com.reverie.app.data.repositories

import com.reverie.app.core.database.dao.FutureCapsuleDao
import com.reverie.app.core.database.dao.JournalEntryDao
import com.reverie.app.core.database.dao.UserProfileDao
import com.reverie.app.core.database.entity.DailyProgressEntity
import com.reverie.app.core.database.entity.FutureCapsuleEntity
import com.reverie.app.core.database.entity.JournalEntryEntity
import com.reverie.app.core.database.entity.UserProfileEntity
import com.reverie.app.core.datastore.PreferencesDataSource
import com.reverie.app.domain.models.DailyProgress
import com.reverie.app.domain.models.FutureCapsule
import com.reverie.app.domain.models.JournalEntry
import com.reverie.app.domain.models.JournalSortOrder
import com.reverie.app.domain.models.JournalTagCodec
import com.reverie.app.domain.models.ThemeMode
import com.reverie.app.domain.models.UserPreferences
import com.reverie.app.domain.models.UserProfile
import com.reverie.app.domain.repositories.JournalRepository
import com.reverie.app.domain.repositories.PreferencesRepository
import com.reverie.app.domain.repositories.TimeCapsuleRepository
import com.reverie.app.domain.repositories.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Entity <-> Domain mappers
fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    displayName = displayName,
    primaryIntention = primaryIntention,
    customIntention = customIntention,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    id = id,
    displayName = displayName,
    primaryIntention = primaryIntention,
    customIntention = customIntention,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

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
    body = body,
    unlockAtEpochMs = unlockAtEpochMs,
    status = status,
    createdAtEpochMs = createdAtEpochMs,
    openedAtEpochMs = openedAtEpochMs,
)

@Singleton
class UserProfileRepositoryImpl @Inject constructor(
    private val userProfileDao: UserProfileDao,
) : UserProfileRepository {
    override fun observeProfile(): Flow<UserProfile?> =
        userProfileDao.observeProfile().map { it?.toDomain() }

    override suspend fun getProfile(): UserProfile? =
        userProfileDao.getProfile()?.toDomain()

    override suspend fun saveProfile(profile: UserProfile) {
        userProfileDao.upsertProfile(profile.toEntity())
    }
}

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val preferencesDataSource: PreferencesDataSource,
) : PreferencesRepository {
    override val preferences: Flow<UserPreferences> = preferencesDataSource.userPreferences

    override suspend fun saveOnboardingResult(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
    ) {
        preferencesDataSource.saveOnboardingResult(
            userName = userName,
            primaryIntentionId = primaryIntentionId,
            customIntention = customIntention,
        )
    }

    override suspend fun updateUserProfileSummary(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
    ) {
        preferencesDataSource.updateUserProfileSummary(
            userName = userName,
            primaryIntentionId = primaryIntentionId,
            customIntention = customIntention,
        )
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        preferencesDataSource.setThemeMode(themeMode)
    }

    override suspend fun setDailyReminders(enabled: Boolean, hour: Int, minute: Int) {
        preferencesDataSource.setDailyReminders(enabled, hour, minute)
    }

    override suspend fun setAudioPreferences(ambientEnabled: Boolean, volume: Float) {
        preferencesDataSource.setAudioPreferences(ambientEnabled, volume)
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
    }

    override suspend fun resetOnboardingForDebug() {
        preferencesDataSource.setOnboardingCompleted(false)
    }
}

@Singleton
class JournalRepositoryImpl @Inject constructor(
    private val journalEntryDao: JournalEntryDao,
) : JournalRepository {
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

    override suspend fun upsertEntry(entry: JournalEntry): Long =
        journalEntryDao.upsert(entry.toEntity())

    override suspend fun deleteEntryById(id: Long) {
        journalEntryDao.deleteById(id)
    }
}

@Singleton
class TimeCapsuleRepositoryImpl @Inject constructor(
    private val futureCapsuleDao: FutureCapsuleDao,
) : TimeCapsuleRepository {
    override fun observeCapsules(): Flow<List<FutureCapsule>> =
        futureCapsuleDao.observeAll().map { list -> list.map { it.toDomain() } }
}
