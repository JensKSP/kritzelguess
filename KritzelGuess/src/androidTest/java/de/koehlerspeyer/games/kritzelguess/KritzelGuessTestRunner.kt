/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.test.runner.AndroidJUnitRunner
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.ui.BadgeCeremonies
import de.koehlerspeyer.games.kritzelguess.ui.FakePromptSpeaker

/**
 * Marks the profile as set up before the app starts, so tests open on Home rather than on the first-start page. A blank
 * name still plays as "Player 1". [ProfileSetupTest] clears the mark to test the page itself. Badge ceremonies stay
 * off, so a badge that one test earns covers no other test's screen; [BadgeCeremonyTest] turns them on. Prompts are
 * read by a silent [FakePromptSpeaker], which [ReadAloudTest] inspects.
 */
class KritzelGuessTestRunner : AndroidJUnitRunner() {
    override fun callApplicationOnCreate(app: Application) {
        confirmProfile(app)
        BadgeCeremonies.isEnabled = false
        FakePromptSpeaker.install()
        super.callApplicationOnCreate(app)
    }

    companion object {
        fun confirmProfile(context: Context) {
            context.getSharedPreferences(PlayerRepository.PROFILE_PREFERENCES_NAME, 0).edit(commit = true) {
                putBoolean(PlayerRepository.CONFIRMED_KEY, true)
            }
        }
    }
}
