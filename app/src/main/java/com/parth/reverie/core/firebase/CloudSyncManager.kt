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
import com.parth.reverie.core.database.dao.SyncQueueDao
import com.parth.reverie.core.database.entity.SyncQueueEntity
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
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
    private val preferencesRepository: PreferencesRepository,
) : SyncBoundary {

    override val isSyncAvailable: Boolean = true

    private val _syncSummary = MutableStateFlow(CloudSyncSummary())
    val syncSummary: StateFlow<CloudSyncSummary> = _syncSummary.asStateFlow()

    private val _proEntitlement = MutableStateFlow(ProEntitlement())
    val proEntitlement: StateFlow<ProEntitlement> = _proEntitlement.asStateFlow()

    fun observePendingCount(): Flow<Int> = syncQueueDao.observePendingCount()

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    suspend fun enqueueChange(
        entityType: String,
        entityId: String,
        operation: SyncOperation = SyncOperation.UPSERT,
        payloadJson: String = "{}",
        updatedAtEpochMs: Long = System.currentTimeMillis(),
        version: Int = 1,
    ) {
        syncQueueDao.upsert(
            SyncQueueEntity(
                entityType = entityType,
                entityId = entityId,
                operation = operation.storageValue,
                payloadJson = payloadJson,
                updatedAtEpochMs = updatedAtEpochMs,
                version = version,
                status = "PENDING",
                retryCount = 0,
                nextRetryAtEpochMs = 0L,
            ),
        )
        scheduleAutoSyncWhenConnected()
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

    suspend fun syncNow(): Result<CloudSyncCounts> {
        val prefs = preferencesRepository.preferences.first()
        val account = authService.currentState

        if (!isOnline()) {
            _syncSummary.update {
                it.copy(
                    status = SyncStatus.OFFLINE,
                    lastSyncedAtEpochMs = prefs.lastSyncedAtEpochMs,
                    lastError = "You are offline. Changes will sync automatically when connected.",
                )
            }
            scheduleAutoSyncWhenConnected()
            return Result.failure(IllegalStateException("Offline"))
        }

        if (!account.isAuthenticated || account.uid.isNullOrBlank()) {
            // Try establishing anonymous guest session cleanly if enabled
            val guestAttempt = authService.ensureGuestAnonymousSession()
            if (guestAttempt.isFailure) {
                val msg = guestAttempt.exceptionOrNull()?.message ?: "Sign in required to sync to cloud."
                _syncSummary.update {
                    it.copy(
                        status = SyncStatus.ERROR,
                        lastSyncedAtEpochMs = prefs.lastSyncedAtEpochMs,
                        lastError = msg,
                    )
                }
                return Result.failure(IllegalStateException(msg))
            }
        }

        val activeAccount = authService.currentState
        val uid = activeAccount.uid ?: return Result.failure(IllegalStateException("Missing Firebase UID."))

        _syncSummary.update {
            it.copy(
                status = SyncStatus.SYNCING,
                lastError = null,
            )
        }

        return runCatching {
            val now = System.currentTimeMillis()
            val counts = firestoreSyncService.syncUserData(
                uid = uid,
                accountState = activeAccount,
                preferences = prefs,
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
            val friendly = error.message ?: "Cloud backup failed. Will retry automatically."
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
            preferencesRepository.setCloudSyncMetadata(
                lastSyncedAtEpochMs = prefs.lastSyncedAtEpochMs,
                lastSyncError = friendly,
            )
            _syncSummary.update {
                it.copy(
                    status = SyncStatus.ERROR,
                    pendingCount = pending.size,
                    lastSyncedAtEpochMs = prefs.lastSyncedAtEpochMs,
                    lastError = friendly,
                )
            }
        }
    }

    suspend fun refreshEntitlementOnly() {
        val uid = authService.currentState.uid ?: return
        if (!isOnline()) return
        _proEntitlement.value = firestoreSyncService.fetchProEntitlement(uid)
    }

    suspend fun deleteCloudDataForCurrentUser(): Result<Unit> {
        val uid = authService.currentState.uid
            ?: return Result.failure(IllegalStateException("No authenticated user."))
        return runCatching {
            firestoreSyncService.deleteAllUserCloudData(uid)
            syncQueueDao.clearAll()
            preferencesRepository.setCloudSyncMetadata(lastSyncedAtEpochMs = 0L, lastSyncError = "")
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
