package com.reverie.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.reverie.app.core.database.dao.AffirmationDao
import com.reverie.app.core.database.dao.AudioRecordingDao
import com.reverie.app.core.database.dao.CapsuleReplyDao
import com.reverie.app.core.database.dao.DailyProgressDao
import com.reverie.app.core.database.dao.FutureCapsuleDao
import com.reverie.app.core.database.dao.JournalEntryDao
import com.reverie.app.core.database.dao.RitualDao
import com.reverie.app.core.database.dao.RitualEntryDao
import com.reverie.app.core.database.dao.RitualSessionDao
import com.reverie.app.core.database.dao.UserProfileDao
import com.reverie.app.core.database.dao.VisionBoardDao
import com.reverie.app.core.database.dao.VisionSlideDao
import com.reverie.app.core.database.entity.AffirmationEntity
import com.reverie.app.core.database.entity.AudioRecordingEntity
import com.reverie.app.core.database.entity.CapsuleReplyEntity
import com.reverie.app.core.database.entity.DailyProgressEntity
import com.reverie.app.core.database.entity.FutureCapsuleEntity
import com.reverie.app.core.database.entity.JournalEntryEntity
import com.reverie.app.core.database.entity.RitualEntity
import com.reverie.app.core.database.entity.RitualEntryEntity
import com.reverie.app.core.database.entity.RitualSessionEntity
import com.reverie.app.core.database.entity.UserProfileEntity
import com.reverie.app.core.database.entity.VisionBoardEntity
import com.reverie.app.core.database.entity.VisionSlideEntity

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

    companion object {
        const val DATABASE_NAME = "reverie.db"
        const val DATABASE_VERSION = 5
    }
}
