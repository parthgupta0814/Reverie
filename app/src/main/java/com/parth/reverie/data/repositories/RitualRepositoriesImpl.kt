package com.parth.reverie.data.repositories

import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.database.dao.AffirmationDao
import com.parth.reverie.core.database.dao.DailyProgressDao
import com.parth.reverie.core.database.dao.RitualDao
import com.parth.reverie.core.database.dao.RitualEntryDao
import com.parth.reverie.core.database.dao.RitualSessionDao
import com.parth.reverie.core.database.entity.AffirmationEntity
import com.parth.reverie.core.database.entity.DailyProgressEntity
import com.parth.reverie.core.database.entity.RitualEntity
import com.parth.reverie.core.database.entity.RitualEntryEntity
import com.parth.reverie.core.database.entity.RitualSessionEntity
import com.parth.reverie.domain.models.Affirmation
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualEntry
import com.parth.reverie.domain.models.RitualSession
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.models.sessionPlans
import com.parth.reverie.domain.repositories.AffirmationRepository
import com.parth.reverie.domain.repositories.RitualRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

fun RitualEntity.toDomain(): Ritual = Ritual(
    id = id,
    title = title,
    description = description,
    scheduledTimeOfDay = scheduledTimeOfDay,
    durationMinutes = durationMinutes,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
    ritualType = RitualType.fromStorage(ritualType),
    promptText = promptText,
    affirmationText = affirmationText,
    repetitionsPerSession = repetitionsPerSession,
    sessionsPerDay = sessionsPerDay,
    sessionNamesCsv = sessionNamesCsv,
    sessionRepetitionsCsv = sessionRepetitionsCsv,
    scheduleDaysMask = scheduleDaysMask,
    reminderEnabled = reminderEnabled,
    reminderTimesCsv = reminderTimesCsv,
    startDateIso = startDateIso,
    endDateIso = endDateIso,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun Ritual.toEntity(): RitualEntity = RitualEntity(
    id = id,
    title = title,
    description = description,
    scheduledTimeOfDay = scheduledTimeOfDay,
    durationMinutes = durationMinutes,
    isEnabled = isEnabled,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    ritualType = ritualType.storageValue,
    promptText = promptText,
    affirmationText = affirmationText,
    repetitionsPerSession = repetitionsPerSession,
    sessionsPerDay = sessionsPerDay,
    sessionNamesCsv = sessionNamesCsv,
    sessionRepetitionsCsv = sessionRepetitionsCsv,
    scheduleDaysMask = scheduleDaysMask,
    reminderEnabled = reminderEnabled,
    reminderTimesCsv = reminderTimesCsv,
    startDateIso = startDateIso,
    endDateIso = endDateIso,
)

fun RitualSessionEntity.toDomain(): RitualSession = RitualSession(
    id = id,
    ritualId = ritualId,
    dateIso = dateIso,
    status = SessionStatus.fromStorage(status),
    sessionIndex = sessionIndex,
    sessionName = sessionName,
    targetRepetitions = targetRepetitions,
    completedRepetitions = completedRepetitions,
    affirmationSnapshot = affirmationSnapshot,
    draftText = draftText,
    startedAtEpochMs = startedAtEpochMs,
    completedAtEpochMs = completedAtEpochMs,
    durationSeconds = durationSeconds,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun RitualEntryEntity.toDomain(): RitualEntry = RitualEntry(
    id = id,
    sessionId = sessionId,
    promptText = promptText,
    responseText = responseText,
    repetitionNumber = repetitionNumber,
    createdAtEpochMs = createdAtEpochMs,
)

fun AffirmationEntity.toDomain(): Affirmation = Affirmation(
    id = id,
    text = text,
    category = category,
    isFavorite = isFavorite,
    isCustom = isCustom,
    createdAtEpochMs = createdAtEpochMs,
)

@Singleton
class RitualRepositoryImpl @Inject constructor(
    private val ritualDao: RitualDao,
    private val sessionDao: RitualSessionDao,
    private val entryDao: RitualEntryDao,
    private val dailyProgressDao: DailyProgressDao,
    private val timeProvider: TimeProvider,
    private val syncBoundary: com.parth.reverie.data.remote.SyncBoundary,
) : RitualRepository {
    constructor(
        ritualDao: RitualDao,
        sessionDao: RitualSessionDao,
        entryDao: RitualEntryDao,
        dailyProgressDao: DailyProgressDao,
        timeProvider: TimeProvider,
    ) : this(
        ritualDao,
        sessionDao,
        entryDao,
        dailyProgressDao,
        timeProvider,
        com.parth.reverie.data.remote.NoOpSyncBoundary(),
    )

    override fun observeRituals(): Flow<List<Ritual>> =
        ritualDao.observeEnabled().map { list -> list.map { it.toDomain() } }

    override fun observeAllRituals(): Flow<List<Ritual>> =
        ritualDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeRitualById(id: Long): Flow<Ritual?> =
        ritualDao.observeById(id).map { it?.toDomain() }

    override suspend fun getRitualById(id: Long): Ritual? =
        ritualDao.getById(id)?.toDomain()

    override suspend fun getEnabledRitualsOnce(): List<Ritual> =
        ritualDao.getEnabledOnce().map { it.toDomain() }

    override suspend fun countRitualsByType(type: RitualType): Int =
        ritualDao.countByType(type.storageValue)

    override suspend fun saveRitual(ritual: Ritual): Long {
        val now = timeProvider.nowEpochMs()
        val entity = ritual.copy(
            createdAtEpochMs = if (ritual.createdAtEpochMs == 0L) now else ritual.createdAtEpochMs,
            updatedAtEpochMs = now,
        ).toEntity()
        val id = ritualDao.upsert(entity)
        syncBoundary.notifyDataChanged()
        return id
    }

    override suspend fun setRitualEnabled(id: Long, enabled: Boolean) {
        ritualDao.setEnabled(id, enabled, timeProvider.nowEpochMs())
        syncBoundary.notifyDataChanged()
    }

    override suspend fun updateRitualAffirmation(id: Long, affirmation: String) {
        ritualDao.updateAffirmation(id, affirmation.trim(), timeProvider.nowEpochMs())
        syncBoundary.notifyDataChanged()
    }

    override suspend fun updateRitualReminders(
        id: Long,
        enabled: Boolean,
        reminderTimesCsv: String,
        scheduleDaysMask: Int,
    ) {
        ritualDao.updateReminderConfig(
            id = id,
            enabled = enabled,
            reminderTimesCsv = reminderTimesCsv,
            daysMask = scheduleDaysMask,
            updatedAt = timeProvider.nowEpochMs(),
        )
        syncBoundary.notifyDataChanged()
    }

    override suspend fun deleteRitual(id: Long) {
        ritualDao.deleteById(id)
        syncBoundary.enqueueDeletion(com.parth.reverie.domain.models.SyncQueueRecord.TYPE_RITUAL, id.toString())
    }

    override fun observeSessionsForDate(dateIso: String): Flow<List<RitualSession>> =
        sessionDao.observeByDate(dateIso).map { list -> list.map { it.toDomain() } }

    override fun observeSessionsForRitual(ritualId: Long): Flow<List<RitualSession>> =
        sessionDao.observeByRitual(ritualId).map { list -> list.map { it.toDomain() } }

    override fun observeSession(ritualId: Long, dateIso: String, sessionIndex: Int): Flow<RitualSession?> =
        sessionDao.observeSession(ritualId, dateIso, sessionIndex).map { it?.toDomain() }

    override suspend fun getOrCreateSession(
        ritual: Ritual,
        dateIso: String,
        sessionIndex: Int,
    ): RitualSession {
        val existing = sessionDao.getSession(ritual.id, dateIso, sessionIndex)
        if (existing != null) return existing.toDomain()

        val plans = ritual.sessionPlans()
        val plan = plans.firstOrNull { it.index == sessionIndex } ?: plans.first()
        val now = timeProvider.nowEpochMs()
        val created = RitualSessionEntity(
            ritualId = ritual.id,
            dateIso = dateIso,
            status = SessionStatus.IN_PROGRESS.storageValue,
            startedAtEpochMs = now,
            sessionIndex = plan.index,
            sessionName = plan.name,
            targetRepetitions = plan.targetRepetitions,
            completedRepetitions = 0,
            affirmationSnapshot = ritual.affirmationText,
            draftText = "",
            updatedAtEpochMs = now,
        )
        val newId = sessionDao.insert(created)
        return created.copy(id = newId).toDomain()
    }

    override suspend fun saveSessionDraft(sessionId: Long, draftText: String) {
        sessionDao.updateDraft(sessionId, draftText, timeProvider.nowEpochMs())
    }

    override suspend fun updateSessionStatus(sessionId: Long, status: SessionStatus) {
        sessionDao.updateStatus(sessionId, status.storageValue, timeProvider.nowEpochMs())
    }

    override suspend fun updateSessionAffirmation(sessionId: Long, affirmation: String) {
        sessionDao.updateAffirmationSnapshot(sessionId, affirmation.trim(), timeProvider.nowEpochMs())
    }

    override suspend fun recordRepetition(
        sessionId: Long,
        promptText: String,
        responseText: String,
    ): RitualSession? {
        val cleaned = responseText.trim()
        if (cleaned.isEmpty()) return null
        return sessionDao.recordRepetitionAndMaybeComplete(
            sessionId = sessionId,
            entryDao = entryDao,
            promptText = promptText,
            responseText = cleaned,
            nowEpochMs = timeProvider.nowEpochMs(),
        )?.toDomain()
    }

    override fun observeEntriesForSession(sessionId: Long): Flow<List<RitualEntry>> =
        entryDao.observeBySession(sessionId).map { list -> list.map { it.toDomain() } }

    override fun observeEntriesForRitual(ritualId: Long): Flow<List<RitualEntry>> =
        entryDao.observeByRitual(ritualId).map { list -> list.map { it.toDomain() } }

    override fun observeDailyProgress(dateIso: String): Flow<DailyProgress?> =
        dailyProgressDao.observeByDate(dateIso).map { it?.toDomain() }

    override fun observeAllDailyProgress(): Flow<List<DailyProgress>> =
        dailyProgressDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun upsertDailyProgress(progress: DailyProgress) {
        dailyProgressDao.upsert(
            DailyProgressEntity(
                dateIso = progress.dateIso,
                completedRitualsCount = progress.completedRitualsCount,
                totalRitualsCount = progress.totalRitualsCount,
                intentionText = progress.intentionText,
                mindfulMinutes = progress.mindfulMinutes,
                updatedAtEpochMs = timeProvider.nowEpochMs(),
            ),
        )
        syncBoundary.notifyDataChanged()
    }
}

@Singleton
class AffirmationRepositoryImpl @Inject constructor(
    private val affirmationDao: AffirmationDao,
    private val timeProvider: TimeProvider,
    private val syncBoundary: com.parth.reverie.data.remote.SyncBoundary,
) : AffirmationRepository {
    constructor(
        affirmationDao: AffirmationDao,
        timeProvider: TimeProvider,
    ) : this(affirmationDao, timeProvider, com.parth.reverie.data.remote.NoOpSyncBoundary())

    override fun observeAll(): Flow<List<Affirmation>> =
        affirmationDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun seedDefaultsIfEmpty(defaults: List<Affirmation>) {
        if (affirmationDao.countAll() > 0) return
        val now = timeProvider.nowEpochMs()
        affirmationDao.insertAll(
            defaults.map { item ->
                AffirmationEntity(
                    text = item.text,
                    category = item.category,
                    isFavorite = false,
                    isCustom = false,
                    createdAtEpochMs = now,
                )
            },
        )
    }

    override suspend fun setFavorite(id: Long, isFavorite: Boolean) {
        affirmationDao.setFavorite(id, isFavorite)
        syncBoundary.notifyDataChanged()
    }

    override suspend fun addCustom(text: String, category: String): Long {
        val id = affirmationDao.upsert(
            AffirmationEntity(
                text = text.trim(),
                category = category.trim().ifBlank { "Personal" },
                isFavorite = false,
                isCustom = true,
                createdAtEpochMs = timeProvider.nowEpochMs(),
            ),
        )
        syncBoundary.notifyDataChanged()
        return id
    }

    override suspend fun updateCustom(id: Long, text: String, category: String) {
        affirmationDao.updateCustom(id, text.trim(), category.trim().ifBlank { "Personal" })
        syncBoundary.notifyDataChanged()
    }

    override suspend fun deleteCustom(id: Long) {
        affirmationDao.deleteCustomById(id)
        syncBoundary.enqueueDeletion(com.parth.reverie.domain.models.SyncQueueRecord.TYPE_AFFIRMATION, id.toString())
    }
}
