package com.parth.reverie.features.journal.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.AngelNumberCatalog
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.repositories.JournalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class JournalEditorUiState(
    val isLoading: Boolean = true,
    val entryId: Long = 0L,
    val isExistingPublished: Boolean = false,
    val category: JournalCategory = JournalCategory.DAILY_REFLECTIONS,
    val title: String = "",
    val body: String = "",
    val angelNumber: String = "",
    val customAngelInput: String = "",
    val showInterpretation: Boolean = false,
    val wentWellPrompt: String = "",
    val tomorrowFocusPrompt: String = "",
    val notes: String = "",
    val entryDateIso: String = "",
    val entryTime24h: String = "09:00",
    val selectedEmotionIds: Set<String> = emptySet(),
    val isPinned: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val draftStatusLabel: String = "",
    val validationMessage: String? = null,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
) {
    val hasAnyContent: Boolean
        get() = title.isNotBlank() ||
            body.isNotBlank() ||
            angelNumber.isNotBlank() ||
            wentWellPrompt.isNotBlank() ||
            tomorrowFocusPrompt.isNotBlank() ||
            notes.isNotBlank()
}

@HiltViewModel
class JournalEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val journalRepository: JournalRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val argEntryId: Long = savedStateHandle.get<Long>("entryId")
        ?: savedStateHandle.get<String>("entryId")?.toLongOrNull()
        ?: -1L
    private val argCategory: String = savedStateHandle.get<String>("category").orEmpty()
    private val argDateIso: String = savedStateHandle.get<String>("dateIso").orEmpty()
    private val argAngelNumber: String = savedStateHandle.get<String>("angelNumber").orEmpty()

    private val _uiState = MutableStateFlow(JournalEditorUiState())
    val uiState: StateFlow<JournalEditorUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null
    private var isDirty: Boolean = false

    init {
        loadInitialState()
    }

    private fun loadInitialState() {
        viewModelScope.launch {
            if (argEntryId > 0L) {
                val existing = journalRepository.getEntryById(argEntryId)
                if (existing != null) {
                    val number = existing.angelNumber.orEmpty()
                    val isCustom = number.isNotBlank() && number !in AngelNumberCatalog.QUICK_SELECT_NUMBERS
                    _uiState.value = JournalEditorUiState(
                        isLoading = false,
                        entryId = existing.id,
                        isExistingPublished = !existing.isDraft,
                        category = existing.resolvedCategory(),
                        title = existing.title,
                        body = existing.body,
                        angelNumber = number,
                        customAngelInput = if (isCustom) number else "",
                        showInterpretation = false,
                        wentWellPrompt = existing.wentWellPrompt,
                        tomorrowFocusPrompt = existing.tomorrowFocusPrompt,
                        notes = existing.notes,
                        entryDateIso = existing.entryDateIso.ifBlank { DateUtils.formatIsoDate(timeProvider.today()) },
                        entryTime24h = existing.entryTime24h.ifBlank {
                            val now = timeProvider.currentTime()
                            DateUtils.formatTime24h(now.hour, now.minute)
                        },
                        selectedEmotionIds = existing.emotionTags.toSet(),
                        isPinned = existing.isPinned,
                        createdAtEpochMs = existing.createdAtEpochMs,
                        draftStatusLabel = if (existing.isDraft) "Draft restored" else "",
                    )
                    return@launch
                }
            }

            val initialCategory = JournalCategory.fromId(argCategory.ifBlank { JournalCategory.DAILY_REFLECTIONS.id })
            val initialDate = DateUtils.parseIsoDate(argDateIso) ?: timeProvider.today()
            val initialDateIso = DateUtils.formatIsoDate(initialDate)
            val nowTime = timeProvider.currentTime()
            val initialTime = DateUtils.formatTime24h(nowTime.hour, nowTime.minute)

            // Resume today's unfinished Daily Reflection draft automatically
            if (initialCategory == JournalCategory.DAILY_REFLECTIONS && argAngelNumber.isBlank()) {
                val existingDraft = journalRepository.findDraftForCategoryAndDate(initialCategory.id, initialDateIso)
                if (existingDraft != null) {
                    _uiState.value = JournalEditorUiState(
                        isLoading = false,
                        entryId = existingDraft.id,
                        isExistingPublished = false,
                        category = initialCategory,
                        title = existingDraft.title,
                        body = existingDraft.body,
                        wentWellPrompt = existingDraft.wentWellPrompt,
                        tomorrowFocusPrompt = existingDraft.tomorrowFocusPrompt,
                        notes = existingDraft.notes,
                        entryDateIso = existingDraft.entryDateIso,
                        entryTime24h = existingDraft.entryTime24h,
                        selectedEmotionIds = existingDraft.emotionTags.toSet(),
                        isPinned = existingDraft.isPinned,
                        createdAtEpochMs = existingDraft.createdAtEpochMs,
                        draftStatusLabel = "Draft restored",
                    )
                    return@launch
                }
            }

            val prefilledNumber = AngelNumberCatalog.normalizeNumber(argAngelNumber).orEmpty()
            val isCustom = prefilledNumber.isNotBlank() && prefilledNumber !in AngelNumberCatalog.QUICK_SELECT_NUMBERS
            _uiState.value = JournalEditorUiState(
                isLoading = false,
                category = initialCategory,
                angelNumber = prefilledNumber,
                customAngelInput = if (isCustom) prefilledNumber else "",
                entryDateIso = initialDateIso,
                entryTime24h = initialTime,
                createdAtEpochMs = timeProvider.nowEpochMs(),
            )
            if (prefilledNumber.isNotBlank()) {
                isDirty = true
            }
        }
    }

    fun selectCategory(category: JournalCategory) {
        updateField { it.copy(category = category, validationMessage = null) }
    }

    fun onTitleChanged(value: String) {
        updateField { it.copy(title = value, validationMessage = null) }
    }

    fun onBodyChanged(value: String) {
        updateField { it.copy(body = value, validationMessage = null) }
    }

    fun onWentWellChanged(value: String) {
        updateField { it.copy(wentWellPrompt = value, validationMessage = null) }
    }

    fun onTomorrowFocusChanged(value: String) {
        updateField { it.copy(tomorrowFocusPrompt = value, validationMessage = null) }
    }

    fun onNotesChanged(value: String) {
        updateField { it.copy(notes = value) }
    }

    fun selectQuickAngelNumber(number: String) {
        updateField {
            it.copy(
                angelNumber = number,
                customAngelInput = "",
                validationMessage = null,
            )
        }
    }

    fun onCustomAngelNumberChanged(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(10)
        updateField {
            it.copy(
                customAngelInput = digits,
                angelNumber = digits,
                validationMessage = null,
            )
        }
    }

    fun toggleInterpretationVisibility() {
        _uiState.update { it.copy(showInterpretation = !it.showInterpretation) }
    }

    fun toggleEmotion(emotionId: String) {
        updateField { state ->
            val updated = if (emotionId in state.selectedEmotionIds) {
                state.selectedEmotionIds - emotionId
            } else {
                state.selectedEmotionIds + emotionId
            }
            state.copy(selectedEmotionIds = updated)
        }
    }

    fun selectDate(date: LocalDate) {
        updateField { it.copy(entryDateIso = DateUtils.formatIsoDate(date)) }
    }

    fun selectTime(hour: Int, minute: Int) {
        updateField { it.copy(entryTime24h = DateUtils.formatTime24h(hour, minute)) }
    }

    fun togglePinned() {
        updateField { it.copy(isPinned = !it.isPinned) }
    }

    fun dismissValidationMessage() {
        _uiState.update { it.copy(validationMessage = null) }
    }

    private fun updateField(transform: (JournalEditorUiState) -> JournalEditorUiState) {
        isDirty = true
        _uiState.update(transform)
        scheduleAutoSaveDraftIfApplicable()
    }

    private fun scheduleAutoSaveDraftIfApplicable() {
        val current = _uiState.value
        if (current.isLoading || current.isExistingPublished || current.isSaved || current.isDeleted) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            persistDraftNow()
        }
    }

    fun onLifecyclePause() {
        val current = _uiState.value
        if (!current.isLoading && !current.isExistingPublished && !current.isSaved && !current.isDeleted && isDirty) {
            autoSaveJob?.cancel()
            viewModelScope.launch { persistDraftNow() }
        }
    }

    private suspend fun persistDraftNow() {
        val state = _uiState.value
        if (state.isExistingPublished || !state.hasAnyContent || state.isSaved || state.isDeleted) return
        val now = timeProvider.nowEpochMs()
        val entry = state.toJournalEntry(isDraft = true, nowEpochMs = now)
        val savedId = journalRepository.upsertEntry(entry)
        isDirty = false
        _uiState.update {
            it.copy(
                entryId = if (it.entryId > 0L) it.entryId else savedId,
                createdAtEpochMs = if (it.createdAtEpochMs > 0L) it.createdAtEpochMs else now,
                draftStatusLabel = "Draft saved",
            )
        }
    }

    fun saveEntry() {
        val state = _uiState.value
        if (state.category == JournalCategory.ANGEL_NUMBERS && AngelNumberCatalog.normalizeNumber(state.angelNumber) == null) {
            _uiState.update { it.copy(validationMessage = "Select or enter an angel number before saving.") }
            return
        }
        if (!state.hasAnyContent) {
            _uiState.update { it.copy(validationMessage = "Write a few words before saving this entry.") }
            return
        }
        autoSaveJob?.cancel()
        viewModelScope.launch {
            val now = timeProvider.nowEpochMs()
            val entry = state.toJournalEntry(isDraft = false, nowEpochMs = now)
            val savedId = journalRepository.upsertEntry(entry)
            isDirty = false
            _uiState.update {
                it.copy(
                    entryId = if (it.entryId > 0L) it.entryId else savedId,
                    isExistingPublished = true,
                    draftStatusLabel = "",
                    isSaved = true,
                )
            }
        }
    }

    fun deleteEntry() {
        autoSaveJob?.cancel()
        val targetId = _uiState.value.entryId
        if (targetId <= 0L) {
            _uiState.update { it.copy(isDeleted = true) }
            return
        }
        viewModelScope.launch {
            journalRepository.deleteEntryById(targetId)
            isDirty = false
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    private fun JournalEditorUiState.toJournalEntry(
        isDraft: Boolean,
        nowEpochMs: Long,
    ): JournalEntry {
        val normalizedNumber = if (category == JournalCategory.ANGEL_NUMBERS) {
            AngelNumberCatalog.normalizeNumber(angelNumber)
        } else {
            null
        }
        return JournalEntry(
            id = entryId,
            category = category.id,
            title = title.trim(),
            body = body.trim(),
            moodTag = selectedEmotionIds.firstOrNull(),
            angelNumber = normalizedNumber,
            wentWellPrompt = wentWellPrompt.trim(),
            tomorrowFocusPrompt = tomorrowFocusPrompt.trim(),
            notes = notes.trim(),
            entryDateIso = entryDateIso.ifBlank { DateUtils.formatIsoDate(timeProvider.today()) },
            entryTime24h = entryTime24h.ifBlank {
                val now = timeProvider.currentTime()
                DateUtils.formatTime24h(now.hour, now.minute)
            },
            emotionTags = selectedEmotionIds.toList(),
            isPinned = isPinned,
            isDraft = isDraft,
            createdAtEpochMs = if (createdAtEpochMs > 0L) createdAtEpochMs else nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
    }

    companion object {
        private const val AUTO_SAVE_DEBOUNCE_MS = 650L
    }
}
