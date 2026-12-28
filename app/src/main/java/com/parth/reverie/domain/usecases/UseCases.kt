package com.parth.reverie.domain.usecases

import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.repositories.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class CompleteOnboardingUseCase @Inject constructor(
    private val userProfileRepository: UserProfileRepository,
    private val preferencesRepository: PreferencesRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        displayName: String,
        primaryIntentionId: String = "",
        customIntention: String = "",
        selectedGoalIds: List<String> = emptyList(),
        avatarUrl: String? = null,
        avatarLocalPath: String? = null,
        email: String? = null,
        uid: String = "",
    ) {
        val now = timeProvider.nowEpochMs()
        val existing = userProfileRepository.getProfile()
        val cleanName = displayName.trim()
        val goals = if (selectedGoalIds.isNotEmpty()) {
            selectedGoalIds.distinct()
        } else {
            GoalSelectionCodec.decode(null, primaryIntentionId)
        }
        val primaryId = goals.firstOrNull().orEmpty()
        val cleanCustom = customIntention.trim().ifBlank { null }

        userProfileRepository.saveProfile(
            UserProfile(
                id = existing?.id ?: 1L,
                displayName = cleanName,
                primaryIntention = primaryId,
                selectedGoalIds = goals,
                customIntention = cleanCustom,
                avatarUrl = avatarUrl ?: existing?.avatarUrl,
                avatarLocalPath = avatarLocalPath ?: existing?.avatarLocalPath,
                email = email ?: existing?.email,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
            ),
        )
        preferencesRepository.saveOnboardingResult(
            userName = cleanName,
            primaryIntentionId = primaryId,
            customIntention = cleanCustom.orEmpty(),
            selectedGoalIds = goals,
            avatarUrl = avatarUrl ?: existing?.avatarUrl,
            avatarLocalPath = avatarLocalPath ?: existing?.avatarLocalPath,
            uid = uid,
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
        primaryIntentionId: String = "",
        customIntention: String = "",
        selectedGoalIds: List<String> = emptyList(),
        avatarUrl: String? = null,
        avatarLocalPath: String? = null,
        clearAvatar: Boolean = false,
        email: String? = null,
    ) {
        val now = timeProvider.nowEpochMs()
        val existing = userProfileRepository.getProfile()
        val cleanName = displayName.trim()
        val goals = if (selectedGoalIds.isNotEmpty()) {
            selectedGoalIds.distinct()
        } else {
            GoalSelectionCodec.decode(null, primaryIntentionId)
        }
        val primaryId = goals.firstOrNull().orEmpty()
        val cleanCustom = customIntention.trim().ifBlank { null }
        val finalAvatarUrl = if (clearAvatar) null else (avatarUrl ?: existing?.avatarUrl)
        val finalAvatarLocal = if (clearAvatar) null else (avatarLocalPath ?: existing?.avatarLocalPath)

        userProfileRepository.saveProfile(
            UserProfile(
                id = existing?.id ?: 1L,
                displayName = cleanName,
                primaryIntention = primaryId,
                selectedGoalIds = goals,
                customIntention = cleanCustom,
                avatarUrl = finalAvatarUrl,
                avatarLocalPath = finalAvatarLocal,
                email = email ?: existing?.email,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
            ),
        )
        preferencesRepository.updateUserProfileSummary(
            userName = cleanName,
            primaryIntentionId = primaryId,
            customIntention = cleanCustom.orEmpty(),
            selectedGoalIds = goals,
            avatarUrl = finalAvatarUrl.orEmpty(),
            avatarLocalPath = finalAvatarLocal.orEmpty(),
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
