/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding

/**
 * All badges in two groups, levelled ones first, in up to [columns] columns: fewer when a card would break a word of a
 * badge's name or rule. Both groups share the count, so their cards line up.
 */
@Composable
internal fun BadgeBoard(standings: List<BadgeStanding>, columns: Int, modifier: Modifier = Modifier) {
    val (levelled, oneTime) = standings.partition { it.badge.isLevelled }
    val names = widestWord(standings.map { stringResource(it.nameText) }, MaterialTheme.typography.titleSmall)
    val rules = widestWord(standings.map { stringResource(it.ruleText) }, MaterialTheme.typography.bodySmall)
    val minCellWidth =
        textCellWidth(fixed = BADGE_FIXED_WIDTH, text = BADGE_TEXT_WIDTH, words = maxOf(a = names, b = rules))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileSectionTitle(stringResource(R.string.badges_title))
        BadgeGroupTitle(stringResource(R.string.badges_levelled))
        BadgeGrid(levelled, columns, minCellWidth)
        BadgeGroupTitle(stringResource(R.string.badges_one_time))
        BadgeGrid(oneTime, columns, minCellWidth)
    }
}

@Composable
private fun BadgeGroupTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/**
 * Rows of equal height, so cards beside each other line up even when one name wraps. Uses up to [columns] columns, and
 * fewer where a cell would be narrower than [minCellWidth].
 */
@Composable
internal fun <T> EvenGrid(items: List<T>, columns: Int, minCellWidth: Dp, cell: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints {
        val fitting =
            ((maxWidth + GRID_SPACING) / (minCellWidth + GRID_SPACING))
                .toInt()
                .coerceIn(minimumValue = 1, maximumValue = columns)
        Column(verticalArrangement = Arrangement.spacedBy(GRID_SPACING)) {
            items.chunked(fitting).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(GRID_SPACING),
                ) {
                    row.forEach { item -> cell(item, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(fitting - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val GRID_SPACING = 10.dp

// Pin, padding and gaps, beside room for a few words of a name or rule.
private val BADGE_FIXED_WIDTH = 84.dp
private val BADGE_TEXT_WIDTH = 120.dp

@Composable
private fun BadgeGrid(standings: List<BadgeStanding>, columns: Int, minCellWidth: Dp) {
    EvenGrid(items = standings, columns = columns, minCellWidth = minCellWidth) { standing, modifier ->
        BadgeCard(standing, modifier)
    }
}

@Composable
private fun BadgeCard(standing: BadgeStanding, modifier: Modifier) {
    Surface(
        // TalkBack reads a card as one item: name, level, rule and progress.
        modifier = modifier.semantics(mergeDescendants = true) {}.testTag("badge_${standing.badge.name.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        color =
            if (standing.isEarned) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(if (standing.isEarned) 2.dp else 1.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgePin(standing, size = 48.dp)
            BadgeText(standing, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BadgeText(standing: BadgeStanding, modifier: Modifier) {
    val levelColor =
        if (standing.isEarned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val goal = standing.nextGoal.takeUnless { standing.isHidden }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // The sticker moves under the name when both do not fit, so large text never squeezes the name.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(standing.nameText), style = MaterialTheme.typography.titleSmall)
            if (standing.isNew) NewSticker()
        }
        Text(
            text = stringResource(standing.levelLabel),
            style = MaterialTheme.typography.labelMedium,
            color = levelColor,
        )
        Text(
            text = stringResource(standing.ruleText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        goal?.let { BadgeProgress(progress = standing.progress, goal = it) }
    }
}

// A secret badge shows neither its name nor its rule before it is earned.
private val BadgeStanding.nameText: Int
    get() = if (isHidden) R.string.badge_secret else badge.title

private val BadgeStanding.ruleText: Int
    get() = if (isHidden) R.string.badge_secret_rule else badge.rule

internal val BadgeStanding.levelLabel: Int
    get() =
        when {
            !isEarned -> R.string.badge_not_earned
            !badge.isLevelled -> R.string.badge_earned
            level == 1 -> R.string.badge_bronze
            level == 2 -> R.string.badge_silver
            else -> R.string.badge_gold
        }

@Composable
private fun BadgeProgress(progress: Int, goal: Int) {
    Row(
        Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The count beside it already says it; the bar alone would be read as a bare percentage.
        LinearProgressIndicator(
            progress = { (progress.toFloat() / goal).coerceIn(minimumValue = 0f, maximumValue = 1f) },
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
        )
        Text(
            text = stringResource(R.string.badge_progress, progress.coerceAtMost(goal), goal),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

// A mustard sticker on a badge the ceremony has not shown yet.
@Composable
private fun NewSticker() {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = inkBorder(1.dp),
    ) {
        Text(
            text = stringResource(R.string.badge_new),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp).testTag("new_sticker"),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/** A heading of the profile page, underlined like a marker stroke. */
@Composable
internal fun ProfileSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier =
            modifier.padding(top = 8.dp).markerUnderline(MaterialTheme.colorScheme.secondaryContainer).semantics {
                heading()
            },
        style = MaterialTheme.typography.headlineSmall,
    )
}
