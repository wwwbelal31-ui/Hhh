package com.example.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ListeningMode {
    IDLE,
    WAKE_STANDBY,
    ACTIVE_LISTENING,
    PROCESSING,
    SPEAKING
}

data class VoiceUiSnapshot(
    val isServiceRunning: Boolean = false,
    val listeningMode: ListeningMode = ListeningMode.IDLE,
    val partialTranscript: String = "",
    val lastHeardText: String = "",
    val awaitingFollowUpCommand: Boolean = false,
    val rmsLevel: Float = 0f,
    val streamingAiReply: String = "",
    val lastStatusReply: String = "",
    val lastErrorMessage: String? = null,
    val pendingPermissions: List<String> = emptyList()
)

object ZakiVoiceBus {
    private val _state = MutableStateFlow(VoiceUiSnapshot())
    val state: StateFlow<VoiceUiSnapshot> = _state.asStateFlow()

    fun update(transform: (VoiceUiSnapshot) -> VoiceUiSnapshot) {
        _state.value = transform(_state.value)
    }

    fun clearPendingPermissions() {
        _state.value = _state.value.copy(pendingPermissions = emptyList())
    }

    fun clearError() {
        _state.value = _state.value.copy(lastErrorMessage = null)
    }
}
