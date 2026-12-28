package com.parth.reverie.features.rituals.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.notifications.RitualReminderScheduler
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.usecases.SaveAndScheduleRitualUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RemindersUiState(
    val rituals: List<Ritual> = emptyList(),
    val hasNotificationPermission: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class RitualRemindersViewModel @Inject constructor(
    ritualRepository: RitualRepository,
    private val reminderScheduler: RitualReminderScheduler,
    private val saveAndScheduleRitualUseCase: SaveAndScheduleRitualUseCase,
) : ViewModel() {

    private val permissionFlow = MutableStateFlow(reminderScheduler.hasNotificationPermission())
    private val statusFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RemindersUiState> = combine(
        ritualRepository.observeAllRituals(),
        permissionFlow,
        statusFlow,
    ) { rituals, hasPerm, message ->
        RemindersUiState(
            rituals = rituals,
            hasNotificationPermission = hasPerm,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RemindersUiState(hasNotificationPermission = reminderScheduler.hasNotificationPermission()),
    )

    fun refreshPermission() {
        permissionFlow.value = reminderScheduler.hasNotificationPermission()
    }

    fun toggleRitualReminder(ritual: Ritual, enabled: Boolean) {
        viewModelScope.launch {
            saveAndScheduleRitualUseCase(ritual.copy(reminderEnabled = enabled))
            statusFlow.value = if (enabled) {
                "Reminders scheduled for ${ritual.title}"
            } else {
                "Reminders cancelled for ${ritual.title}"
            }
        }
    }

    fun updateDaysMask(ritual: Ritual, mask: Int) {
        viewModelScope.launch {
            saveAndScheduleRitualUseCase(ritual.copy(scheduleDaysMask = mask))
        }
    }

    fun updateReminderTimesCsv(ritual: Ritual, csv: String) {
        viewModelScope.launch {
            saveAndScheduleRitualUseCase(ritual.copy(reminderTimesCsv = csv))
        }
    }
}
