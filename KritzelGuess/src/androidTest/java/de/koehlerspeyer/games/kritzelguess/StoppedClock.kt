/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.ext.junit.rules.ActivityScenarioRule
import de.koehlerspeyer.games.kritzelguess.data.CampaignRepository
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignViewModel
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierFactory

/**
 * Restarts the app on a clock that stands still, for tests that are not about time. Waiting for Compose to settle can
 * use up a whole round on a slow device, and in the journey the robot's help then covers the tools. Without time
 * neither happens, and the robot does not guess.
 */
internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.stopTheClock() {
    val activity = activity
    val clock = MonotonicClock { 0 }
    val stopped = runOnIdle {
        val config = ViewModelProvider(activity)[GameViewModel::class.java].config
        // The app takes both models from the activity, so these replace the ones it has made at its start.
        activity.viewModelStore.clear()
        val game = GameViewModel(config, clock, ClassifierFactory(activity.assets)::create)
        val journey =
            CampaignViewModel(
                recognizer = game.recognizer,
                requireEngine = game::requireEngine,
                store = CampaignRepository(activity.applicationContext),
                clock = clock,
                config = config,
            )
        val factory = viewModelFactory {
            initializer { game }
            initializer { journey }
        }
        ViewModelProvider(activity, factory).run {
            this[CampaignViewModel::class.java]
            this[GameViewModel::class.java]
        }
    }
    activity.useTestAgeChecker(stopped)
}
