package com.frogobox.sample

import com.frogobox.urlads.model.UrlAdErrorCode
import org.junit.Assert.assertEquals
import org.junit.Test

class OneTapPlaygroundFlowTest {

    @Test
    fun decideOneTapAction_coldIdleWithUsableHost_requestsLoadAndAutoShow() {
        val decision = decideOneTapAction(
            status = PlaygroundStatus.IDLE,
            isAdReady = false,
            isHostActivityUsable = true
        )
        assertEquals(OneTapDecision.LOAD_AND_SHOW, decision)
    }

    @Test
    fun decideOneTapAction_warmReadyWithUsableHost_showsImmediatelyWithoutReload() {
        val decision = decideOneTapAction(
            status = PlaygroundStatus.READY,
            isAdReady = true,
            isHostActivityUsable = true
        )
        assertEquals(OneTapDecision.SHOW_READY, decision)
    }

    @Test
    fun decideOneTapAction_whileLoading_blocksReEntryRegardlessOfReadyOrHost() {
        assertEquals(
            OneTapDecision.BLOCKED_LOADING,
            decideOneTapAction(
                status = PlaygroundStatus.LOADING,
                isAdReady = false,
                isHostActivityUsable = true
            )
        )
        assertEquals(
            OneTapDecision.BLOCKED_LOADING,
            decideOneTapAction(
                status = PlaygroundStatus.LOADING,
                isAdReady = true,
                isHostActivityUsable = false
            )
        )
    }

    @Test
    fun decideOneTapAction_unusableHostActivity_failsFastWithoutLoading() {
        assertEquals(
            OneTapDecision.HOST_UNAVAILABLE,
            decideOneTapAction(
                status = PlaygroundStatus.IDLE,
                isAdReady = false,
                isHostActivityUsable = false
            )
        )
        assertEquals(
            OneTapDecision.HOST_UNAVAILABLE,
            decideOneTapAction(
                status = PlaygroundStatus.READY,
                isAdReady = true,
                isHostActivityUsable = false
            )
        )
    }

    @Test
    fun decideOneTapAction_errorOrCappedRetry_allowsFreshLoadAndShow() {
        assertEquals(
            OneTapDecision.LOAD_AND_SHOW,
            decideOneTapAction(
                status = PlaygroundStatus.ERROR,
                isAdReady = false,
                isHostActivityUsable = true
            )
        )
        assertEquals(
            OneTapDecision.LOAD_AND_SHOW,
            decideOneTapAction(
                status = PlaygroundStatus.CAPPED,
                isAdReady = false,
                isHostActivityUsable = true
            )
        )
    }

    @Test
    fun resolvePostFailureStatus_mapsFrequencyCappedToCappedAndOthersToError() {
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolvePostFailureStatus(UrlAdErrorCode.FREQUENCY_CAPPED)
        )
        assertEquals(
            PlaygroundStatus.ERROR,
            resolvePostFailureStatus(UrlAdErrorCode.EMPTY_OR_INVALID_SOURCES)
        )
        assertEquals(
            PlaygroundStatus.ERROR,
            resolvePostFailureStatus(UrlAdErrorCode.NETWORK_UNAVAILABLE)
        )
        assertEquals(
            PlaygroundStatus.ERROR,
            resolvePostFailureStatus(UrlAdErrorCode.INVALID_ACTIVITY_STATE)
        )
        assertEquals(
            PlaygroundStatus.ERROR,
            resolvePostFailureStatus(UrlAdErrorCode.ALL_FALLBACKS_FAILED)
        )
    }

    @Test
    fun resolvePostDismissStatus_respectsRemainingCooldown() {
        assertEquals(PlaygroundStatus.CAPPED, resolvePostDismissStatus(remainingCooldownMillis = 5000L))
        assertEquals(PlaygroundStatus.IDLE, resolvePostDismissStatus(remainingCooldownMillis = 0L))
    }

    @Test
    fun resolvePostConfigStatus_preservesReadyAndLoadingAndReflectsCooldown() {
        assertEquals(
            PlaygroundStatus.LOADING,
            resolvePostConfigStatus(
                currentStatus = PlaygroundStatus.LOADING,
                isAdReady = false,
                remainingCooldownMillis = 0L
            )
        )
        assertEquals(
            PlaygroundStatus.READY,
            resolvePostConfigStatus(
                currentStatus = PlaygroundStatus.READY,
                isAdReady = true,
                remainingCooldownMillis = 0L
            )
        )
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolvePostConfigStatus(
                currentStatus = PlaygroundStatus.IDLE,
                isAdReady = false,
                remainingCooldownMillis = 12000L
            )
        )
        assertEquals(
            PlaygroundStatus.IDLE,
            resolvePostConfigStatus(
                currentStatus = PlaygroundStatus.ERROR,
                isAdReady = false,
                remainingCooldownMillis = 0L
            )
        )
    }

    @Test
    fun resolveTickerStatus_cappedAtSessionImpressionLimit_staysCappedWhenCooldownZero() {
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.CAPPED,
                isAdReady = false,
                remainingCooldownMillis = 0L,
                impressionsInSession = 5,
                maxImpressionsPerSession = 5
            )
        )
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.CAPPED,
                isAdReady = false,
                remainingCooldownMillis = 0L,
                impressionsInSession = 7,
                maxImpressionsPerSession = 5
            )
        )
    }

    @Test
    fun resolveTickerStatus_cappedByCooldownOnly_transitionsToIdleWhenCooldownExpires() {
        assertEquals(
            PlaygroundStatus.IDLE,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.CAPPED,
                isAdReady = false,
                remainingCooldownMillis = 0L,
                impressionsInSession = 2,
                maxImpressionsPerSession = 5
            )
        )
        assertEquals(
            PlaygroundStatus.IDLE,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.CAPPED,
                isAdReady = false,
                remainingCooldownMillis = 0L,
                impressionsInSession = 10,
                maxImpressionsPerSession = null
            )
        )
    }

    @Test
    fun resolveTickerStatus_cooldownRemainingOrReadyAd_staysCapped() {
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.CAPPED,
                isAdReady = false,
                remainingCooldownMillis = 2500L,
                impressionsInSession = 1,
                maxImpressionsPerSession = 5
            )
        )
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.CAPPED,
                isAdReady = true,
                remainingCooldownMillis = 0L,
                impressionsInSession = 1,
                maxImpressionsPerSession = 5
            )
        )
    }

    @Test
    fun resolveTickerStatus_idleTransitionsToCappedOnCooldownOrImpressionCap() {
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.IDLE,
                isAdReady = false,
                remainingCooldownMillis = 1000L,
                impressionsInSession = 1,
                maxImpressionsPerSession = 5
            )
        )
        assertEquals(
            PlaygroundStatus.CAPPED,
            resolveTickerStatus(
                currentStatus = PlaygroundStatus.IDLE,
                isAdReady = false,
                remainingCooldownMillis = 0L,
                impressionsInSession = 5,
                maxImpressionsPerSession = 5
            )
        )
    }

    @Test
    fun resolveTickerStatus_preservesLoadingReadyAndErrorStates() {
        for (state in listOf(PlaygroundStatus.LOADING, PlaygroundStatus.READY, PlaygroundStatus.ERROR)) {
            assertEquals(
                state,
                resolveTickerStatus(
                    currentStatus = state,
                    isAdReady = state == PlaygroundStatus.READY,
                    remainingCooldownMillis = 0L,
                    impressionsInSession = 5,
                    maxImpressionsPerSession = 5
                )
            )
        }
    }
}
