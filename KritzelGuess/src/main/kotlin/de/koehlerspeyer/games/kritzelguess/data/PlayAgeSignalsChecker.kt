/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.app.Activity
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsException
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.model.AgeSignalsErrorCode
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import com.google.android.play.agesignals.model.SignificantChangeStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await

internal fun interface AgeChecker {
    suspend fun check(activity: Activity, requestSharing: Boolean): AgeCheckDecision
}

/** Requests only the age range and approval status. Install IDs and exact ages are never retained. */
internal class PlayAgeSignalsChecker(private val manager: AgeSignalsManager) : AgeChecker {
    @Suppress(
        "TooGenericExceptionCaught", // Play tasks may fail with non-SDK exceptions.
        "SuspendFunSwallowedCancellation", // ensureActive rethrows caller cancellation; a cancelled Play task retries.
    )
    override suspend fun check(activity: Activity, requestSharing: Boolean): AgeCheckDecision {
        var isSharingRequired: Boolean? = null
        return try {
            val features = manager.getApplicableAgeFeatures(ApplicableAgeFeaturesRequest.builder().build()).await()
            isSharingRequired = ApplicableAgeFeature.MANDATORY_SHARING in features.features()
            val current = manager.checkAgeSignals(AgeSignalsRequest.builder().build()).await()
            val decision = evaluate(result = current, isSharingRequired = isSharingRequired)
            when {
                decision != AgeCheckDecision.MANUAL_AGE && decision != AgeCheckDecision.VERIFY_WITH_PLAY -> decision
                !requestSharing && !isSharingRequired -> AgeCheckDecision.MANUAL_AGE
                else -> requestConsent(activity = activity, isSharingRequired = isSharingRequired)
            }
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
            AgeCheckDecision.RETRY
        } catch (error: Exception) {
            if (canUseManualAge(error = error, isSharingRequired = isSharingRequired)) {
                AgeCheckDecision.MANUAL_AGE
            } else AgeCheckDecision.RETRY
        }
    }

    private fun canUseManualAge(error: Exception, isSharingRequired: Boolean?): Boolean =
        when {
            error !is AgeSignalsException -> false
            isSharingRequired == true -> false
            error.errorCode == AgeSignalsErrorCode.APP_NOT_OWNED -> true
            else -> isSharingRequired == false && error.errorCode in unavailableErrors
        }

    private suspend fun requestConsent(activity: Activity, isSharingRequired: Boolean): AgeCheckDecision {
        val access =
            manager.requestAgeSignalsAccess(AgeSignalsAccessRequest.builder().setActivity(activity).build()).await()
        return when (access.ageSignalsStatus()) {
            AgeSignalsStatus.SHARED -> sharedDecision(isSharingRequired)
            AgeSignalsStatus.VERIFICATION_REQUIRED -> AgeCheckDecision.VERIFY_WITH_PLAY
            AgeSignalsStatus.NOT_SHARED ->
                if (isSharingRequired) AgeCheckDecision.VERIFY_WITH_PLAY else AgeCheckDecision.MANUAL_AGE
            else -> AgeCheckDecision.RETRY
        }
    }

    private suspend fun sharedDecision(isSharingRequired: Boolean): AgeCheckDecision {
        val decision =
            evaluate(
                result = manager.checkAgeSignals(AgeSignalsRequest.builder().build()).await(),
                isSharingRequired = isSharingRequired,
            )
        return if (decision == AgeCheckDecision.MANUAL_AGE) AgeCheckDecision.RETRY else decision
    }

    private fun evaluate(result: AgeSignalsResult, isSharingRequired: Boolean): AgeCheckDecision =
        decideAgeBand(
            lower = result.ageLower(),
            upper = result.ageUpper(),
            isApprovalBlocked =
                result.significantChangeStatus() in
                    setOf(
                        SignificantChangeStatus.PENDING,
                        SignificantChangeStatus.DECLINED,
                    ),
            isSharingRequired = isSharingRequired,
        )

    private companion object {
        val unavailableErrors =
            setOf(
                AgeSignalsErrorCode.API_NOT_AVAILABLE,
                AgeSignalsErrorCode.PLAY_STORE_NOT_FOUND,
                AgeSignalsErrorCode.PLAY_SERVICES_NOT_FOUND,
                AgeSignalsErrorCode.DEVICE_NOT_SUPPORTED,
            )
    }
}
