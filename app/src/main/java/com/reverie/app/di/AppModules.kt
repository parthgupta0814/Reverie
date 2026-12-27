package com.reverie.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.reverie.app.core.common.SystemTimeProvider
import com.reverie.app.core.common.TimeProvider
import com.reverie.app.core.database.DatabaseMigrations
import com.reverie.app.core.database.ReverieDatabase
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
import com.reverie.app.core.storage.AndroidLocalStorageManager
import com.reverie.app.core.storage.LocalStorageManager
import com.reverie.app.core.notifications.AlarmManagerReminderScheduler
import com.reverie.app.core.notifications.AlarmManagerTimeCapsuleScheduler
import com.reverie.app.core.notifications.RitualReminderScheduler
import com.reverie.app.core.notifications.TimeCapsuleNotificationScheduler
import com.reverie.app.data.remote.NoOpSyncBoundary
import com.reverie.app.data.remote.SyncBoundary
import com.reverie.app.data.repositories.AffirmationRepositoryImpl
import com.reverie.app.data.repositories.JournalRepositoryImpl
import com.reverie.app.data.repositories.PreferencesRepositoryImpl
import com.reverie.app.data.repositories.RitualRepositoryImpl
import com.reverie.app.data.repositories.TimeCapsuleRepositoryImpl
import com.reverie.app.data.repositories.UserProfileRepositoryImpl
import com.reverie.app.data.repositories.VisionBoardRepositoryImpl
import com.reverie.app.domain.repositories.AffirmationRepository
import com.reverie.app.domain.repositories.JournalRepository
import com.reverie.app.domain.repositories.PreferencesRepository
import com.reverie.app.domain.repositories.RitualRepository
import com.reverie.app.domain.repositories.TimeCapsuleRepository
import com.reverie.app.domain.repositories.UserProfileRepository
import com.reverie.app.domain.repositories.VisionBoardRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.reveriePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reverie_preferences",
)

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideReverieDatabase(
        @ApplicationContext context: Context,
    ): ReverieDatabase = Room.databaseBuilder(
        context,
        ReverieDatabase::class.java,
        ReverieDatabase.DATABASE_NAME,
    )
        .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
        .build()

    @Provides
    fun provideUserProfileDao(db: ReverieDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideRitualDao(db: ReverieDatabase): RitualDao = db.ritualDao()

    @Provides
    fun provideRitualSessionDao(db: ReverieDatabase): RitualSessionDao = db.ritualSessionDao()

    @Provides
    fun provideRitualEntryDao(db: ReverieDatabase): RitualEntryDao = db.ritualEntryDao()

    @Provides
    fun provideDailyProgressDao(db: ReverieDatabase): DailyProgressDao = db.dailyProgressDao()

    @Provides
    fun provideVisionBoardDao(db: ReverieDatabase): VisionBoardDao = db.visionBoardDao()

    @Provides
    fun provideVisionSlideDao(db: ReverieDatabase): VisionSlideDao = db.visionSlideDao()

    @Provides
    fun provideJournalEntryDao(db: ReverieDatabase): JournalEntryDao = db.journalEntryDao()

    @Provides
    fun provideFutureCapsuleDao(db: ReverieDatabase): FutureCapsuleDao = db.futureCapsuleDao()

    @Provides
    fun provideCapsuleReplyDao(db: ReverieDatabase): CapsuleReplyDao = db.capsuleReplyDao()

    @Provides
    fun provideAffirmationDao(db: ReverieDatabase): AffirmationDao = db.affirmationDao()

    @Provides
    fun provideAudioRecordingDao(db: ReverieDatabase): AudioRecordingDao = db.audioRecordingDao()
}

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.reveriePreferencesDataStore
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider()

    @Provides
    @Singleton
    fun provideLocalStorageManager(
        @ApplicationContext context: Context,
    ): LocalStorageManager = AndroidLocalStorageManager(context)

    @Provides
    @Singleton
    fun provideSyncBoundary(): SyncBoundary = NoOpSyncBoundary()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindUserProfileRepository(impl: UserProfileRepositoryImpl): UserProfileRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindRitualRepository(impl: RitualRepositoryImpl): RitualRepository

    @Binds
    @Singleton
    abstract fun bindAffirmationRepository(impl: AffirmationRepositoryImpl): AffirmationRepository

    @Binds
    @Singleton
    abstract fun bindRitualReminderScheduler(impl: AlarmManagerReminderScheduler): RitualReminderScheduler

    @Binds
    @Singleton
    abstract fun bindVisionBoardRepository(impl: VisionBoardRepositoryImpl): VisionBoardRepository

    @Binds
    @Singleton
    abstract fun bindJournalRepository(impl: JournalRepositoryImpl): JournalRepository

    @Binds
    @Singleton
    abstract fun bindTimeCapsuleRepository(impl: TimeCapsuleRepositoryImpl): TimeCapsuleRepository

    @Binds
    @Singleton
    abstract fun bindTimeCapsuleNotificationScheduler(
        impl: AlarmManagerTimeCapsuleScheduler,
    ): TimeCapsuleNotificationScheduler
}
