package com.example.calls

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LiveCallStatus {
    IDLE,
    RINGING,
    ACTIVE
}

data class CallMonitorSnapshot(
    val status: LiveCallStatus = LiveCallStatus.IDLE,
    val incomingNumber: String? = null,
    val callerDisplayName: String? = null,
    val lastCallerNumber: String? = null,
    val lastCallerName: String? = null,
    val lastCallTimestamp: Long = 0L
)

object CallMonitorState {
    private val _snapshot = MutableStateFlow(CallMonitorSnapshot())
    val snapshot: StateFlow<CallMonitorSnapshot> = _snapshot.asStateFlow()

    private val _incomingRingAnnouncements = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val incomingRingAnnouncements: SharedFlow<String> = _incomingRingAnnouncements.asSharedFlow()

    fun onRinging(number: String?, displayName: String?) {
        val current = _snapshot.value
        val resolvedName = displayName ?: current.callerDisplayName
        val resolvedNumber = number ?: current.incomingNumber
        _snapshot.value = current.copy(
            status = LiveCallStatus.RINGING,
            incomingNumber = resolvedNumber,
            callerDisplayName = resolvedName,
            lastCallerNumber = resolvedNumber ?: current.lastCallerNumber,
            lastCallerName = resolvedName ?: current.lastCallerName,
            lastCallTimestamp = System.currentTimeMillis()
        )
    }

    fun onActive() {
        val current = _snapshot.value
        _snapshot.value = current.copy(status = LiveCallStatus.ACTIVE)
    }

    fun onIdle() {
        val current = _snapshot.value
        _snapshot.value = current.copy(
            status = LiveCallStatus.IDLE,
            incomingNumber = null,
            callerDisplayName = null
        )
    }

    fun emitRingAnnouncement(spokenMessage: String) {
        _incomingRingAnnouncements.tryEmit(spokenMessage)
    }
}
