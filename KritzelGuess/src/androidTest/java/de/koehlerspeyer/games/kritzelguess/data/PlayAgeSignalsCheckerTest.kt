/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.android.play.agesignals.AgeSignalsAccessResult
import com.google.android.play.agesignals.AgeSignalsException
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesResult
import com.google.android.play.agesignals.model.AgeRangeSource
import com.google.android.play.agesignals.model.AgeSignalsErrorCode
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import com.google.android.play.agesignals.model.SignificantChangeStatus
import com.google.android.play.agesignals.testing.FakeAgeSignalsManager
import de.koehlerspeyer.games.kritzelguess.MainActivity
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

class PlayAgeSignalsCheckerTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val unavailableErrors =
        listOf(
            AgeSignalsErrorCode.API_NOT_AVAILABLE,
            AgeSignalsErrorCode.PLAY_STORE_NOT_FOUND,
            AgeSignalsErrorCode.PLAY_SERVICES_NOT_FOUND,
            AgeSignalsErrorCode.DEVICE_NOT_SUPPORTED,
        )

    @Test
    fun sharedAdultBandIsAllowed() {
        val manager = manager()
        manager.setNextAgeSignalsResult(
            AgeSignalsResult.builder().setAgeLower(18).setAgeRangeSource(AgeRangeSource.TIER_A).build(),
        )
        assertEquals(AgeCheckDecision.ALLOWED, check(manager))
    }

    @Test
    fun childBandAboveSixIsAllowed() {
        val manager = manager()
        manager.setNextAgeSignalsResult(
            AgeSignalsResult.builder().setAgeLower(13).setAgeUpper(15).setAgeRangeSource(AgeRangeSource.TIER_B).build(),
        )
        assertEquals(AgeCheckDecision.ALLOWED, check(manager))
    }

    @Test
    fun confirmedUnderSixIsReported() {
        val manager = manager()
        manager.setNextAgeSignalsResult(
            AgeSignalsResult.builder().setAgeLower(0).setAgeUpper(5).setAgeRangeSource(AgeRangeSource.TIER_B).build(),
        )
        assertEquals(AgeCheckDecision.BELOW_MULTIPLAYER_AGE, check(manager))
    }

    @Test
    fun parentApprovalOverridesAdult() {
        listOf(SignificantChangeStatus.PENDING, SignificantChangeStatus.DECLINED).forEach { status ->
            val manager = manager()
            manager.setNextAgeSignalsResult(
                AgeSignalsResult.builder()
                    .setAgeLower(18)
                    .setAgeRangeSource(AgeRangeSource.TIER_B)
                    .setSignificantChangeStatus(status)
                    .build(),
            )
            assertEquals(AgeCheckDecision.PARENT_APPROVAL, check(manager))
        }
    }

    @Test
    fun mandatorySharingCannotFallback() {
        val manager = manager(isRequired = true)
        listOf(AgeSignalsStatus.VERIFICATION_REQUIRED, AgeSignalsStatus.NOT_SHARED).forEach { status ->
            manager.setNextAgeSignalsAccessResult(AgeSignalsAccessResult.builder().setAgeSignalsStatus(status).build())
            assertEquals(AgeCheckDecision.VERIFY_WITH_PLAY, check(manager))
        }
        manager.setNextAgeSignalsException(AgeSignalsException(AgeSignalsErrorCode.API_NOT_AVAILABLE))
        assertEquals(AgeCheckDecision.RETRY, check(manager))
    }

    @Test
    fun optionalUnsharedAgeCanFallback() {
        assertEquals(AgeCheckDecision.NO_SIGNAL, check(manager()))
    }

    @Test
    fun unownedInstallationCanFallback() {
        val manager = manager()
        manager.setNextApplicableAgeFeaturesException(AgeSignalsException(AgeSignalsErrorCode.APP_NOT_OWNED))
        assertEquals(AgeCheckDecision.NO_SIGNAL, check(manager))
    }

    @Test
    fun networkErrorCannotBypassCheck() {
        val manager = manager()
        manager.setNextApplicableAgeFeaturesException(AgeSignalsException(AgeSignalsErrorCode.NETWORK_ERROR))
        assertEquals(AgeCheckDecision.RETRY, check(manager))
    }

    @Test
    fun malformedSharedSignalRetries() {
        val incomplete = manager()
        incomplete.setNextAgeSignalsResult(AgeSignalsResult.builder().setAgeUpper(15).build())
        assertEquals(AgeCheckDecision.RETRY, check(incomplete))
        val missing = manager()
        missing.setNextAgeSignalsAccessResult(
            AgeSignalsAccessResult.builder().setAgeSignalsStatus(AgeSignalsStatus.SHARED).build(),
        )
        assertEquals(AgeCheckDecision.RETRY, check(missing))
    }

    @Test
    fun unknownRequirementRetries() {
        unavailableErrors.forEach { code ->
            val manager = manager()
            manager.setNextApplicableAgeFeaturesException(AgeSignalsException(code))
            assertEquals(AgeCheckDecision.RETRY, check(manager))
        }
    }

    @Test
    fun knownOptionalErrorCanFallback() {
        unavailableErrors.forEach { code ->
            val manager = manager()
            manager.setNextAgeSignalsException(AgeSignalsException(code))
            assertEquals(AgeCheckDecision.NO_SIGNAL, check(manager))
        }
    }

    @Test
    fun unexpectedTaskFailureRetries() {
        val manager =
            object : AgeSignalsManager by manager() {
                override fun getApplicableAgeFeatures(request: ApplicableAgeFeaturesRequest) =
                    Tasks.forException<ApplicableAgeFeaturesResult>(IllegalStateException("Activity closed"))
            }
        assertEquals(AgeCheckDecision.RETRY, check(manager))
    }

    @Test
    fun cancelledTaskOffersRetry() {
        val manager =
            object : AgeSignalsManager by manager() {
                override fun getApplicableAgeFeatures(request: ApplicableAgeFeaturesRequest) =
                    Tasks.forCanceled<ApplicableAgeFeaturesResult>()
            }
        assertEquals(AgeCheckDecision.RETRY, check(manager))
    }

    @Test
    fun cachedManualSkipsConsent() {
        val manager = manager()
        manager.setNextRequestAgeSignalsAccessException(AgeSignalsException(AgeSignalsErrorCode.NETWORK_ERROR))
        assertEquals(AgeCheckDecision.NO_SIGNAL, check(manager = manager, requestSharing = false))
        assertEquals(AgeCheckDecision.RETRY, check(manager))
    }

    @Test
    fun mandatoryConsentStillRequired() {
        assertEquals(
            AgeCheckDecision.VERIFY_WITH_PLAY,
            check(manager = manager(isRequired = true), requestSharing = false),
        )
    }

    @Test
    @Suppress("CoroutineLaunchedInTestWithoutRunTest") // Real Play tasks are not controlled by virtual time.
    fun cancelledCallerStaysCancelled() = runBlocking {
        val pending = TaskCompletionSource<ApplicableAgeFeaturesResult>()
        val manager =
            object : AgeSignalsManager by manager() {
                override fun getApplicableAgeFeatures(request: ApplicableAgeFeaturesRequest) = pending.task
            }
        val checking =
            launch(start = CoroutineStart.UNDISPATCHED) {
                PlayAgeSignalsChecker(manager).check(activity = compose.activity, requestSharing = true)
                fail("A cancelled caller must not receive an age decision")
            }
        checking.cancelAndJoin()
        assertTrue(checking.isCancelled)
    }

    private fun manager(isRequired: Boolean = false): FakeAgeSignalsManager =
        FakeAgeSignalsManager().apply {
            setNextApplicableAgeFeaturesResult(
                ApplicableAgeFeaturesResult.builder()
                    .setFeatures(if (isRequired) setOf(ApplicableAgeFeature.MANDATORY_SHARING) else emptySet())
                    .build(),
            )
            setNextAgeSignalsResult(AgeSignalsResult.builder().build())
            setNextAgeSignalsAccessResult(
                AgeSignalsAccessResult.builder().setAgeSignalsStatus(AgeSignalsStatus.NOT_SHARED).build(),
            )
        }

    private fun check(manager: AgeSignalsManager, requestSharing: Boolean = true): AgeCheckDecision = runBlocking {
        PlayAgeSignalsChecker(manager).check(activity = compose.activity, requestSharing = requestSharing)
    }
}
