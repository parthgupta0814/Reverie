package com.reverie.app.core.database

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

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
