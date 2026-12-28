/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignAttempt
import de.koehlerspeyer.games.kritzelguess.game.campaign.deadlineMs
import de.koehlerspeyer.games.kritzelguess.game.campaign.stars
import de.koehlerspeyer.games.kritzelguess.game.campaign.worth
import de.koehlerspeyer.games.kritzelguess.ui.CountdownTicksEffect
import de.koehlerspeyer.games.kritzelguess.ui.LocalJourneySounds
import de.koehlerspeyer.games.kritzelguess.ui.MaypoleTimer
import de.koehlerspeyer.games.kritzelguess.ui.RoundClock
import de.koehlerspeyer.games.kritzelguess.ui.SheetHeader
import de.koehlerspeyer.games.kritzelguess.ui.SheetWord
import de.koehlerspeyer.games.kritzelguess.ui.TimerHeight
import de.koehlerspeyer.games.kritzelguess.ui.doodleName
import de.koehlerspeyer.games.kritzelguess.ui.modelDifficultyName
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink

/** The way back and the word, and what the drawing is worth. A [isTiny] window has only room for one tile of that. */
@Composable
internal fun PaperHeader(model: PaperModel, isTiny: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SheetHeader(
            // As in every header above the paper.
            word = SheetWord(text = doodleName(model.attempt.place.promptId), tag = "journey_word"),
            back = { JourneyBackButton(model.onBack) },
            beside = { if (isTiny) ExampleOrClock(model) },
        )
        if (!isTiny) LevelGoal(model)
    }
}

// What the drawing on the paper is worth, below its word: the difficulty with its stars. Beside it is the example or
// the
// clock.
@Composable
private fun LevelGoal(model: PaperModel) {
    val attempt = model.attempt
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (attempt.place.isExtra) Spacer(Modifier.weight(1f)) else LevelWorth(attempt)
            ExampleOrClock(model)
        }
        if (attempt.hasClock) {
            MaypoleTimer(attempt.round.roundTimeLeftMs / attempt.round.roundDurationMs.toFloat())
        } else if (attempt.isChoosing) {
            // The card on the paper stays where it is, whichever level the player tries.
            Spacer(Modifier.height(TimerHeight))
        }
    }
}

// The clock keeps the example's place as long as it runs. The place has room for either of them, and how much the clock
// needs differs with the language and the size of the text. So nothing moves when they change.
@Composable
private fun ExampleOrClock(model: PaperModel) {
    val isExample = model.attempt.isExampleAllowed
    Box(Modifier.defaultMinSize(minHeight = ExampleHeight), contentAlignment = Alignment.Center) {
        RoundClock(model.attempt.round, if (isExample) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier)
        if (isExample) ExampleTile(model)
    }
}

@Composable
private fun RowScope.LevelWorth(attempt: CampaignAttempt) {
    val description = stringResource(R.string.campaign_stars, attempt.stars, attempt.worth)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LevelStars(
            count = attempt.worth,
            isGolden = attempt.isGuessed,
            size = 26.dp,
            modifier = Modifier.semantics { contentDescription = description }.testTag("journey_stars"),
        )
        Text(
            text = modelDifficultyName(attempt.place.level),
            modifier = Modifier.testTag("journey_level"),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Like a picture, the tile keeps its colours in the dark theme.
@Composable
private fun ExampleTile(model: PaperModel) {
    val label = stringResource(R.string.campaign_help_example)
    Surface(
        onClick = { model.actions.showExample(true) },
        modifier =
            Modifier.size(width = 76.dp, height = ExampleHeight)
                .semantics { contentDescription = label }
                .testTag("journey_example_tile"),
        shape = MaterialTheme.shapes.small,
        color = Color.White,
        contentColor = Ink,
        border = BorderStroke(1.5.dp, Ink),
    ) {
        val place = model.attempt.place
        if (place.isExtra) {
            Box(contentAlignment = Alignment.Center) { ExtraPicture(place.promptId, size = 46.dp) }
        } else {
            PromptShape(place.promptId, Modifier.fillMaxSize().padding(5.dp))
        }
    }
}

/** The last seconds for a drawing tick as in the games. */
@Composable
internal fun JourneyCountdownEffect(attempt: CampaignAttempt?) {
    val sounds = LocalJourneySounds.current
    val haptics = LocalHapticFeedback.current
    val key = attempt?.run { "journey/${place.id}/${round.roundId}" }.orEmpty()
    CountdownTicksEffect(deadlineMs = attempt?.deadlineMs, roundKey = key) { tick ->
        sounds.tick(tick.isHigh)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
}

private val ExampleHeight = 54.dp
