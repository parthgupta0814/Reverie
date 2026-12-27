package com.reverie.app.domain.models

enum class ThemeMode(val storageValue: String, val label: String) {
    WARM_LIGHT("WARM_LIGHT", "Warm Ivory"),
    SYSTEM("SYSTEM", "Follow System"),
    DARK("DARK", "Evening Dark"),
    ;

    companion object {
        fun fromStorageValue(value: String?): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: WARM_LIGHT
    }
}

enum class MainIntention(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    STUDY_CAREER(
        id = "study_career",
        title = "Study & Career",
        subtitle = "Focus, mastery, and purposeful work",
    ),
    WELLBEING(
        id = "wellbeing",
        title = "Wellbeing",
        subtitle = "Rest, vitality, and calm routines",
    ),
    RELATIONSHIPS(
        id = "relationships",
        title = "Relationships",
        subtitle = "Presence, connection, and compassion",
    ),
    PERSONAL_GROWTH(
        id = "personal_growth",
        title = "Personal Growth",
        subtitle = "Self-awareness, habits, and clarity",
    ),
    FINANCIAL_GOALS(
        id = "financial_goals",
        title = "Financial Goals",
        subtitle = "Stability, intention, and abundance",
    ),
    OTHER(
        id = "other",
        title = "Other",
        subtitle = "Define your own quiet intention",
    ),
    ;

    companion object {
        fun fromId(id: String?): MainIntention? = entries.firstOrNull { it.id == id }
    }
}

enum class JournalCategory(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    GRATITUDE(
        id = "gratitude",
        title = "Gratitude",
        subtitle = "Notice quiet moments worth keeping",
    ),
    REFLECTION(
        id = "reflection",
        title = "Daily Reflection",
        subtitle = "Check in with your mind and energy",
    ),
    MANIFESTATION(
        id = "manifestation",
        title = "Manifestation",
        subtitle = "Write as your future self already lives it",
    ),
    FREE_WRITE(
        id = "free_write",
        title = "Free Write",
        subtitle = "Unstructured space for clear thought",
    ),
}

data class UserProfile(
    val id: Long = 1L,
    val displayName: String = "",
    val primaryIntention: String = "",
    val customIntention: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    val resolvedIntentionLabel: String
        get() {
            val custom = customIntention?.trim().orEmpty()
            if (custom.isNotEmpty()) return custom
            return MainIntention.fromId(primaryIntention)?.title ?: primaryIntention
        }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val userName: String = "",
    val primaryIntentionId: String = "",
    val customIntention: String = "",
    val themeMode: ThemeMode = ThemeMode.WARM_LIGHT,
    val dailyRemindersEnabled: Boolean = false,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val audioAmbientEnabled: Boolean = true,
    val audioVolume: Float = 0.7f,
    val breathingMusicEnabled: Boolean = true,
    val breathingVoiceEnabled: Boolean = true,
    val breathingMusicVolume: Float = 0.65f,
    val breathingVoiceVolume: Float = 0.85f,
)

data class Ritual(
    val id: Long,
    val title: String,
    val description: String,
    val scheduledTimeOfDay: String,
    val durationMinutes: Int,
    val isEnabled: Boolean,
    val sortOrder: Int = 0,
    val ritualType: RitualType = RitualType.CUSTOM,
    val promptText: String = "",
    val affirmationText: String = "",
    val repetitionsPerSession: Int = 3,
    val sessionsPerDay: Int = 1,
    val sessionNamesCsv: String = "Session 1",
    val sessionRepetitionsCsv: String = "",
    val scheduleDaysMask: Int = 127,
    val reminderEnabled: Boolean = false,
    val reminderTimesCsv: String = "",
    val startDateIso: String = "",
    val endDateIso: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

data class DailyProgress(
    val dateIso: String,
    val completedRitualsCount: Int,
    val totalRitualsCount: Int,
    val intentionText: String,
    val mindfulMinutes: Int,
) {
    val completionFraction: Float
        get() = if (totalRitualsCount <= 0) 0f else (completedRitualsCount.toFloat() / totalRitualsCount).coerceIn(0f, 1f)
}

data class VisionBoard(
    val id: Long,
    val title: String,
    val description: String,
    val coverImagePath: String?,
    val slideDurationSeconds: Int,
    val backgroundMusicPath: String? = null,
    val backgroundMusicTitle: String = "",
    val backgroundMusicEnabled: Boolean = false,
    val backgroundMusicVolume: Float = 0.6f,
    val repeatEnabled: Boolean = false,
    val slideCount: Int = 0,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

data class JournalEntry(
    val id: Long,
    val category: String,
    val title: String,
    val body: String,
    val moodTag: String?,
    val isPinned: Boolean,
    val createdAtEpochMs: Long,
)

data class FutureCapsule(
    val id: Long,
    val title: String,
    val body: String,
    val unlockAtEpochMs: Long,
    val status: String,
    val createdAtEpochMs: Long,
    val openedAtEpochMs: Long?,
)
