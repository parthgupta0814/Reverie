package com.parth.reverie.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.parth.reverie.core.database.dao.AffirmationDao
import com.parth.reverie.core.database.dao.AudioRecordingDao
import com.parth.reverie.core.database.dao.CapsuleReplyDao
import com.parth.reverie.core.database.dao.DailyProgressDao
import com.parth.reverie.core.database.dao.FutureCapsuleDao
import com.parth.reverie.core.database.dao.JournalEntryDao
import com.parth.reverie.core.database.dao.RitualDao
import com.parth.reverie.core.database.dao.RitualEntryDao
import com.parth.reverie.core.database.dao.RitualSessionDao
import com.parth.reverie.core.database.dao.SyncQueueDao
import com.parth.reverie.core.database.dao.UserProfileDao
import com.parth.reverie.core.database.dao.VisionBoardDao
import com.parth.reverie.core.database.dao.VisionSlideDao
import com.parth.reverie.core.database.entity.AffirmationEntity
import com.parth.reverie.core.database.entity.AudioRecordingEntity
import com.parth.reverie.core.database.entity.CapsuleReplyEntity
import com.parth.reverie.core.database.entity.DailyProgressEntity
import com.parth.reverie.core.database.entity.FutureCapsuleEntity
import com.parth.reverie.core.database.entity.JournalEntryEntity
import com.parth.reverie.core.database.entity.RitualEntity
import com.parth.reverie.core.database.entity.RitualEntryEntity
import com.parth.reverie.core.database.entity.RitualSessionEntity
import com.parth.reverie.core.database.entity.SyncQueueEntity
import com.parth.reverie.core.database.entity.UserProfileEntity
import com.parth.reverie.core.database.entity.VisionBoardEntity
import com.parth.reverie.core.database.entity.VisionSlideEntity

@Database(
    entities = [
        UserProfileEntity::class,
        RitualEntity::class,
        RitualSessionEntity::class,
        RitualEntryEntity::class,
        DailyProgressEntity::class,
        VisionBoardEntity::class,
        VisionSlideEntity::class,
        JournalEntryEntity::class,
        FutureCapsuleEntity::class,
        CapsuleReplyEntity::class,
        AffirmationEntity::class,
        AudioRecordingEntity::class,
        SyncQueueEntity::class,
    ],
    version = ReverieDatabase.DATABASE_VERSION,
    exportSchema = true,
)
abstract class ReverieDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun ritualDao(): RitualDao
    abstract fun ritualSessionDao(): RitualSessionDao
    abstract fun ritualEntryDao(): RitualEntryDao
    abstract fun dailyProgressDao(): DailyProgressDao
    abstract fun visionBoardDao(): VisionBoardDao
    abstract fun visionSlideDao(): VisionSlideDao
    abstract fun journalEntryDao(): JournalEntryDao
    abstract fun futureCapsuleDao(): FutureCapsuleDao
    abstract fun capsuleReplyDao(): CapsuleReplyDao
    abstract fun affirmationDao(): AffirmationDao
    abstract fun audioRecordingDao(): AudioRecordingDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        const val DATABASE_NAME = "reverie.db"
        const val DATABASE_VERSION = 6
    }
}
