package com.parth.reverie.data.remote

/**
 * Clean seam connecting repositories to automatic cloud synchronization.
 * Unit tests can safely use NoOpSyncBoundary without Firebase.
 */
interface SyncBoundary {
    val isSyncAvailable: Boolean
    fun notifyDataChanged() = Unit
    suspend fun enqueueDeletion(entityType: String, entityId: String) = Unit
}

class NoOpSyncBoundary : SyncBoundary {
    override val isSyncAvailable: Boolean = false
}
