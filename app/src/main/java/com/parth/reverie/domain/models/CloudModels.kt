package com.parth.reverie.domain.models

import kotlin.math.min
import kotlin.math.pow

enum class SyncStatus {
    IDLE,
    SYNCING,
    OFFLINE,
    SUCCESS,
    ERROR,
}

enum class SyncOperation(val storageValue: String) {
    UPSERT("UPSERT"),
    DELETE("DELETE"),
    ;

    companion object {
        fun fromStorage(value: String?): SyncOperation =
            if (DELETE.storageValue.equals(value, ignoreCase = true)) DELETE else UPSERT
    }
}

enum class SyncConflictResolution {
    LOCAL_WINS,
    REMOTE_WINS,
    IN_SYNC,
}

data class AuthAccountState(
    val uid: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val isAnonymous: Boolean = true,
    val isAuthenticated: Boolean = false,
) {
    val isSignedInAccount: Boolean get() = isAuthenticated && !isAnonymous
    val isGuest: Boolean get() = !isSignedInAccount

    val statusLabel: String
        get() = when {
            isSignedInAccount -> "Signed In"
            isAuthenticated && isAnonymous -> "Guest (Anonymous)"
            else -> "Guest (Local Only)"
        }
}

/**
 * Read-only Pro entitlement state verified server-side.
 * Clients must NEVER self-grant or write Pro access to Firestore or local prefs.
 */
data class ProEntitlement(
    val isPro: Boolean = false,
    val tier: String = "FREE",
    val expiresAtEpochMs: Long? = null,
    val verifiedAtEpochMs: Long? = null,
    val source: String = "SERVER",
)

data class CloudSyncSummary(
    val status: SyncStatus = SyncStatus.IDLE,
    val pendingCount: Int = 0,
    val lastSyncedAtEpochMs: Long = 0L,
    val lastError: String? = null,
    val uploadedCount: Int = 0,
    val restoredCount: Int = 0,
)

data class SyncQueueRecord(
    val id: Long = 0L,
    val entityType: String,
    val entityId: String,
    val operation: SyncOperation = SyncOperation.UPSERT,
    val payloadJson: String = "{}",
    val updatedAtEpochMs: Long,
    val version: Int = 1,
    val retryCount: Int = 0,
    val nextRetryAtEpochMs: Long = 0L,
    val lastError: String? = null,
) {
    companion object {
        const val TYPE_PROFILE = "profile"
        const val TYPE_JOURNAL = "journal_entry"
        const val TYPE_RITUAL = "ritual"
        const val TYPE_RITUAL_SESSION = "ritual_session"
        const val TYPE_AFFIRMATION = "affirmation"
        const val TYPE_DAILY_PROGRESS = "daily_progress"
        const val TYPE_VISION_BOARD = "vision_board"
        const val TYPE_TIME_CAPSULE = "time_capsule"
        const val TYPE_CAPSULE_REPLY = "capsule_reply"
    }
}

/**
 * Pure conflict-resolution policy comparing (updatedAtEpochMs, version).
 * Deterministic and safe against clock skew when version is incremented on each local write.
 */
object CloudSyncConflictResolver {
    fun resolve(
        localUpdatedAtEpochMs: Long,
        localVersion: Int,
        remoteUpdatedAtEpochMs: Long,
        remoteVersion: Int,
    ): SyncConflictResolution = when {
        localUpdatedAtEpochMs > remoteUpdatedAtEpochMs -> SyncConflictResolution.LOCAL_WINS
        remoteUpdatedAtEpochMs > localUpdatedAtEpochMs -> SyncConflictResolution.REMOTE_WINS
        localVersion > remoteVersion -> SyncConflictResolution.LOCAL_WINS
        remoteVersion > localVersion -> SyncConflictResolution.REMOTE_WINS
        else -> SyncConflictResolution.IN_SYNC
    }
}

/**
 * Exponential retry backoff helper preventing runaway sync loops on flaky networks.
 */
object SyncBackoffCalculator {
    const val BASE_DELAY_MS = 30_000L
    const val MAX_DELAY_MS = 3_600_000L
    const val MAX_RETRIES = 6

    fun nextDelayMs(retryCount: Int): Long {
        val safeAttempt = retryCount.coerceIn(0, MAX_RETRIES)
        val raw = BASE_DELAY_MS * 2.0.pow(safeAttempt.toDouble())
        return min(raw.toLong(), MAX_DELAY_MS)
    }

    fun shouldRetry(retryCount: Int): Boolean = retryCount < MAX_RETRIES
}

/**
 * Explicit cloud media strategy for Mind Movie boards and Time Capsule voice notes.
 * Prevents blindly uploading large binary media to Firestore documents.
 */
object CloudMediaSyncPolicy {
    const val STATUS_LOCAL_ONLY = "LOCAL_ONLY"
    const val STATUS_PENDING_UPLOAD = "PENDING_UPLOAD"
    const val STATUS_CLOUD_SYNCED = "CLOUD_SYNCED"
    const val MAX_INLINE_METADATA_BYTES = 30_000

    fun resolveBoardMediaStatus(hasLocalImages: Boolean): String =
        if (hasLocalImages) STATUS_LOCAL_ONLY else STATUS_CLOUD_SYNCED
}

/**
 * Pure migration planner validating safe UID-preserving guest-to-account transitions.
 */
object AccountMigrationPlanner {
    data class MigrationDecision(
        val shouldLinkAnonymousAccount: Boolean,
        val preservesExistingUid: Boolean,
        val keepsLocalGuestData: Boolean,
        val requiresInitialBackup: Boolean,
    )

    fun planUpgradeFrom(current: AuthAccountState): MigrationDecision = when {
        current.isAuthenticated && current.isAnonymous && !current.uid.isNullOrBlank() -> MigrationDecision(
            shouldLinkAnonymousAccount = true,
            preservesExistingUid = true,
            keepsLocalGuestData = true,
            requiresInitialBackup = true,
        )
        current.isSignedInAccount -> MigrationDecision(
            shouldLinkAnonymousAccount = false,
            preservesExistingUid = true,
            keepsLocalGuestData = true,
            requiresInitialBackup = false,
        )
        else -> MigrationDecision(
            shouldLinkAnonymousAccount = false,
            preservesExistingUid = false,
            keepsLocalGuestData = true,
            requiresInitialBackup = true,
        )
    }
}
