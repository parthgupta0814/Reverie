package com.parth.reverie.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.parth.reverie.core.common.SystemTimeProvider
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.database.DatabaseMigrations
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.database.dao.AffirmationDao
import com.parth.reverie.core.database.dao.AudioRecordingDao
import com.parth.reverie.core.database.dao.CapsuleReplyDao
import com.parth.reverie.core.database.dao.DailyProgressDao
import com.parth.reverie.core.database.dao.FutureCapsuleDao
import com.parth.reverie.core.database.dao.JournalEntryDao
import com.parth.reverie.core.database.dao.RitualDao
import com.parth.reverie.core.database.dao.RitualEntryDao
import com.parth.reverie.core.database.dao.RitualSessionDao
import com.parth.reverie.core.database.dao.UserProfileDao
import com.parth.reverie.core.database.dao.VisionBoardDao
import com.parth.reverie.core.database.dao.VisionSlideDao
import com.parth.reverie.core.storage.AndroidLocalStorageManager
import com.parth.reverie.core.storage.LocalStorageManager
import com.parth.reverie.core.notifications.AlarmManagerReminderScheduler
import com.parth.reverie.core.notifications.AlarmManagerTimeCapsuleScheduler
import com.parth.reverie.core.notifications.RitualReminderScheduler
import com.parth.reverie.core.notifications.TimeCapsuleNotificationScheduler
import com.parth.reverie.data.remote.NoOpSyncBoundary
import com.parth.reverie.data.remote.SyncBoundary
import com.parth.reverie.data.repositories.AffirmationRepositoryImpl
import com.parth.reverie.data.repositories.JournalRepositoryImpl
import com.parth.reverie.data.repositories.PreferencesRepositoryImpl
import com.parth.reverie.data.repositories.RitualRepositoryImpl
import com.parth.reverie.data.repositories.TimeCapsuleRepositoryImpl
import com.parth.reverie.data.repositories.UserProfileRepositoryImpl
import com.parth.reverie.data.repositories.VisionBoardRepositoryImpl
import com.parth.reverie.domain.repositories.AffirmationRepository
import com.parth.reverie.domain.repositories.JournalRepository
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.repositories.TimeCapsuleRepository
import com.parth.reverie.domain.repositories.UserProfileRepository
import com.parth.reverie.domain.repositories.VisionBoardRepository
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

    @Provides
    fun provideSyncQueueDao(db: ReverieDatabase): com.parth.reverie.core.database.dao.SyncQueueDao = db.syncQueueDao()
}

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {
    @Provides
    @Singleton
    fun provideFirebaseAuth(): com.google.firebase.auth.FirebaseAuth =
        com.google.firebase.auth.FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): com.google.firebase.firestore.FirebaseFirestore =
        com.google.firebase.firestore.FirebaseFirestore.getInstance(
            com.google.firebase.FirebaseApp.getInstance(),
            com.parth.reverie.core.firebase.REVERIE_FIRESTORE_DATABASE_ID,
        )

    @Provides
    @Singleton
    fun provideFirebaseStorage(): com.google.firebase.storage.FirebaseStorage =
        com.google.firebase.storage.FirebaseStorage.getInstance()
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
    fun provideSyncBoundary(
        cloudSyncManager: com.parth.reverie.core.firebase.CloudSyncManager,
    ): SyncBoundary = cloudSyncManager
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
    abstract fun bindDailyReminderScheduler(
        impl: com.parth.reverie.core.notifications.AlarmManagerDailyReminderScheduler,
    ): com.parth.reverie.core.notifications.DailyReminderScheduler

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

    @Binds
    @Singleton
    abstract fun bindReverieAuthService(
        impl: com.parth.reverie.core.firebase.FirebaseAuthServiceImpl,
    ): com.parth.reverie.core.firebase.ReverieAuthService
}
