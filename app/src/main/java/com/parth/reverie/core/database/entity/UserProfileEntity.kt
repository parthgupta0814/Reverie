package com.parth.reverie.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: Long = DEFAULT_GUEST_PROFILE_ID,
    val displayName: String,
    val primaryIntention: String,
    val customIntention: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    companion object {
        const val DEFAULT_GUEST_PROFILE_ID = 1L
    }
}
