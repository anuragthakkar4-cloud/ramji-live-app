package com.ramjilive.app.streaming

import com.ramjilive.app.data.StreamPhase

sealed interface StreamEvent {
    data object RequestPrepare : StreamEvent
    data object StartConnecting : StreamEvent
    data object Connected : StreamEvent
    data object TogglePrivacyPause : StreamEvent
    data class ConnectionDropped(val canRetry: Boolean, val reason: String) : StreamEvent
    data object RequestStop : StreamEvent
    data object Stopped : StreamEvent
    data class FatalError(val reason: String) : StreamEvent
    data object Reset : StreamEvent
}

data class StateTransition(
    val previous: StreamPhase,
    val next: StreamPhase,
    val accepted: Boolean,
    val note: String = ""
)

class StreamStateMachine(initialPhase: StreamPhase = StreamPhase.IDLE) {

    var currentPhase: StreamPhase = initialPhase
        private set

    fun dispatch(event: StreamEvent): StateTransition {
        val prev = currentPhase
        val next = when (event) {
            StreamEvent.RequestPrepare -> when (prev) {
                StreamPhase.IDLE, StreamPhase.ERROR -> StreamPhase.PREPARING
                else -> prev
            }
            StreamEvent.StartConnecting -> when (prev) {
                StreamPhase.PREPARING, StreamPhase.RECONNECTING -> StreamPhase.CONNECTING
                else -> prev
            }
            StreamEvent.Connected -> when (prev) {
                StreamPhase.CONNECTING, StreamPhase.RECONNECTING -> StreamPhase.LIVE
                else -> prev
            }
            StreamEvent.TogglePrivacyPause -> when (prev) {
                StreamPhase.LIVE -> StreamPhase.PRIVACY_PAUSED
                StreamPhase.PRIVACY_PAUSED -> StreamPhase.LIVE
                else -> prev
            }
            is StreamEvent.ConnectionDropped -> when (prev) {
                StreamPhase.LIVE, StreamPhase.PRIVACY_PAUSED, StreamPhase.CONNECTING, StreamPhase.RECONNECTING -> {
                    if (event.canRetry) StreamPhase.RECONNECTING else StreamPhase.ERROR
                }
                else -> prev
            }
            StreamEvent.RequestStop -> when (prev) {
                StreamPhase.IDLE -> StreamPhase.IDLE
                else -> StreamPhase.STOPPING
            }
            StreamEvent.Stopped -> StreamPhase.IDLE
            is StreamEvent.FatalError -> StreamPhase.ERROR
            StreamEvent.Reset -> StreamPhase.IDLE
        }

        val accepted = next != prev || event is StreamEvent.Stopped || event is StreamEvent.Reset
        currentPhase = next
        val note = when (event) {
            is StreamEvent.ConnectionDropped -> event.reason
            is StreamEvent.FatalError -> event.reason
            else -> ""
        }
        return StateTransition(previous = prev, next = next, accepted = accepted, note = note)
    }
}
