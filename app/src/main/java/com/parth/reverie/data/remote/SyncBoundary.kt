package com.parth.reverie.data.remote

/**
 * Architectural seam separating future optional cloud synchronization from local-first repositories.
 * Milestone 1 is strictly offline-first and guest-first with zero cloud or Firebase dependencies.
 */
interface SyncBoundary {
    val isSyncAvailable: Boolean
}

class NoOpSyncBoundary : SyncBoundary {
    override val isSyncAvailable: Boolean = false
}
