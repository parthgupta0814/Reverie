package com.parth.reverie.features.timecapsule.editor

import android.media.MediaPlayer
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.audio.VoiceoverRecorder
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.common.readLongArg
import com.parth.reverie.core.notifications.TimeCapsuleNotificationScheduler
import com.parth.reverie.domain.models.CapsuleDateCalculator
import com.parth.reverie.domain.models.CapsuleDurationPreset
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.domain.repositories.TimeCapsuleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class CapsuleEditorUiState(
    val isLoading: Boolean = true,
    val capsuleId: Long = 0L,
    val title: String = "",
    val lifeNowText: String = "",
    val goalsText: String = "",
    val body: String = "",
    val preset: CapsuleDurationPreset = CapsuleDurationPreset.DAYS_30,
    val unlockAtEpochMs: Long = 0L,
    val openingZoneId: String = ZoneId.systemDefault().id,
    val voiceRecordingPath: String? = null,
    val voiceRecordingDurationMs: Long = 0L,
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val isPreviewPlaying: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val draftStatusLabel: String = "",
    val validationMessage: String? = null,
    val lockedRedirectId: Long? = null,
    val sealedCapsuleId: Long? = null,
    val isDeleted: Boolean = false,
) {
    val hasAnyContent: Boolean
        get() = title.isNotBlank() ||
            lifeNowText.isNotBlank() ||
            goalsText.isNotBlank() ||
            body.isNotBlank() ||
            !voiceRecordingPath.isNullOrBlank()
}

@HiltViewModel
class CapsuleEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timeCapsuleRepository: TimeCapsuleRepository,
    private val notificationScheduler: TimeCapsuleNotificationScheduler,
    private val voiceoverRecorder: VoiceoverRecorder,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val argCapsuleId: Long = savedStateHandle.readLongArg("capsuleId", -1L)

    private val _uiState = MutableStateFlow(CapsuleEditorUiState())
    val uiState: StateFlow<CapsuleEditorUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var previewPlayer: MediaPlayer? = null
    private var isDirty: Boolean = false

    init {
        loadInitial()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            val now = timeProvider.nowEpochMs()
            if (argCapsuleId > 0L) {
                val existing = timeCapsuleRepository.getCapsuleById(argCapsuleId)
                if (existing != null) {
                    // Enforce strict immutability: sealed/ready/opened capsules can never be edited
                    if (existing.resolvedStatus() != CapsuleStatus.DRAFT) {
                        _uiState.value = CapsuleEditorUiState(
                            isLoading = false,
                            capsuleId = existing.id,
                            lockedRedirectId = existing.id,
                        )
                        return@launch
                    }
                    _uiState.value = CapsuleEditorUiState(
                        isLoading = false,
                        capsuleId = existing.id,
                        title = existing.title,
                        lifeNowText = existing.lifeNowText,
                        goalsText = existing.goalsText,
                        body = existing.body,
                        preset = existing.resolvedPreset(),
                        unlockAtEpochMs = existing.unlockAtEpochMs,
                        openingZoneId = existing.openingZoneId.ifBlank { ZoneId.systemDefault().id },
                        voiceRecordingPath = existing.voiceRecordingPath,
                        voiceRecordingDurationMs = existing.voiceRecordingDurationMs,
                        createdAtEpochMs = existing.createdAtEpochMs,
                        draftStatusLabel = "Draft restored",
                    )
                    return@launch
                }
            }

            val defaultUnlock = CapsuleDateCalculator.computePresetUnlockEpochMs(
                preset = CapsuleDurationPreset.DAYS_30,
                nowEpochMs = now,
                zoneId = ZoneId.systemDefault(),
            )
            _uiState.value = CapsuleEditorUiState(
                isLoading = false,
                preset = CapsuleDurationPreset.DAYS_30,
                unlockAtEpochMs = defaultUnlock,
                openingZoneId = ZoneId.systemDefault().id,
                createdAtEpochMs = now,
            )
        }
    }

    fun onTitleChanged(value: String) = updateField { it.copy(title = value, validationMessage = null) }
    fun onLifeNowChanged(value: String) = updateField { it.copy(lifeNowText = value, validationMessage = null) }
    fun onGoalsChanged(value: String) = updateField { it.copy(goalsText = value, validationMessage = null) }
    fun onBodyChanged(value: String) = updateField { it.copy(body = value, validationMessage = null) }
    fun dismissValidation() = _uiState.update { it.copy(validationMessage = null) }

    fun selectPreset(preset: CapsuleDurationPreset) {
        if (preset == CapsuleDurationPreset.CUSTOM) {
            _uiState.update { it.copy(preset = preset, validationMessage = null) }
            return
        }
        val zone = ZoneId.systemDefault()
        val unlock = CapsuleDateCalculator.computePresetUnlockEpochMs(
            preset = preset,
            nowEpochMs = timeProvider.nowEpochMs(),
            zoneId = zone,
        )
        updateField {
            it.copy(
                preset = preset,
                unlockAtEpochMs = unlock,
                openingZoneId = zone.id,
                validationMessage = null,
            )
        }
    }

    fun setCustomDateTime(date: LocalDate, hour: Int, minute: Int) {
        val zone = ZoneId.systemDefault()
        val candidate = CapsuleDateCalculator.computeCustomUnlockEpochMs(date, hour, minute, zone)
        val validationError = CapsuleDateCalculator.validateUnlockTimestamp(candidate, timeProvider.nowEpochMs())
        if (validationError != null) {
            _uiState.update { it.copy(validationMessage = validationError) }
            return
        }
        updateField {
            it.copy(
                preset = CapsuleDurationPreset.CUSTOM,
                unlockAtEpochMs = candidate,
                openingZoneId = zone.id,
                validationMessage = null,
            )
        }
    }

    fun startVoiceRecording() {
        stopPreviewPlayback()
        if (_uiState.value.isRecording) return
        val started = voiceoverRecorder.startRecording(
            maxDurationMs = CapsuleDateCalculator.MAX_VOICE_RECORDING_MS,
            onMaxDurationReached = {
                viewModelScope.launch { stopVoiceRecording() }
            },
        )
        if (started.isFailure) {
            _uiState.update {
                it.copy(validationMessage = "Couldn't start microphone recording. Please check permissions.")
            }
            return
        }
        _uiState.update { it.copy(isRecording = true, recordingElapsedMs = 0L, validationMessage = null) }
        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            while (_uiState.value.isRecording) {
                val elapsed = voiceoverRecorder.currentDurationMs()
                if (elapsed >= CapsuleDateCalculator.MAX_VOICE_RECORDING_MS) {
                    stopVoiceRecording()
                    break
                }
                _uiState.update { it.copy(recordingElapsedMs = elapsed) }
                delay(100L)
            }
        }
    }

    fun stopVoiceRecording() {
        recordingTimerJob?.cancel()
        if (!_uiState.value.isRecording) return
        val result = voiceoverRecorder.stopRecording()
        val oldPath = _uiState.value.voiceRecordingPath
        result.onSuccess { recorded ->
            // Replace previous unshared recording safely
            if (!oldPath.isNullOrBlank() && oldPath != recorded.filePath) {
                viewModelScope.launch {
                    if (!timeCapsuleRepository.isVoiceFileReferenced(oldPath)) {
                        runCatching { File(oldPath).delete() }
                    }
                }
            }
            updateField {
                it.copy(
                    isRecording = false,
                    recordingElapsedMs = 0L,
                    voiceRecordingPath = recorded.filePath,
                    voiceRecordingDurationMs = recorded.durationMs.coerceAtMost(CapsuleDateCalculator.MAX_VOICE_RECORDING_MS),
                )
            }
        }.onFailure {
            _uiState.update {
                it.copy(
                    isRecording = false,
                    recordingElapsedMs = 0L,
                    validationMessage = "Recording was too short or interrupted.",
                )
            }
        }
    }

    fun onMicPermissionDenied() {
        _uiState.update {
            it.copy(validationMessage = "Microphone permission is needed to attach a voice note.")
        }
    }

    fun togglePreviewPlayback() {
        val path = _uiState.value.voiceRecordingPath ?: return
        if (_uiState.value.isPreviewPlaying) {
            stopPreviewPlayback()
            return
        }
        val file = File(path)
        if (!file.exists()) {
            _uiState.update { it.copy(validationMessage = "Voice recording file was not found.") }
            return
        }
        runCatching {
            previewPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { stopPreviewPlayback() }
                prepare()
                start()
            }
            _uiState.update { it.copy(isPreviewPlaying = true) }
        }.onFailure {
            stopPreviewPlayback()
            _uiState.update { it.copy(validationMessage = "Could not play voice preview.") }
        }
    }

    fun deleteVoiceRecording() {
        stopPreviewPlayback()
        val oldPath = _uiState.value.voiceRecordingPath
        updateField { it.copy(voiceRecordingPath = null, voiceRecordingDurationMs = 0L) }
        if (!oldPath.isNullOrBlank()) {
            viewModelScope.launch {
                persistDraftNow()
                if (!timeCapsuleRepository.isVoiceFileReferenced(oldPath)) {
                    runCatching { File(oldPath).delete() }
                }
            }
        }
    }

    fun stopPreviewPlayback() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        _uiState.update { it.copy(isPreviewPlaying = false) }
    }

    private fun updateField(transform: (CapsuleEditorUiState) -> CapsuleEditorUiState) {
        isDirty = true
        _uiState.update(transform)
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        val state = _uiState.value
        if (state.isLoading || state.sealedCapsuleId != null || state.isDeleted || state.lockedRedirectId != null) return
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            persistDraftNow()
        }
    }

    fun onLifecyclePause() {
        stopPreviewPlayback()
        if (_uiState.value.isRecording) {
            stopVoiceRecording()
        }
        val state = _uiState.value
        if (!state.isLoading && state.sealedCapsuleId == null && !state.isDeleted && state.lockedRedirectId == null && isDirty) {
            autoSaveJob?.cancel()
            viewModelScope.launch { persistDraftNow() }
        }
    }

    private suspend fun persistDraftNow() {
        val state = _uiState.value
        if (!state.hasAnyContent || state.sealedCapsuleId != null || state.isDeleted || state.lockedRedirectId != null) return
        val now = timeProvider.nowEpochMs()
        val id = timeCapsuleRepository.upsertDraft(state.toCapsule(CapsuleStatus.DRAFT, now))
        isDirty = false
        _uiState.update {
            it.copy(
                capsuleId = if (it.capsuleId > 0L) it.capsuleId else id,
                createdAtEpochMs = if (it.createdAtEpochMs > 0L) it.createdAtEpochMs else now,
                draftStatusLabel = "Draft saved",
            )
        }
    }

    fun sealCapsule() {
        stopPreviewPlayback()
        if (_uiState.value.isRecording) {
            stopVoiceRecording()
        }
        val state = _uiState.value
        val now = timeProvider.nowEpochMs()
        val error = CapsuleDateCalculator.validateSealable(
            title = state.title,
            lifeNowText = state.lifeNowText,
            goalsText = state.goalsText,
            letterBody = state.body,
            unlockAtEpochMs = state.unlockAtEpochMs,
            nowEpochMs = now,
        )
        if (error != null) {
            _uiState.update { it.copy(validationMessage = error) }
            return
        }

        autoSaveJob?.cancel()
        viewModelScope.launch {
            val draftId = if (state.capsuleId > 0L) {
                state.capsuleId
            } else {
                timeCapsuleRepository.upsertDraft(state.toCapsule(CapsuleStatus.DRAFT, now))
            }
            val capsuleToSeal = state.copy(capsuleId = draftId).toCapsule(CapsuleStatus.SEALED, now).copy(
                sealedAtEpochMs = now,
            )
            val sealedOk = timeCapsuleRepository.sealCapsule(capsuleToSeal, sealedAtEpochMs = now)
            if (sealedOk) {
                notificationScheduler.scheduleUnlockNotification(capsuleToSeal)
                timeCapsuleRepository.markNotificationScheduled(draftId, true)
                isDirty = false
                _uiState.update { it.copy(capsuleId = draftId, sealedCapsuleId = draftId) }
            } else {
                _uiState.update { it.copy(validationMessage = "This capsule is already sealed.") }
            }
        }
    }

    fun deleteDraft() {
        autoSaveJob?.cancel()
        stopPreviewPlayback()
        if (_uiState.value.isRecording) {
            recordingTimerJob?.cancel()
            voiceoverRecorder.cancelRecording()
        }
        val id = _uiState.value.capsuleId
        if (id <= 0L) {
            _uiState.update { it.copy(isDeleted = true) }
            return
        }
        viewModelScope.launch {
            notificationScheduler.cancelForCapsule(id)
            timeCapsuleRepository.deleteCapsuleById(id)
            isDirty = false
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    private fun CapsuleEditorUiState.toCapsule(status: CapsuleStatus, now: Long): FutureCapsule = FutureCapsule(
        id = capsuleId,
        title = title.trim(),
        lifeNowText = lifeNowText.trim(),
        goalsText = goalsText.trim(),
        body = body.trim(),
        presetType = preset.id,
        unlockAtEpochMs = unlockAtEpochMs,
        status = status.storageValue,
        voiceRecordingPath = voiceRecordingPath,
        voiceRecordingDurationMs = voiceRecordingDurationMs,
        openingZoneId = openingZoneId.ifBlank { ZoneId.systemDefault().id },
        createdAtEpochMs = if (createdAtEpochMs > 0L) createdAtEpochMs else now,
        updatedAtEpochMs = now,
    )

    override fun onCleared() {
        super.onCleared()
        stopPreviewPlayback()
        recordingTimerJob?.cancel()
        if (voiceoverRecorder.isRecording) {
            voiceoverRecorder.cancelRecording()
        }
    }

    companion object {
        private const val AUTO_SAVE_DEBOUNCE_MS = 650L
    }
}
