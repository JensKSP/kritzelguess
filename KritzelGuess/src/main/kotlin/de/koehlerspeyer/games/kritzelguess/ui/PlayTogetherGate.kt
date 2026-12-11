/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import de.koehlerspeyer.games.kritzelguess.data.AgeCheckDecision
import de.koehlerspeyer.games.kritzelguess.data.AgeChecker
import de.koehlerspeyer.games.kritzelguess.data.PlayAgeSignalsChecker
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository

internal enum class GatedFeature {
    PLAY_TOGETHER,
    SHARING,
}

internal enum class GateStep {
    CHECKING,
    RULES,
    VERIFY_PLAY,
    UNDERAGE,
    PARENT_APPROVAL,
    RETRY,
}

@Stable internal data class FeatureGate(val isOffered: Boolean, val isPending: Boolean, val request: () -> Unit)

/** Tests inject decisions here; the production default always uses the real Google Play SDK. */
internal val LocalAgeChecker = staticCompositionLocalOf<AgeChecker?> { null }

/** Google Play supplies age and approval status; nearby play also needs one-time rule acceptance. */
@Composable
internal fun rememberFeatureGate(feature: GatedFeature, onAllowed: () -> Unit): FeatureGate {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val repository = remember(context) { PlayTogetherAccessRepository(context) }
    val checker = rememberAgeChecker()
    var step by rememberSaveable(feature, saver = gateStepSaver) { mutableStateOf<GateStep?>(null) }
    val open by rememberUpdatedState(onAllowed)
    val request = { step = GateStep.CHECKING }
    val proceed = {
        step = if (feature == GatedFeature.PLAY_TOGETHER && !repository.isRulesAccepted()) GateStep.RULES else null
        if (step == null) open()
    }
    LaunchedEffect(step) {
        if (step == GateStep.CHECKING) {
            val decision =
                if (activity == null) {
                    AgeCheckDecision.RETRY
                } else {
                    checker.check(activity = activity, requestSharing = repository.isGoogleBlocked())
                }
            applyAgeDecision(
                decision = decision,
                feature = feature,
                repository = repository,
                onStep = { step = it },
                onAllowed = proceed,
            )
        }
    }
    FeatureGateDialogs(
        feature = feature,
        step = step,
        onDismiss = { step = null },
        onRetry = request,
        onRules = {
            repository.acceptRules()
            proceed()
        },
    )
    return FeatureGate(isOffered = true, isPending = step != null, request = request)
}

@Composable
private fun rememberAgeChecker(): AgeChecker {
    val context = LocalContext.current
    val provided = LocalAgeChecker.current
    return remember(context, provided) {
        provided ?: PlayAgeSignalsChecker(AgeSignalsManagerFactory.create(context.applicationContext))
    }
}

private fun applyAgeDecision(
    decision: AgeCheckDecision,
    feature: GatedFeature,
    repository: PlayTogetherAccessRepository,
    onStep: (GateStep) -> Unit,
    onAllowed: () -> Unit,
) {
    when (decision) {
        AgeCheckDecision.ALLOWED -> {
            repository.saveGoogleBlock(isBlocked = false)
            onAllowed()
        }
        AgeCheckDecision.BELOW_MULTIPLAYER_AGE -> {
            repository.saveGoogleBlock(isBlocked = false)
            if (feature == GatedFeature.PLAY_TOGETHER) onStep(GateStep.UNDERAGE) else onAllowed()
        }
        AgeCheckDecision.NO_SIGNAL -> {
            if (repository.isGoogleBlocked()) onStep(GateStep.VERIFY_PLAY) else onAllowed()
        }
        AgeCheckDecision.VERIFY_WITH_PLAY -> {
            repository.saveGoogleBlock(isBlocked = true)
            onStep(GateStep.VERIFY_PLAY)
        }
        AgeCheckDecision.PARENT_APPROVAL -> {
            repository.saveGoogleBlock(isBlocked = true)
            onStep(GateStep.PARENT_APPROVAL)
        }
        AgeCheckDecision.RETRY -> {
            onStep(GateStep.RETRY)
        }
    }
}

// A restored request needs a new tap; pending rules recheck Google before continuing.
private val gateStepSaver =
    Saver<MutableState<GateStep?>, String>(
        save = { it.value?.name.orEmpty() },
        restore = { saved ->
            mutableStateOf(
                when (saved) {
                    "" -> null
                    GateStep.CHECKING.name,
                    GateStep.RULES.name -> GateStep.RETRY
                    else -> GateStep.entries.firstOrNull { it.name == saved } ?: GateStep.RETRY
                },
            )
        },
    )
