package com.reverie.app.domain.usecases

import com.reverie.app.core.common.TimeProvider
import com.reverie.app.domain.models.UserPreferences
import com.reverie.app.domain.models.UserProfile
import com.reverie.app.domain.repositories.PreferencesRepository
import com.reverie.app.domain.repositories.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class CompleteOnboardingUseCase @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
    private val preferencesRepository: PreferencesRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        displayName: String,
        primaryIntentionId: String,
        customIntention: String,
    ) {
        val now = timeProvider.nowEpochMs()
        val existing = userProfileRepository.getProfile()
        val cleanName = displayName.trim()
        val cleanIntention = primaryIntentionId.trim()
        val cleanCustom = customIntention.trim().ifBlank { null }

        userProfileRepository.saveProfile(
            UserProfile(
                id = existing?.id ?: 1L,
                displayName = cleanName,
                primaryIntention = cleanIntention,
                customIntention = cleanCustom,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
            ),
        )
        preferencesRepository.saveOnboardingResult(
            userName = cleanName,
            primaryIntentionId = cleanIntention,
            customIntention = cleanCustom.orEmpty(),
        )
    }
}

class SaveUserProfileUseCase @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
    private val preferencesRepository: PreferencesRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        displayName: String,
        primaryIntentionId: String,
        customIntention: String,
    ) {
        val now = timeProvider.nowEpochMs()
        val existing = userProfileRepository.getProfile()
        val cleanName = displayName.trim()
        val cleanIntention = primaryIntentionId.trim()
        val cleanCustom = customIntention.trim().ifBlank { null }

        userProfileRepository.saveProfile(
            UserProfile(
                id = existing?.id ?: 1L,
                displayName = cleanName,
                primaryIntention = cleanIntention,
                customIntention = cleanCustom,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
            ),
        )
        preferencesRepository.updateUserProfileSummary(
            userName = cleanName,
            primaryIntentionId = cleanIntention,
            customIntention = cleanCustom.orEmpty(),
        )
    }
}

class ObservePreferencesUseCase @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
) {
    operator fun invoke(): Flow<UserPreferences> = preferencesRepository.preferences
}

class ObserveUserProfileUseCase @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
) {
    operator fun invoke(): Flow<UserProfile?> = userProfileRepository.observeProfile()
}
