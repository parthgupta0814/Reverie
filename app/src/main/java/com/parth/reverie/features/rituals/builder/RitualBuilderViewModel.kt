package com.parth.reverie.features.rituals.builder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.common.readLongArg
import com.parth.reverie.domain.models.DayOfWeekMask
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.sessionPlans
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.usecases.DeleteRitualUseCase
import com.parth.reverie.domain.usecases.RitualValidator
import com.parth.reverie.domain.usecases.SaveAndScheduleRitualUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

data class RitualBuilderUiState(
    val ritualId: Long? = null,
    val title: String = "",
    val description: String = "",
    val promptText: String = "",
    val affirmationText: String = "",
    val repetitionsPerSessionText: String = "5",
    val sessionsPerDayText: String = "1",
    val sessionNames: List<String> = listOf("Session 1"),
    val sessionRepetitionsText: List<String> = listOf("5"),
    val reminderTimes: List<String> = listOf("08:00"),
    val scheduleDaysMask: Int = DayOfWeekMask.ALL_DAYS,
    val reminderEnabled: Boolean = false,
    val startDateIso: String = "",
    val endDateIso: String = "",
    val isEnabled: Boolean = true,
    val ritualType: RitualType = RitualType.CUSTOM,
    val validationError: String? = null,
    val isLoadingExisting: Boolean = false,
    val isSaving: Boolean = false,
    val isDeleting: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
)

@HiltViewModel
class RitualBuilderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val ritualRepository: RitualRepository,
    private val saveAndScheduleRitualUseCase: SaveAndScheduleRitualUseCase,
    private val deleteRitualUseCase: DeleteRitualUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val editId: Long? = savedStateHandle.readLongArg("ritualId", -1L).takeIf { it > 0L }

    private val _uiState = MutableStateFlow(
        RitualBuilderUiState(
            ritualId = editId,
            startDateIso = DateUtils.formatIsoDate(timeProvider.today()),
            isLoadingExisting = editId != null,
        ),
    )
    val uiState: StateFlow<RitualBuilderUiState> = _uiState.asStateFlow()

    init {
        if (editId != null) {
            viewModelScope.launch {
                val existing = ritualRepository.getRitualById(editId)
                if (existing == null) {
                    _uiState.update { it.copy(isLoadingExisting = false, validationError = "Ritual not found.") }
                    return@launch
                }
                val plans = existing.sessionPlans()
                _uiState.update {
                    it.copy(
                        ritualId = existing.id,
                        title = existing.title,
                        description = existing.description,
                        promptText = existing.promptText,
                        affirmationText = existing.affirmationText,
                        repetitionsPerSessionText = existing.repetitionsPerSession.toString(),
                        sessionsPerDayText = existing.sessionsPerDay.toString(),
                        sessionNames = plans.map { p -> p.name },
                        sessionRepetitionsText = plans.map { p -> p.targetRepetitions.toString() },
                        reminderTimes = plans.map { p -> p.reminderTime24h ?: "08:00" },
                        scheduleDaysMask = existing.scheduleDaysMask,
                        reminderEnabled = existing.reminderEnabled,
                        startDateIso = existing.startDateIso.ifBlank { DateUtils.formatIsoDate(timeProvider.today()) },
                        endDateIso = existing.endDateIso.orEmpty(),
                        isEnabled = existing.isEnabled,
                        ritualType = existing.ritualType,
                        isLoadingExisting = false,
                    )
                }
            }
        }
    }

    fun applyQuickPreset(name: String, sessions: Int, reps: Int, names: List<String>, perSessionReps: List<Int>? = null) {
        val defaultTimes = listOf("08:00", "14:00", "21:00", "10:00", "16:00", "19:00")
        _uiState.update {
            it.copy(
                title = name,
                sessionsPerDayText = sessions.toString(),
                repetitionsPerSessionText = reps.toString(),
                sessionNames = (0 until sessions).map { i -> names.getOrElse(i) { "Session ${i + 1}" } },
                sessionRepetitionsText = (0 until sessions).map { i ->
                    (perSessionReps?.getOrNull(i) ?: reps).toString()
                },
                reminderTimes = (0 until sessions).map { i -> defaultTimes.getOrElse(i) { "08:00" } },
                validationError = null,
            )
        }
    }

    fun onTitleChanged(value: String) = _uiState.update { it.copy(title = value.take(60), validationError = null) }
    fun onDescriptionChanged(value: String) = _uiState.update { it.copy(description = value.take(200), validationError = null) }
    fun onPromptChanged(value: String) = _uiState.update { it.copy(promptText = value.take(200), validationError = null) }
    fun onAffirmationChanged(value: String) = _uiState.update { it.copy(affirmationText = value.take(220), validationError = null) }
    fun onStartDateChanged(value: String) = _uiState.update { it.copy(startDateIso = value.take(10), validationError = null) }
    fun onEndDateChanged(value: String) = _uiState.update { it.copy(endDateIso = value.take(10), validationError = null) }
    fun onReminderEnabledChanged(enabled: Boolean) = _uiState.update { it.copy(reminderEnabled = enabled, validationError = null) }
    fun onEnabledChanged(enabled: Boolean) = _uiState.update { it.copy(isEnabled = enabled) }

    fun onToggleDay(day: DayOfWeek) {
        _uiState.update {
            it.copy(
                scheduleDaysMask = DayOfWeekMask.toggle(it.scheduleDaysMask, day),
                validationError = null,
            )
        }
    }

    fun onSessionsPerDayChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(2)
        val count = digits.toIntOrNull()?.coerceIn(1, 12)
        _uiState.update { state ->
            if (count == null) {
                state.copy(sessionsPerDayText = digits, validationError = null)
            } else {
                val defaultRep = state.repetitionsPerSessionText.ifBlank { "3" }
                state.copy(
                    sessionsPerDayText = digits,
                    sessionNames = (0 until count).map { i -> state.sessionNames.getOrElse(i) { "Session ${i + 1}" } },
                    sessionRepetitionsText = (0 until count).map { i -> state.sessionRepetitionsText.getOrElse(i) { defaultRep } },
                    reminderTimes = (0 until count).map { i -> state.reminderTimes.getOrElse(i) { "08:00" } },
                    validationError = null,
                )
            }
        }
    }

    fun onDefaultRepsChanged(value: String) {
        val digits = value.filter { it.isDigit() }.take(3)
        _uiState.update { it.copy(repetitionsPerSessionText = digits, validationError = null) }
    }

    fun onSessionNameChanged(index: Int, value: String) {
        _uiState.update { state ->
            val updated = state.sessionNames.toMutableList()
            if (index in updated.indices) updated[index] = value.take(40)
            state.copy(sessionNames = updated, validationError = null)
        }
    }

    fun onSessionRepsChanged(index: Int, value: String) {
        val digits = value.filter { it.isDigit() }.take(3)
        _uiState.update { state ->
            val updated = state.sessionRepetitionsText.toMutableList()
            if (index in updated.indices) updated[index] = digits
            state.copy(sessionRepetitionsText = updated, validationError = null)
        }
    }

    fun onReminderTimeChanged(index: Int, value: String) {
        _uiState.update { state ->
            val updated = state.reminderTimes.toMutableList()
            if (index in updated.indices) updated[index] = value.take(5)
            state.copy(reminderTimes = updated, validationError = null)
        }
    }

    fun onSave() {
        val s = _uiState.value
        if (s.isSaving || s.isDeleting) return
        val sessions = s.sessionsPerDayText.toIntOrNull() ?: 0
        val defaultReps = s.repetitionsPerSessionText.toIntOrNull() ?: 0
        val perSessionReps = s.sessionRepetitionsText.take(sessions.coerceAtLeast(1)).map { it.toIntOrNull() ?: 0 }
        val names = s.sessionNames.take(sessions.coerceAtLeast(1)).mapIndexed { idx, name ->
            name.trim().ifBlank { "Session ${idx + 1}" }
        }
        val times = s.reminderTimes.take(sessions.coerceAtLeast(1)).map { it.trim() }

        val error = RitualValidator.validate(
            RitualValidator.DraftInput(
                title = s.title,
                description = s.description,
                promptText = s.promptText,
                affirmationText = s.affirmationText,
                repetitionsPerSession = defaultReps,
                sessionsPerDay = sessions,
                sessionNames = names,
                sessionRepetitions = perSessionReps,
                scheduleDaysMask = s.scheduleDaysMask,
                startDateIso = s.startDateIso,
                endDateIso = s.endDateIso.takeIf { it.isNotBlank() },
                reminderTimes = times,
                reminderEnabled = s.reminderEnabled,
            ),
        )

        if (error != null) {
            _uiState.update { it.copy(validationError = error) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null) }
            try {
                val ritual = Ritual(
                    id = s.ritualId ?: 0L,
                    title = s.title.trim(),
                    description = s.description.trim(),
                    scheduledTimeOfDay = "MORNING",
                    durationMinutes = 5,
                    isEnabled = s.isEnabled,
                    ritualType = s.ritualType,
                    promptText = s.promptText.trim(),
                    affirmationText = s.affirmationText.trim(),
                    repetitionsPerSession = defaultReps,
                    sessionsPerDay = sessions,
                    sessionNamesCsv = names.joinToString("|"),
                    sessionRepetitionsCsv = perSessionReps.joinToString(","),
                    scheduleDaysMask = s.scheduleDaysMask,
                    reminderEnabled = s.reminderEnabled,
                    reminderTimesCsv = times.joinToString(","),
                    startDateIso = s.startDateIso.trim(),
                    endDateIso = s.endDateIso.trim().ifBlank { null },
                )
                saveAndScheduleRitualUseCase(ritual)
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        validationError = e.message?.takeIf { m -> m.isNotBlank() }
                            ?: "Could not save ritual. Please try again.",
                    )
                }
            }
        }
    }

    fun onDelete() {
        val s = _uiState.value
        val id = s.ritualId ?: return
        if (s.isDeleting || s.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true, validationError = null) }
            try {
                deleteRitualUseCase(id)
                _uiState.update { it.copy(isDeleting = false, isDeleted = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        validationError = e.message?.takeIf { m -> m.isNotBlank() }
                            ?: "Could not delete ritual. Please try again.",
                    )
                }
            }
        }
    }
}
