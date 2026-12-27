package com.interconn.moto.session

import com.interconn.moto.session.SessionEffect.BringUpLink
import com.interconn.moto.session.SessionEffect.CancelTimer
import com.interconn.moto.session.SessionEffect.IceRestart
import com.interconn.moto.session.SessionEffect.Negotiate
import com.interconn.moto.session.SessionEffect.OpenSignaling
import com.interconn.moto.session.SessionEffect.PlayLostTone
import com.interconn.moto.session.SessionEffect.PlayRecoveredTone
import com.interconn.moto.session.SessionEffect.ReleaseAll
import com.interconn.moto.session.SessionEffect.ResetTransport
import com.interconn.moto.session.SessionEffect.ScheduleTimer
import com.interconn.moto.session.SessionEvent.IceConnected
import com.interconn.moto.session.SessionEvent.IceDisconnected
import com.interconn.moto.session.SessionEvent.IceFailed
import com.interconn.moto.session.SessionEvent.LinkAttemptFailed
import com.interconn.moto.session.SessionEvent.LinkLost
import com.interconn.moto.session.SessionEvent.LinkUp
import com.interconn.moto.session.SessionEvent.SignalingLost
import com.interconn.moto.session.SessionEvent.SignalingReady
import com.interconn.moto.session.SessionEvent.Start
import com.interconn.moto.session.SessionEvent.Stop
import com.interconn.moto.session.SessionEvent.TimerElapsed
import com.interconn.moto.session.SessionStateMachine.ATTEMPT_TIMEOUT_MS
import com.interconn.moto.session.SessionStateMachine.ICE_GRACE_MS
import com.interconn.moto.session.SessionStateMachine.ICE_RESTART_TIMEOUT_MS
import com.interconn.moto.session.SessionStateMachine.INITIAL_CONNECT_LIMIT_MS
import com.interconn.moto.session.SessionStateMachine.RECOVERY_LIMIT_MS
import com.interconn.moto.session.SessionStateMachine.backoffMs
import com.interconn.moto.session.SessionStateMachine.reduce
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStateMachineTest {

    private val t0 = 1_000_000L

    /** Lleva la máquina a Connected por el camino normal. */
    private fun connected(): SessionState {
        var s: SessionState = SessionState.Idle
        listOf(Start, LinkUp, SignalingReady, IceConnected).forEach { s = reduce(s, it, t0).state }
        assertEquals(SessionState.Connected, s)
        return s
    }

    // ---------------------------------------------------------------- arranque

    @Test
    fun happyPath() {
        val start = reduce(SessionState.Idle, Start, t0)
        assertEquals(SessionState.Linking, start.state)
        assertEquals(listOf(BringUpLink, ScheduleTimer(ATTEMPT_TIMEOUT_MS)), start.effects)

        val up = reduce(start.state, LinkUp, t0)
        assertEquals(SessionState.Signaling, up.state)
        assertEquals(listOf(CancelTimer, OpenSignaling), up.effects)

        val ready = reduce(up.state, SignalingReady, t0)
        assertEquals(SessionState.Signaling, ready.state)
        assertEquals(listOf(Negotiate, ScheduleTimer(ATTEMPT_TIMEOUT_MS)), ready.effects)

        val ice = reduce(ready.state, IceConnected, t0)
        assertEquals(SessionState.Connected, ice.state)
        assertEquals(listOf(CancelTimer), ice.effects)
    }

    @Test
    fun linkingTimeoutStartsRebuildWithoutTone() {
        val t = reduce(SessionState.Linking, TimerElapsed, t0)
        assertEquals(SessionState.Recovering(1, t0, wasConnected = false), t.state)
        assertEquals(listOf(ResetTransport, BringUpLink, ScheduleTimer(ATTEMPT_TIMEOUT_MS)), t.effects)
    }

    @Test
    fun knownFailureWhileLinkingRetriesSoon() {
        val t = reduce(SessionState.Linking, LinkAttemptFailed, t0)
        assertEquals(SessionState.Recovering(1, t0, wasConnected = false), t.state)
        assertEquals(listOf(ResetTransport, ScheduleTimer(backoffMs(1))), t.effects)
    }

    @Test
    fun signalingFailuresBeforeConnectingRebuildWithoutTone() {
        listOf(LinkLost, SignalingLost, IceFailed, TimerElapsed).forEach { e ->
            val t = reduce(SessionState.Signaling, e, t0)
            assertEquals("$e", SessionState.Recovering(1, t0, wasConnected = false), t.state)
            assertFalse("$e", PlayLostTone in t.effects)
        }
    }

    @Test
    fun stopFromAnyStateReleasesEverything() {
        val states = listOf(
            SessionState.Idle, SessionState.Linking, SessionState.Signaling, SessionState.Connected,
            SessionState.Recovering(2, t0, true), SessionState.Failed,
        )
        states.forEach {
            val t = reduce(it, Stop, t0)
            assertEquals(SessionState.Idle, t.state)
            assertEquals(listOf(CancelTimer, ReleaseAll), t.effects)
        }
    }

    @Test
    fun manualRetryFromFailedStartsOver() {
        val t = reduce(SessionState.Failed, Start, t0)
        assertEquals(SessionState.Linking, t.state)
        assertTrue(BringUpLink in t.effects)
    }

    // ---------------------------------------------------------------- en marcha

    @Test
    fun iceDisconnectedGivesGracePeriodThenIceRestart() {
        val lost = reduce(connected(), IceDisconnected, t0)
        assertEquals(SessionState.Recovering(0, t0, wasConnected = true), lost.state)
        assertEquals(listOf(PlayLostTone, ScheduleTimer(ICE_GRACE_MS)), lost.effects)

        val restart = reduce(lost.state, TimerElapsed, t0 + ICE_GRACE_MS)
        assertEquals(SessionState.Recovering(1, t0, wasConnected = true), restart.state)
        assertEquals(listOf(IceRestart, ScheduleTimer(ICE_RESTART_TIMEOUT_MS)), restart.effects)
    }

    @Test
    fun iceRecoveringOnItsOwnPlaysRecoveredTone() {
        val lost = reduce(connected(), IceDisconnected, t0).state
        val back = reduce(lost, IceConnected, t0 + 1_000)
        assertEquals(SessionState.Connected, back.state)
        assertEquals(listOf(CancelTimer, PlayRecoveredTone), back.effects)
    }

    @Test
    fun hardFailuresWhileConnectedRebuildWithTone() {
        listOf(LinkLost, SignalingLost, IceFailed).forEach { e ->
            val t = reduce(connected(), e, t0)
            assertEquals("$e", SessionState.Recovering(1, t0, wasConnected = true), t.state)
            assertEquals(
                "$e",
                listOf(PlayLostTone, ResetTransport, BringUpLink, ScheduleTimer(ATTEMPT_TIMEOUT_MS)),
                t.effects,
            )
        }
    }

    @Test
    fun linkLossDuringGraceRebuildsImmediately() {
        val grace = reduce(connected(), IceDisconnected, t0).state
        val t = reduce(grace, LinkLost, t0 + 500)
        assertEquals(SessionState.Recovering(1, t0, wasConnected = true), t.state)
        assertEquals(listOf(ResetTransport, BringUpLink, ScheduleTimer(ATTEMPT_TIMEOUT_MS)), t.effects)
    }

    @Test
    fun guestReconnectingWhileConnectedRenegotiates() {
        val t = reduce(connected(), SignalingReady, t0)
        assertEquals(SessionState.Connected, t.state)
        assertEquals(listOf(Negotiate), t.effects)
    }

    // ---------------------------------------------------------------- recuperación

    @Test
    fun rebuildProgressesThroughLinkSignalingAndIce() {
        var s = reduce(connected(), LinkLost, t0).state
        val up = reduce(s, LinkUp, t0 + 2_000)
        assertEquals(listOf(OpenSignaling), up.effects)
        s = up.state
        val ready = reduce(s, SignalingReady, t0 + 2_500)
        assertEquals(listOf(Negotiate, ScheduleTimer(ATTEMPT_TIMEOUT_MS)), ready.effects)
        val back = reduce(ready.state, IceConnected, t0 + 3_000)
        assertEquals(SessionState.Connected, back.state)
        assertEquals(listOf(CancelTimer, PlayRecoveredTone), back.effects)
    }

    @Test
    fun attemptTimeoutRetriesFullRebuild() {
        val s = SessionState.Recovering(1, t0, wasConnected = true)
        val t = reduce(s, TimerElapsed, t0 + ATTEMPT_TIMEOUT_MS)
        assertEquals(SessionState.Recovering(2, t0, wasConnected = true), t.state)
        assertEquals(listOf(ResetTransport, BringUpLink, ScheduleTimer(ATTEMPT_TIMEOUT_MS)), t.effects)
    }

    @Test
    fun knownLinkFailuresUseBackoff() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 4_000L, 4_000L), (1..5).map { backoffMs(it) })
        (1..5).forEach { attempt ->
            val t = reduce(SessionState.Recovering(attempt, t0, true), LinkAttemptFailed, t0)
            assertEquals(listOf(ScheduleTimer(backoffMs(attempt))), t.effects)
            assertEquals(SessionState.Recovering(attempt, t0, true), t.state)
        }
    }

    /** Spec link-recovery, "Corte breve": tras volver el enlace, la voz vuelve en menos de 10 s. */
    @Test
    fun retryAfterLinkReturnsIsWithinTenSeconds() {
        val worstWait = (1..50).maxOf { backoffMs(it) }
        assertTrue(worstWait <= 10_000L)
    }

    @Test
    fun secondaryFailuresDuringRebuildAreLeftToTheTimer() {
        val s = SessionState.Recovering(2, t0, wasConnected = true)
        listOf(LinkLost, SignalingLost, IceFailed, IceDisconnected).forEach {
            assertEquals(Transition(s), reduce(s, it, t0 + 1_000))
        }
    }

    /** Spec link-recovery, "Corte prolongado": se rinde a los 2 minutos. */
    @Test
    fun givesUpAfterTwoMinutesWhenWasConnected() {
        val s = SessionState.Recovering(5, t0, wasConnected = true)
        val before = reduce(s, TimerElapsed, t0 + RECOVERY_LIMIT_MS - 1)
        assertTrue(before.state is SessionState.Recovering)
        val after = reduce(s, TimerElapsed, t0 + RECOVERY_LIMIT_MS)
        assertEquals(SessionState.Failed, after.state)
        assertEquals(listOf(ResetTransport, SessionEffect.NotifyFailed(wasConnected = true)), after.effects)
    }

    @Test
    fun givesUpSoonerIfItNeverConnected() {
        val s = SessionState.Recovering(2, t0, wasConnected = false)
        val after = reduce(s, TimerElapsed, t0 + INITIAL_CONNECT_LIMIT_MS)
        assertEquals(SessionState.Failed, after.state)
        assertEquals(listOf(ResetTransport, SessionEffect.NotifyFailed(wasConnected = false)), after.effects)
    }

    @Test
    fun recoveringWithoutPriorConnectionPlaysNoRecoveredTone() {
        val t = reduce(SessionState.Recovering(1, t0, wasConnected = false), IceConnected, t0)
        assertEquals(listOf(CancelTimer), t.effects)
    }

    @Test
    fun failedIgnoresEverythingButStartAndStop() {
        listOf(LinkUp, LinkLost, SignalingReady, IceConnected, TimerElapsed, LinkAttemptFailed).forEach {
            assertEquals(Transition(SessionState.Failed), reduce(SessionState.Failed, it, t0))
        }
    }

    @Test
    fun hostWaitsWithoutLimitIfTheLinkComesUpAfterAFailure() {
        val retrying = SessionState.Recovering(attempt = 2, sinceMs = 0, wasConnected = false)
        val up = SessionStateMachine.reduce(retrying, SessionEvent.LinkUp, 20_000)
        assertEquals(listOf(SessionEffect.OpenSignaling), up.effects)
        val waiting = SessionStateMachine.reduce(up.state, SessionEvent.WaitingForPeer, 20_000)
        assertEquals(Transition(SessionState.Signaling, listOf(SessionEffect.CancelTimer)), waiting)
    }

    @Test
    fun hostKeepsTheRecoveryLimitOnceConnected() {
        val moving = SessionState.Recovering(attempt = 2, sinceMs = 0, wasConnected = true)
        assertEquals(Transition(moving), SessionStateMachine.reduce(moving, SessionEvent.WaitingForPeer, 20_000))
        assertEquals(
            Transition(SessionState.Signaling),
            SessionStateMachine.reduce(SessionState.Signaling, SessionEvent.WaitingForPeer, 0),
        )
    }
}
