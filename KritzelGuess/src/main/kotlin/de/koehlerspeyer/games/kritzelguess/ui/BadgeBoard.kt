/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding

/** All badges in two groups, levelled ones first, laid out in [columns] columns. */
@Composable
internal fun BadgeBoard(standings: List<BadgeStanding>, columns: Int, modifier: Modifier = Modifier) {
    val (levelled, oneTime) = standings.partition { it.badge.isLevelled }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileSectionTitle(stringResource(R.string.badges_title))
        BadgeGroupTitle(stringResource(R.string.badges_levelled))
        BadgeGrid(levelled, columns)
        BadgeGroupTitle(stringResource(R.string.badges_one_time))
        BadgeGrid(oneTime, columns)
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

/** Rows of equal height, so cards beside each other line up even when one name wraps. */
@Composable
internal fun <T> EvenGrid(items: List<T>, columns: Int, cell: @Composable (T, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(columns).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { item -> cell(item, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BadgeGrid(standings: List<BadgeStanding>, columns: Int) {
    EvenGrid(standings, columns) { standing, modifier -> BadgeCard(standing, modifier) }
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

// A secret badge shows neither its name nor its rule before it is earned.
@Composable
private fun BadgeText(standing: BadgeStanding, modifier: Modifier) {
    val name = if (standing.isHidden) R.string.badge_secret else standing.badge.title
    val rule = if (standing.isHidden) R.string.badge_secret_rule else standing.badge.rule
    val levelColor =
        if (standing.isEarned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val goal = standing.nextGoal.takeUnless { standing.isHidden }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(name),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleSmall,
            )
            if (standing.isNew) NewSticker()
        }
        Text(
            text = stringResource(standing.levelLabel),
            style = MaterialTheme.typography.labelMedium,
            color = levelColor,
        )
        Text(
            text = stringResource(rule),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        goal?.let { BadgeProgress(progress = standing.progress, goal = it) }
    }
}

private val BadgeStanding.levelLabel: Int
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
