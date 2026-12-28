package com.parth.reverie.domain.models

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
    PERSONAL_GROWTH(
        id = "personal_growth",
        title = "Personal Growth",
        subtitle = "Self-awareness, habits, and clarity",
    ),
    CONFIDENCE(
        id = "confidence",
        title = "Confidence",
        subtitle = "Self-trust and grounded presence",
    ),
    STUDY_CAREER(
        id = "study_career",
        title = "Career Success",
        subtitle = "Focus, mastery, and purposeful work",
    ),
    FINANCIAL_GOALS(
        id = "financial_goals",
        title = "Financial Abundance",
        subtitle = "Stability, intention, and abundance",
    ),
    RELATIONSHIPS(
        id = "relationships",
        title = "Better Relationships",
        subtitle = "Presence, connection, and compassion",
    ),
    WELLBEING(
        id = "wellbeing",
        title = "Health & Wellbeing",
        subtitle = "Rest, vitality, and calm routines",
    ),
    MINDFULNESS(
        id = "mindfulness",
        title = "Mindfulness",
        subtitle = "Slowing down and noticing each moment",
    ),
    INNER_PEACE(
        id = "inner_peace",
        title = "Inner Peace",
        subtitle = "Stillness, acceptance, and emotional ease",
    ),
    CREATIVITY(
        id = "creativity",
        title = "Creativity",
        subtitle = "Curiosity, expression, and fresh ideas",
    ),
    SPIRITUAL_GROWTH(
        id = "spiritual_growth",
        title = "Spiritual Growth",
        subtitle = "Meaning, gratitude, and deeper connection",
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

/**
 * Encodes/decodes multiple selected goals while migrating legacy single-goal profiles safely.
 */
object GoalSelectionCodec {
    fun decode(csv: String?, legacyPrimaryId: String? = null): List<String> {
        val fromCsv = csv.orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (fromCsv.isNotEmpty()) return fromCsv
        val legacy = legacyPrimaryId?.trim().orEmpty()
        return if (legacy.isNotEmpty()) listOf(legacy) else emptyList()
    }

    fun encode(goalIds: Collection<String>): String =
        goalIds.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")

    fun toggle(currentIds: List<String>, goalId: String): List<String> =
        if (goalId in currentIds) currentIds.filterNot { it == goalId } else currentIds + goalId

    fun resolveTitles(goalIds: List<String>): List<String> =
        goalIds.distinct().map { id -> MainIntention.fromId(id)?.title ?: id }
}

enum class JournalCategory(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    ANGEL_NUMBERS(
        id = "angel_numbers",
        title = "Angel Numbers",
        subtitle = "Note repeating numbers and personal meaning",
    ),
    COINCIDENCES(
        id = "coincidences",
        title = "Coincidences",
        subtitle = "Record unexpected moments worth remembering",
    ),
    MEANINGFUL_MOMENTS(
        id = "meaningful_moments",
        title = "Meaningful Moments",
        subtitle = "Keep experiences that stayed with you",
    ),
    DAILY_REFLECTIONS(
        id = "daily_reflections",
        title = "Daily Reflections",
        subtitle = "Check in with today and set tomorrow's focus",
    ),
    ;

    companion object {
        fun fromId(id: String?): JournalCategory = fromIdOrNull(id) ?: DAILY_REFLECTIONS

        fun fromIdOrNull(id: String?): JournalCategory? = when (id?.lowercase()) {
            ANGEL_NUMBERS.id, "manifestation" -> ANGEL_NUMBERS
            COINCIDENCES.id, "free_write" -> COINCIDENCES
            MEANINGFUL_MOMENTS.id, "gratitude" -> MEANINGFUL_MOMENTS
            DAILY_REFLECTIONS.id, "reflection" -> DAILY_REFLECTIONS
            else -> null
        }
    }
}

data class UserProfile(
    val id: Long = 1L,
    val displayName: String = "",
    val primaryIntention: String = "",
    val selectedGoalIds: List<String> = emptyList(),
    val customIntention: String? = null,
    val avatarUrl: String? = null,
    val avatarLocalPath: String? = null,
    val email: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    val effectiveGoalIds: List<String>
        get() = if (selectedGoalIds.isNotEmpty()) {
            selectedGoalIds.distinct()
        } else {
            GoalSelectionCodec.decode(null, primaryIntention)
        }

    val resolvedIntentionLabel: String
        get() {
            val custom = customIntention?.trim().orEmpty()
            if (custom.isNotEmpty()) return custom
            val titles = GoalSelectionCodec.resolveTitles(effectiveGoalIds)
            return titles.joinToString(" · ")
        }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val onboardingCompletedForUid: String = "",
    val notificationPermissionPrompted: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val userName: String = "",
    val primaryIntentionId: String = "",
    val selectedGoalIds: List<String> = emptyList(),
    val customIntention: String = "",
    val avatarUrl: String = "",
    val avatarLocalPath: String = "",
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
    val lastSyncedAtEpochMs: Long = 0L,
    val lastSyncError: String = "",
    val cloudAutoSyncEnabled: Boolean = true,
    val lastAuthenticatedUid: String = "",
) {
    val effectiveGoalIds: List<String>
        get() = if (selectedGoalIds.isNotEmpty()) {
            selectedGoalIds.distinct()
        } else {
            GoalSelectionCodec.decode(null, primaryIntentionId)
        }
}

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
    val id: Long = 0L,
    val category: String,
    val title: String = "",
    val body: String = "",
    val moodTag: String? = null,
    val angelNumber: String? = null,
    val wentWellPrompt: String = "",
    val tomorrowFocusPrompt: String = "",
    val notes: String = "",
    val entryDateIso: String = "",
    val entryTime24h: String = "09:00",
    val emotionTags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isDraft: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    fun parsedDate(): java.time.LocalDate? =
        entryDateIso.takeIf { it.isNotBlank() }?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }

    fun resolvedEmotions(): List<JournalEmotion> {
        val fromList = emotionTags.mapNotNull { JournalEmotion.fromId(it) }
        if (fromList.isNotEmpty()) return fromList.distinct()
        return listOfNotNull(JournalEmotion.fromId(moodTag))
    }

    fun resolvedCategory(): JournalCategory = JournalCategory.fromId(category)

    fun displayTitle(): String {
        val trimmed = title.trim()
        if (trimmed.isNotEmpty()) return trimmed
        if (!angelNumber.isNullOrBlank()) return "Noticed $angelNumber"
        return resolvedCategory().title
    }

    fun previewSnippet(): String {
        val primary = body.trim()
        if (primary.isNotEmpty()) return primary
        val well = wentWellPrompt.trim()
        if (well.isNotEmpty()) return well
        val focus = tomorrowFocusPrompt.trim()
        if (focus.isNotEmpty()) return focus
        val extra = notes.trim()
        if (extra.isNotEmpty()) return extra
        return ""
    }
}

data class FutureCapsule(
    val id: Long = 0L,
    val title: String = "",
    val lifeNowText: String = "",
    val goalsText: String = "",
    val body: String = "",
    val presetType: String = CapsuleDurationPreset.DAYS_30.id,
    val unlockAtEpochMs: Long = 0L,
    val status: String = CapsuleStatus.DRAFT.storageValue,
    val voiceRecordingPath: String? = null,
    val voiceRecordingDurationMs: Long = 0L,
    val openingZoneId: String = "",
    val sealedAtEpochMs: Long? = null,
    val notificationScheduled: Boolean = false,
    val notificationSentAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
    val openedAtEpochMs: Long? = null,
) {
    fun resolvedStatus(): CapsuleStatus = CapsuleStatus.fromStorage(status)

    fun effectiveStatus(nowEpochMs: Long): CapsuleStatus =
        CapsuleDateCalculator.resolveEffectiveStatus(resolvedStatus(), unlockAtEpochMs, nowEpochMs)

    fun resolvedPreset(): CapsuleDurationPreset = CapsuleDurationPreset.fromId(presetType)

    fun countdown(nowEpochMs: Long): CapsuleCountdown =
        CapsuleDateCalculator.calculateCountdown(unlockAtEpochMs, nowEpochMs)

    fun displayTitle(): String = title.trim().ifEmpty { "A note to my future self" }

    val hasVoiceNote: Boolean get() = !voiceRecordingPath.isNullOrBlank()
    val isEditable: Boolean get() = resolvedStatus().isEditable
}
