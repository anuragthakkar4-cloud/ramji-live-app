package com.ramjilive.app

import com.ramjilive.app.data.StreamPhase
import com.ramjilive.app.streaming.StreamEvent
import com.ramjilive.app.streaming.StreamStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamStateMachineTest {

    @Test
    fun fullLifecycleTransitionsSucceed() {
        val sm = StreamStateMachine()
        assertEquals(StreamPhase.IDLE, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.RequestPrepare).accepted)
        assertEquals(StreamPhase.PREPARING, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.StartConnecting).accepted)
        assertEquals(StreamPhase.CONNECTING, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.Connected).accepted)
        assertEquals(StreamPhase.LIVE, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.TogglePrivacyPause).accepted)
        assertEquals(StreamPhase.PRIVACY_PAUSED, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.TogglePrivacyPause).accepted)
        assertEquals(StreamPhase.LIVE, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.ConnectionDropped(canRetry = true, reason = "timeout")).accepted)
        assertEquals(StreamPhase.RECONNECTING, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.Connected).accepted)
        assertEquals(StreamPhase.LIVE, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.RequestStop).accepted)
        assertEquals(StreamPhase.STOPPING, sm.currentPhase)

        assertTrue(sm.dispatch(StreamEvent.Stopped).accepted)
        assertEquals(StreamPhase.IDLE, sm.currentPhase)
    }

    @Test
    fun exhaustedRetriesMoveToError() {
        val sm = StreamStateMachine(StreamPhase.LIVE)
        sm.dispatch(StreamEvent.ConnectionDropped(canRetry = false, reason = "max retries"))
        assertEquals(StreamPhase.ERROR, sm.currentPhase)
    }
}
