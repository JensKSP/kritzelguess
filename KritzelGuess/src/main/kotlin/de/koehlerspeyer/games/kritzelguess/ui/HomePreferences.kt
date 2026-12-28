/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

internal data class HomeActions(
    val onQuickGame: (QuickGame) -> Unit,
    val onHelp: () -> Unit,
    val onAbout: () -> Unit,
    val onHighScores: () -> Unit,
    val onTogether: () -> Unit = {},
    val onProfile: () -> Unit = {},
    /** Deletes everything and starts the game as new. The options ask first. */
    val onReset: () -> Unit = {},
    val journey: HomeJourney = HomeJourney(),
)

/** The picture journey as Home shows it. */
internal data class HomeJourney(val onOpen: () -> Unit = {}, val progress: CampaignProgress = CampaignProgress())

internal data class HomePreferences(
    val timePercent: Int,
    val onTimePercent: (Int) -> Unit,
    val onFormat: (GameFormat) -> Unit,
    val isMusicEnabled: Boolean,
    val onMusicEnabled: (Boolean) -> Unit,
    val autoAdvanceSeconds: Int,
    val onAutoAdvance: (Int) -> Unit,
    /** The prompt is read aloud as each round starts, and the header offers to read it again. */
    val isReadAloudEnabled: Boolean = true,
    val onReadAloud: (Boolean) -> Unit = {},
    val profile: PlayerProfile = PlayerProfile(name = "", symbol = PlayerSymbol.HAT),
    /** Player 1's statistics and badges, for the profile page and the new-badge dot on Home. */
    val stats: PlayerStats = PlayerStats(),
)
