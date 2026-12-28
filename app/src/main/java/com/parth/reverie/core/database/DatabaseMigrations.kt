package com.parth.reverie.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Central registry for Room schema migrations.
 * Preserves existing user data across schema updates.
 */
object DatabaseMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // rituals v2 columns
            db.execSQL("ALTER TABLE rituals ADD COLUMN ritualType TEXT NOT NULL DEFAULT 'CUSTOM'")
            db.execSQL("ALTER TABLE rituals ADD COLUMN promptText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE rituals ADD COLUMN affirmationText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE rituals ADD COLUMN repetitionsPerSession INTEGER NOT NULL DEFAULT 3")
            db.execSQL("ALTER TABLE rituals ADD COLUMN sessionsPerDay INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE rituals ADD COLUMN sessionNamesCsv TEXT NOT NULL DEFAULT 'Session 1'")
            db.execSQL("ALTER TABLE rituals ADD COLUMN sessionRepetitionsCsv TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE rituals ADD COLUMN scheduleDaysMask INTEGER NOT NULL DEFAULT 127")
            db.execSQL("ALTER TABLE rituals ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE rituals ADD COLUMN reminderTimesCsv TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE rituals ADD COLUMN startDateIso TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE rituals ADD COLUMN endDateIso TEXT")

            // ritual_sessions v2 columns
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN sessionIndex INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN sessionName TEXT NOT NULL DEFAULT 'Session 1'")
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN targetRepetitions INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN completedRepetitions INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN affirmationSnapshot TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN draftText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE ritual_sessions ADD COLUMN updatedAtEpochMs INTEGER NOT NULL DEFAULT 0")

            // ritual_entries v2 columns
            db.execSQL("ALTER TABLE ritual_entries ADD COLUMN repetitionNumber INTEGER NOT NULL DEFAULT 1")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // vision_boards v3 columns
            db.execSQL("ALTER TABLE vision_boards ADD COLUMN backgroundMusicPath TEXT")
            db.execSQL("ALTER TABLE vision_boards ADD COLUMN backgroundMusicTitle TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE vision_boards ADD COLUMN backgroundMusicEnabled INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE vision_boards ADD COLUMN backgroundMusicVolume REAL NOT NULL DEFAULT 0.6")
            db.execSQL("ALTER TABLE vision_boards ADD COLUMN repeatEnabled INTEGER NOT NULL DEFAULT 0")

            // vision_slides v3 columns
            db.execSQL("ALTER TABLE vision_slides ADD COLUMN thumbnailPath TEXT")
            db.execSQL("ALTER TABLE vision_slides ADD COLUMN durationSeconds INTEGER NOT NULL DEFAULT 8")
            db.execSQL("ALTER TABLE vision_slides ADD COLUMN voiceoverRecordingId INTEGER")
            db.execSQL("ALTER TABLE vision_slides ADD COLUMN updatedAtEpochMs INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN angelNumber TEXT")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN wentWellPrompt TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN tomorrowFocusPrompt TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN entryDateIso TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN entryTime24h TEXT NOT NULL DEFAULT '09:00'")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN emotionTagsCsv TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE journal_entries ADD COLUMN isDraft INTEGER NOT NULL DEFAULT 0")

            // Backfill existing rows cleanly without losing data
            db.execSQL(
                "UPDATE journal_entries SET " +
                    "entryDateIso = strftime('%Y-%m-%d', createdAtEpochMs / 1000, 'unixepoch', 'localtime'), " +
                    "entryTime24h = strftime('%H:%M', createdAtEpochMs / 1000, 'unixepoch', 'localtime'), " +
                    "emotionTagsCsv = COALESCE(moodTag, '') " +
                    "WHERE entryDateIso = ''",
            )

            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_entries_entryDateIso ON journal_entries(entryDateIso)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_entries_isDraft ON journal_entries(isDraft)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_journal_entries_angelNumber ON journal_entries(angelNumber)")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN lifeNowText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN goalsText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN presetType TEXT NOT NULL DEFAULT 'DAYS_30'")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN voiceRecordingPath TEXT")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN voiceRecordingDurationMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN openingZoneId TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN sealedAtEpochMs INTEGER")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN notificationScheduled INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN notificationSentAtEpochMs INTEGER")
            db.execSQL("ALTER TABLE future_capsules ADD COLUMN updatedAtEpochMs INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE future_capsules SET updatedAtEpochMs = createdAtEpochMs WHERE updatedAtEpochMs = 0")
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_queue` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`entityType` TEXT NOT NULL, " +
                    "`entityId` TEXT NOT NULL, " +
                    "`operation` TEXT NOT NULL, " +
                    "`payloadJson` TEXT NOT NULL, " +
                    "`updatedAtEpochMs` INTEGER NOT NULL, " +
                    "`version` INTEGER NOT NULL, " +
                    "`status` TEXT NOT NULL, " +
                    "`retryCount` INTEGER NOT NULL, " +
                    "`nextRetryAtEpochMs` INTEGER NOT NULL, " +
                    "`lastError` TEXT)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_queue_entityType_entityId` ON `sync_queue` (`entityType`, `entityId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_status` ON `sync_queue` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_queue_nextRetryAtEpochMs` ON `sync_queue` (`nextRetryAtEpochMs`)")
        }
    }

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE user_profiles ADD COLUMN selectedGoalsCsv TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE user_profiles ADD COLUMN avatarUrl TEXT")
            db.execSQL("ALTER TABLE user_profiles ADD COLUMN avatarLocalPath TEXT")
            db.execSQL("ALTER TABLE user_profiles ADD COLUMN email TEXT")
            // Backfill legacy single goal safely into selectedGoalsCsv
            db.execSQL(
                "UPDATE user_profiles SET selectedGoalsCsv = primaryIntention " +
                    "WHERE selectedGoalsCsv = '' AND primaryIntention != ''",
            )
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
    )
}
