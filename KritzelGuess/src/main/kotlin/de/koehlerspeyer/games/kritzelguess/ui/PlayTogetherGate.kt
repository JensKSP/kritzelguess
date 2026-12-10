/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.app.Activity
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
import de.koehlerspeyer.games.kritzelguess.data.PLAY_TOGETHER_MINIMUM_AGE
import de.koehlerspeyer.games.kritzelguess.data.PlayAgeSignalsChecker
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccess
import de.koehlerspeyer.games.kritzelguess.data.PlayTogetherAccessRepository

internal enum class GatedFeature {
    PLAY_TOGETHER,
    SHARING,
}

internal enum class GateStep {
    CHECKING,
    AGE_INPUT,
    RULES,
    UNAVAILABLE,
    VERIFY_PLAY,
    PARENT_APPROVAL,
    RETRY,
}

@Stable internal data class FeatureGate(val isOffered: Boolean, val isPending: Boolean, val request: () -> Unit)

/** Tests inject decisions here; the production default always uses the real Google Play SDK. */
internal val LocalAgeChecker = staticCompositionLocalOf<AgeChecker?> { null }

/** Google age/parent signals take precedence; only an unavailable optional signal can use a manual answer. */
@Composable
internal fun rememberFeatureGate(feature: GatedFeature, onAllowed: () -> Unit): FeatureGate {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val repository = remember(context) { PlayTogetherAccessRepository(context) }
    val checker = rememberAgeChecker()
    var access by remember(repository) { mutableStateOf(repository.load()) }
    var step by rememberSaveable(feature, saver = gateStepSaver) { mutableStateOf<GateStep?>(null) }
    val open by rememberUpdatedState(onAllowed)
    val proceed = {
        step = if (feature == GatedFeature.PLAY_TOGETHER && !repository.isRulesAccepted()) GateStep.RULES else null
        if (step == null) open()
    }
    LaunchedEffect(step) {
        if (step == GateStep.CHECKING) {
            val decision =
                checkActivityAge(activity = activity, checker = checker, repository = repository, access = access)
            applyAgeDecision(
                decision = decision,
                repository = repository,
                access = access,
                onStep = { step = it },
                onAllowed = proceed,
            )
        }
    }
    FeatureGateDialogs(
        step = step,
        onDismiss = { step = null },
        onRetry = { step = GateStep.CHECKING },
        onAge = { age ->
            if (repository.isGoogleBlocked()) {
                step = GateStep.VERIFY_PLAY
            } else {
                val isAllowed = age >= PLAY_TOGETHER_MINIMUM_AGE
                repository.saveAgeCheck(isAllowed)
                access = repository.load()
                if (isAllowed) proceed() else step = GateStep.UNAVAILABLE
            }
        },
        onRules = {
            repository.acceptRules()
            proceed()
        },
    )
    // Keep an entry point for changed Google/parent approvals; a cached manual denial never permits another answer.
    return FeatureGate(isOffered = true, isPending = step != null) {
        access = repository.load()
        step = GateStep.CHECKING
    }
}

@Composable
private fun rememberAgeChecker(): AgeChecker {
    val context = LocalContext.current
    val provided = LocalAgeChecker.current
    return remember(context, provided) {
        provided ?: PlayAgeSignalsChecker(AgeSignalsManagerFactory.create(context.applicationContext))
    }
}

private suspend fun checkActivityAge(
    activity: Activity?,
    checker: AgeChecker,
    repository: PlayTogetherAccessRepository,
    access: PlayTogetherAccess,
): AgeCheckDecision =
    if (activity == null) {
        AgeCheckDecision.RETRY
    } else
        checker.check(
            activity,
            requestSharing = access == PlayTogetherAccess.UNCHECKED || repository.isGoogleBlocked(),
        )

private fun applyAgeDecision(
    decision: AgeCheckDecision,
    repository: PlayTogetherAccessRepository,
    access: PlayTogetherAccess,
    onStep: (GateStep) -> Unit,
    onAllowed: () -> Unit,
) {
    when (decision) {
        AgeCheckDecision.ALLOWED -> {
            repository.saveGoogleBlock(isBlocked = false)
            onAllowed()
        }
        AgeCheckDecision.MANUAL_AGE -> {
            when {
                repository.isGoogleBlocked() -> onStep(GateStep.VERIFY_PLAY)
                access == PlayTogetherAccess.ALLOWED -> onAllowed()
                access == PlayTogetherAccess.UNAVAILABLE -> onStep(GateStep.UNAVAILABLE)
                else -> onStep(GateStep.AGE_INPUT)
            }
        }
        AgeCheckDecision.UNDER_AGE -> {
            blockGoogleAccess(repository = repository, step = GateStep.UNAVAILABLE, onStep = onStep)
        }
        AgeCheckDecision.VERIFY_WITH_PLAY -> {
            blockGoogleAccess(repository = repository, step = GateStep.VERIFY_PLAY, onStep = onStep)
        }
        AgeCheckDecision.PARENT_APPROVAL -> {
            blockGoogleAccess(repository = repository, step = GateStep.PARENT_APPROVAL, onStep = onStep)
        }
        AgeCheckDecision.RETRY -> {
            onStep(GateStep.RETRY)
        }
    }
}

private fun blockGoogleAccess(repository: PlayTogetherAccessRepository, step: GateStep, onStep: (GateStep) -> Unit) {
    repository.saveGoogleBlock(isBlocked = true)
    onStep(step)
}

// A restored request needs a new tap, rather than relaunching Google's consent UI automatically.
private val gateStepSaver =
    Saver<MutableState<GateStep?>, String>(
        save = { it.value?.name.orEmpty() },
        restore = { saved ->
            mutableStateOf(
                when (saved) {
                    "" -> null
                    GateStep.CHECKING.name,
                    GateStep.AGE_INPUT.name,
                    GateStep.RULES.name -> GateStep.RETRY
                    else -> GateStep.entries.firstOrNull { it.name == saved } ?: GateStep.RETRY
                },
            )
        },
    )
