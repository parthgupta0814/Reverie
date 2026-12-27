package com.reverie.app.data.repositories

import com.reverie.app.core.database.dao.FutureCapsuleDao
import com.reverie.app.core.database.dao.JournalEntryDao
import com.reverie.app.core.database.dao.UserProfileDao
import com.reverie.app.core.database.dao.VisionBoardDao
import com.reverie.app.core.database.entity.DailyProgressEntity
import com.reverie.app.core.database.entity.FutureCapsuleEntity
import com.reverie.app.core.database.entity.JournalEntryEntity
import com.reverie.app.core.database.entity.UserProfileEntity
import com.reverie.app.core.database.entity.VisionBoardEntity
import com.reverie.app.core.datastore.PreferencesDataSource
import com.reverie.app.domain.models.DailyProgress
import com.reverie.app.domain.models.FutureCapsule
import com.reverie.app.domain.models.JournalEntry
import com.reverie.app.domain.models.ThemeMode
import com.reverie.app.domain.models.UserPreferences
import com.reverie.app.domain.models.UserProfile
import com.reverie.app.domain.models.VisionBoard
import com.reverie.app.domain.repositories.JournalRepository
import com.reverie.app.domain.repositories.PreferencesRepository
import com.reverie.app.domain.repositories.TimeCapsuleRepository
import com.reverie.app.domain.repositories.UserProfileRepository
import com.reverie.app.domain.repositories.VisionBoardRepository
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

fun VisionBoardEntity.toDomain(): VisionBoard = VisionBoard(
    id = id,
    title = title,
    description = description,
    coverImagePath = coverImagePath,
    slideDurationSeconds = slideDurationSeconds,
)

fun JournalEntryEntity.toDomain(): JournalEntry = JournalEntry(
    id = id,
    category = category,
    title = title,
    body = body,
    moodTag = moodTag,
    isPinned = isPinned,
    createdAtEpochMs = createdAtEpochMs,
)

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

    override suspend fun resetOnboardingForDebug() {
        preferencesDataSource.setOnboardingCompleted(false)
    }
}

@Singleton
class VisionBoardRepositoryImpl @Inject constructor(
    private val visionBoardDao: VisionBoardDao,
) : VisionBoardRepository {
    override fun observeBoards(): Flow<List<VisionBoard>> =
        visionBoardDao.observeAll().map { list -> list.map { it.toDomain() } }
}

@Singleton
class JournalRepositoryImpl @Inject constructor(
    private val journalEntryDao: JournalEntryDao,
) : JournalRepository {
    override fun observeEntries(): Flow<List<JournalEntry>> =
        journalEntryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeEntriesByCategory(category: String): Flow<List<JournalEntry>> =
        journalEntryDao.observeByCategory(category).map { list -> list.map { it.toDomain() } }
}

@Singleton
class TimeCapsuleRepositoryImpl @Inject constructor(
    private val futureCapsuleDao: FutureCapsuleDao,
) : TimeCapsuleRepository {
    override fun observeCapsules(): Flow<List<FutureCapsule>> =
        futureCapsuleDao.observeAll().map { list -> list.map { it.toDomain() } }
}
