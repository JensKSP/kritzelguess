/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignChoice
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignPlace
import de.koehlerspeyer.games.kritzelguess.game.campaign.MAX_STARS
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.game.campaign.timeLimitMs
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.modelDifficultyName
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink

/**
 * What the player can draw at [place], from easy to difficult. The stars below each picture show what it earns, golden
 * once the player has them, and a clock shows where the time counts. [earned] is the number of stars there so far.
 */
@Composable
internal fun LevelChoices(place: CampaignPlace, earned: Int, onChoose: (DrawingDifficulty) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        place.choices.forEach { choice ->
            LevelTile(
                choice = choice,
                isChosen = choice.level == place.level,
                isEarned = earned >= choice.level.stars,
                onClick = { onChoose(choice.level) },
            )
        }
    }
}

@Composable
private fun RowScope.LevelTile(choice: CampaignChoice, isChosen: Boolean, isEarned: Boolean, onClick: () -> Unit) {
    val description = describe(choice)
    Surface(
        selected = isChosen,
        onClick = onClick,
        modifier =
            Modifier.weight(1f)
                .semantics {
                    role = Role.RadioButton
                    contentDescription = description
                }
                .testTag("journey_level_${choice.level.stars}"),
        shape = MaterialTheme.shapes.medium,
        color = if (isChosen) ChosenFill else Color.White,
        contentColor = Ink,
        border = if (isChosen) BorderStroke(3.dp, Ink) else BorderStroke(1.5.dp, QuietEdge),
    ) {
        Column(
            Modifier.padding(horizontal = 5.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PromptShape(choice.promptId, Modifier.fillMaxWidth().height(74.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                LevelStars(count = choice.level.stars, isGolden = isEarned, size = 17.dp)
                if (choice.level.timeLimitMs != null) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun describe(choice: CampaignChoice): String {
    val stars = stringResource(R.string.campaign_stars, choice.level.stars, MAX_STARS)
    val time = choice.level.timeLimitMs?.let { stringResource(R.string.drawing_seconds, it / MILLIS_PER_SECOND) }
    val level = modelDifficultyName(choice.level)
    return listOfNotNull(doodleName(choice.promptId), level, stars, time).joinToString()
}

/** As many stars as a drawing earns, empty or [isGolden]. */
@Composable
internal fun LevelStars(count: Int, isGolden: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val outline = LocalContentColor.current
    Row(modifier) { repeat(count) { if (isGolden) GoldenStar(size) else WantedStar(size, outline = outline) } }
}

private const val MILLIS_PER_SECOND = 1_000
private val ChosenFill = Color(0xFFDCEBFA)
private val QuietEdge = Color(0xFFA9AEBA)
