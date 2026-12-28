/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.app.Application
import android.content.Context
import android.system.Os
import de.koehlerspeyer.games.kritzelguess.data.GameReset
import de.koehlerspeyer.games.kritzelguess.data.MatchRoundsRepository
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.PlayerStatsRecorder
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.recordPendingMatch

/**
 * Disables inference telemetry before providers or Activities can initialize ONNX Runtime, finishes a requested reset
 * and records a nearby match that a closed app left unrecorded.
 */
class KritzelGuessApplication : Application() {
    override fun attachBaseContext(base: Context) {
        Os.setenv("ORT_DISABLE_TELEMETRY", "1", true)
        super.attachBaseContext(base)
    }

    override fun onCreate() {
        super.onCreate()
        GameReset.finishRequested(this)
        recordPendingMatch(MatchRoundsRepository(this), PlayerStatsRecorder(PlayerStatsRepository(this)))
    }
}
