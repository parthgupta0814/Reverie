package com.parth.reverie.core.firebase

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.database.dao.SyncQueueDao
import com.parth.reverie.core.database.entity.SyncQueueEntity
import com.parth.reverie.core.notifications.DailyReminderScheduler
import com.parth.reverie.core.notifications.RitualReminderScheduler
import com.parth.reverie.data.remote.SyncBoundary
import com.parth.reverie.domain.models.CloudSyncSummary
import com.parth.reverie.domain.models.ProEntitlement
import com.parth.reverie.domain.models.SyncBackoffCalculator
import com.parth.reverie.domain.models.SyncOperation
import com.parth.reverie.domain.models.SyncStatus
import com.parth.reverie.domain.repositories.PreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val CLOUD_SYNC_WORK_NAME = "reverie_cloud_auto_sync"

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CloudSyncEntryPoint {
    fun cloudSyncManager(): CloudSyncManager
}

@Singleton
class CloudSyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authService: ReverieAuthService,
    private val firestoreSyncService: FirestoreSyncService,
    private val syncQueueDao: SyncQueueDao,
    private val database: ReverieDatabase,
    private val preferencesRepositoryLazy: dagger.Lazy<PreferencesRepository>,
    private val avatarManager: ProfileAvatarManager,
    private val dailyReminderScheduler: DailyReminderScheduler,
    private val ritualReminderScheduler: RitualReminderScheduler,
) : SyncBoundary {

    private val preferencesRepository: PreferencesRepository
        get() = preferencesRepositoryLazy.get()

    override val isSyncAvailable: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private var debounceJob: Job? = null

    private val _syncSummary = MutableStateFlow(CloudSyncSummary())
    val syncSummary: StateFlow<CloudSyncSummary> = _syncSummary.asStateFlow()

    private val _proEntitlement = MutableStateFlow(ProEntitlement())
    val proEntitlement: StateFlow<ProEntitlement> = _proEntitlement.asStateFlow()

    private val _isRestoringAccountData = MutableStateFlow(false)
    val isRestoringAccountData: StateFlow<Boolean> = _isRestoringAccountData.asStateFlow()

    fun observePendingCount(): Flow<Int> = syncQueueDao.observePendingCount()

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * Triggered automatically whenever local data is created, updated, or deleted.
     * Debounces rapid writes and falls back to WorkManager when offline.
     */
    override fun notifyDataChanged() {
        val account = authService.currentState
        if (!account.isSignedInAccount) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(1_200L)
            if (isOnline()) {
                syncNow()
            } else {
                scheduleAutoSyncWhenConnected()
            }
        }
    }

    override suspend fun enqueueDeletion(entityType: String, entityId: String) {
        syncQueueDao.upsert(
            SyncQueueEntity(
                entityType = entityType,
                entityId = entityId,
                operation = SyncOperation.DELETE.storageValue,
                payloadJson = "{}",
                updatedAtEpochMs = System.currentTimeMillis(),
                version = 1,
                status = "PENDING",
                retryCount = 0,
                nextRetryAtEpochMs = 0L,
            ),
        )
        notifyDataChanged()
    }

    fun scheduleAutoSyncWhenConnected() {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                CLOUD_SYNC_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    /**
     * Ensures strict per-user data isolation when signing in or switching accounts,
     * then immediately restores/synchronizes the signed-in user's cloud data.
     */
    suspend fun syncAfterAuthentication(): Result<CloudSyncCounts> {
        val account = authService.currentState
        val uid = account.uid ?: return Result.failure(IllegalStateException("Please sign in to continue."))
        val prefs = preferencesRepository.preferences.first()
        val needsRestoreScreen = !prefs.onboardingCompleted ||
            (prefs.lastAuthenticatedUid.isNotBlank() && prefs.lastAuthenticatedUid != uid)
        if (needsRestoreScreen) {
            _isRestoringAccountData.value = true
        }
        try {
            if (prefs.lastAuthenticatedUid.isNotBlank() && prefs.lastAuthenticatedUid != uid) {
                clearLocalUserData()
            }
            preferencesRepository.setLastAuthenticatedUid(uid)
            val result = syncNow()
            if (result.isFailure) {
                scheduleAutoSyncWhenConnected()
            }
            return result
        } finally {
            _isRestoringAccountData.value = false
        }
    }

    suspend fun syncNow(): Result<CloudSyncCounts> = syncMutex.withLock {
        val prefs = preferencesRepository.preferences.first()
        val account = authService.currentState

        if (!account.isSignedInAccount || account.uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Sign in required."))
        }

        if (!isOnline()) {
            _syncSummary.update { it.copy(status = SyncStatus.OFFLINE) }
            scheduleAutoSyncWhenConnected()
            return Result.failure(IllegalStateException("Currently offline."))
        }

        val uid = account.uid
        if (prefs.lastAuthenticatedUid.isNotBlank() && prefs.lastAuthenticatedUid != uid) {
            clearLocalUserData()
        }
        preferencesRepository.setLastAuthenticatedUid(uid)

        _syncSummary.update { it.copy(status = SyncStatus.SYNCING, lastError = null) }

        return runCatching {
            val now = System.currentTimeMillis()
            val counts = firestoreSyncService.syncUserData(
                uid = uid,
                accountState = account,
                preferences = prefs,
                preferencesRepository = preferencesRepository,
                nowEpochMs = now,
            )
            preferencesRepository.setCloudSyncMetadata(
                lastSyncedAtEpochMs = now,
                lastSyncError = "",
            )
            _proEntitlement.value = firestoreSyncService.fetchProEntitlement(uid)
            _syncSummary.value = CloudSyncSummary(
                status = SyncStatus.SUCCESS,
                pendingCount = 0,
                lastSyncedAtEpochMs = now,
                lastError = null,
                uploadedCount = counts.uploaded,
                restoredCount = counts.restored,
            )
            counts
        }.onFailure { error ->
            val friendly = error.message ?: "Sync delayed — retrying automatically."
            val pending = syncQueueDao.getAll()
            val now = System.currentTimeMillis()
            pending.forEach { item ->
                val nextRetry = item.retryCount + 1
                if (SyncBackoffCalculator.shouldRetry(nextRetry)) {
                    syncQueueDao.markFailed(
                        id = item.id,
                        retryCount = nextRetry,
                        nextRetryAtEpochMs = now + SyncBackoffCalculator.nextDelayMs(nextRetry),
                        error = friendly,
                    )
                }
            }
            scheduleAutoSyncWhenConnected()
            _syncSummary.update {
                it.copy(
                    status = SyncStatus.ERROR,
                    pendingCount = pending.size,
                    lastError = friendly,
                )
            }
        }
    }

    /**
     * Flushes any pending changes (best effort), clears local user-scoped data so another
     * account signing in on this device cannot see it, cancels alarms, and signs out.
     */
    suspend fun signOutCleanly() {
        debounceJob?.cancel()
        if (authService.currentState.isSignedInAccount && isOnline()) {
            runCatching { syncNow() }
        }
        clearLocalUserData()
        authService.signOut()
        GoogleCredentialHelper.clearCredentialState(context)
    }

    suspend fun deleteAccountAndAllData(): Result<Unit> {
        debounceJob?.cancel()
        val uid = authService.currentState.uid
            ?: return Result.failure(IllegalStateException("No signed-in account."))
        if (authService.requiresRecentLoginForSensitiveAction()) {
            return Result.failure(RecentLoginRequiredException())
        }
        return runCatching {
            // Re-verify session freshness right before removing cloud records to minimize partial deletes
            if (authService.requiresRecentLoginForSensitiveAction()) {
                throw RecentLoginRequiredException()
            }
            val localAvatarPath = preferencesRepository.preferences.first().avatarLocalPath
            runCatching { avatarManager.deleteAvatar(uid, localAvatarPath) }
            firestoreSyncService.deleteAllUserCloudData(uid)
            authService.deleteCurrentAccount().getOrThrow()
            clearLocalUserData()
            GoogleCredentialHelper.clearCredentialState(context)
        }
    }

    suspend fun clearLocalUserData() {
        withContext(Dispatchers.IO) {
            runCatching {
                val enabledRituals = database.ritualDao().getEnabledOnce()
                enabledRituals.forEach { ritualReminderScheduler.cancelForRitual(it.id) }
            }
            dailyReminderScheduler.cancelDaily()
            database.clearAllTables()
            avatarManager.clearLocalAvatars()
            preferencesRepository.clearUserSessionData()
            _proEntitlement.value = ProEntitlement()
            _syncSummary.value = CloudSyncSummary()
        }
    }
}

class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            CloudSyncEntryPoint::class.java,
        )
        val outcome = entryPoint.cloudSyncManager().syncNow()
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }
}
