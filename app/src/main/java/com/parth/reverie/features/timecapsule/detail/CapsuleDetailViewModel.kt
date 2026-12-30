package com.parth.reverie.features.timecapsule.detail

import android.media.MediaPlayer
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.common.readLongArg
import com.parth.reverie.core.notifications.TimeCapsuleNotificationScheduler
import com.parth.reverie.domain.models.CapsuleReply
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.domain.repositories.TimeCapsuleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class CapsuleDetailUiState(
    val capsule: FutureCapsule? = null,
    val replies: List<CapsuleReply> = emptyList(),
    val nowEpochMs: Long = 0L,
    val justSealed: Boolean = false,
    val isUnlockAnimating: Boolean = false,
    val isVoicePlaying: Boolean = false,
    val replyDraft: String = "",
    val errorMessage: String? = null,
    val isDeleted: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
class CapsuleDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val timeCapsuleRepository: TimeCapsuleRepository,
    private val notificationScheduler: TimeCapsuleNotificationScheduler,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val capsuleId: Long = savedStateHandle.readLongArg("capsuleId", -1L)
    private val justSealedArg: Boolean = savedStateHandle.get<Boolean>("justSealed") ?: false

    private val currentEpochMs = MutableStateFlow(timeProvider.nowEpochMs())
    private val isUnlockAnimating = MutableStateFlow(false)
    private val isVoicePlaying = MutableStateFlow(false)
    private val replyDraft = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isDeleted = MutableStateFlow(false)

    private var voicePlayer: MediaPlayer? = null

    init {
        viewModelScope.launch {
            timeCapsuleRepository.reconcileReadyCapsules(timeProvider.nowEpochMs())
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val now = timeProvider.nowEpochMs()
                currentEpochMs.value = now
                timeCapsuleRepository.reconcileReadyCapsules(now)
            }
        }
    }

    val uiState: StateFlow<CapsuleDetailUiState> = combine(
        timeCapsuleRepository.observeCapsuleById(capsuleId),
        timeCapsuleRepository.observeReplies(capsuleId),
        currentEpochMs,
        isUnlockAnimating,
        isVoicePlaying,
    ) { capsule, replies, now, unlocking, playing ->
        CapsuleDetailUiState(
            capsule = capsule,
            replies = replies,
            nowEpochMs = now,
            justSealed = justSealedArg,
            isUnlockAnimating = unlocking,
            isVoicePlaying = playing,
            replyDraft = replyDraft.value,
            errorMessage = errorMessage.value,
            isDeleted = isDeleted.value,
            isLoading = false,
        )
    }.combine(
        combine(replyDraft, errorMessage, isDeleted) { draft, err, deleted -> Triple(draft, err, deleted) },
    ) { state, (draft, err, deleted) ->
        state.copy(replyDraft = draft, errorMessage = err, isDeleted = deleted)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CapsuleDetailUiState(nowEpochMs = currentEpochMs.value, justSealed = justSealedArg, isLoading = true),
    )

    fun openCapsule() {
        val current = uiState.value.capsule ?: return
        if (isUnlockAnimating.value) return
        val now = timeProvider.nowEpochMs()
        if (current.effectiveStatus(now) != CapsuleStatus.READY_TO_OPEN) return

        viewModelScope.launch {
            isUnlockAnimating.value = true
            // Let the envelope flap unfold and letter emerge completely before transitioning
            delay(880L)
            val opened = timeCapsuleRepository.openCapsule(current.id, timeProvider.nowEpochMs())
            if (opened) {
                notificationScheduler.cancelForCapsule(current.id)
            }
            isUnlockAnimating.value = false
        }
    }

    fun toggleVoicePlayback() {
        val path = uiState.value.capsule?.voiceRecordingPath ?: return
        if (isVoicePlaying.value) {
            stopVoicePlayback()
            return
        }
        val file = File(path)
        if (!file.exists()) {
            errorMessage.value = "Voice recording file is unavailable."
            return
        }
        runCatching {
            voicePlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { stopVoicePlayback() }
                prepare()
                start()
            }
            isVoicePlaying.value = true
            errorMessage.value = null
        }.onFailure {
            stopVoicePlayback()
            errorMessage.value = "Unable to play this voice recording."
        }
    }

    fun stopVoicePlayback() {
        runCatching {
            voicePlayer?.stop()
            voicePlayer?.release()
        }
        voicePlayer = null
        isVoicePlaying.value = false
    }

    fun onReplyDraftChanged(value: String) {
        replyDraft.value = value
    }

    fun submitReply() {
        val trimmed = replyDraft.value.trim()
        if (trimmed.isEmpty() || capsuleId <= 0L) return
        viewModelScope.launch {
            timeCapsuleRepository.addReply(
                capsuleId = capsuleId,
                body = trimmed,
                createdAtEpochMs = timeProvider.nowEpochMs(),
            )
            replyDraft.value = ""
        }
    }

    fun deleteCapsule() {
        stopVoicePlayback()
        if (capsuleId <= 0L) return
        viewModelScope.launch {
            notificationScheduler.cancelForCapsule(capsuleId)
            timeCapsuleRepository.deleteCapsuleById(capsuleId)
            isDeleted.value = true
        }
    }

    fun dismissError() {
        errorMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        stopVoicePlayback()
    }
}
