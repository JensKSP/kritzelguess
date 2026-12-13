/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding

/**
 * The badges tab: the felt hat with the earned pins above every badge as a pin, in two groups with levelled ones first.
 * Tapping a pin shows its name, level, rule and progress. On a wide window the hat stands beside the pins.
 */
@Composable
internal fun BadgesTab(standings: List<BadgeStanding>) {
    var shown by rememberSaveable { mutableStateOf<Badge?>(null) }
    val onShow = { badge: Badge -> shown = badge }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= WIDE_BADGES_MIN_WIDTH) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                ProfileHat(standings, Modifier.weight(HAT_SHARE))
                BadgeGroups(standings, onShow, Modifier.weight(1f - HAT_SHARE))
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProfileHat(standings, Modifier.widthIn(max = HAT_MAX_WIDTH).fillMaxWidth())
                BadgeGroups(standings, onShow, Modifier.fillMaxWidth())
            }
        }
    }
    val details = standings.firstOrNull { it.badge == shown }
    if (details != null) BadgeDialog(details, onDismiss = { shown = null })
}

internal val WIDE_BADGES_MIN_WIDTH = 720.dp
private val HAT_MAX_WIDTH = 240.dp
private const val HAT_SHARE = .4f

@Composable
private fun BadgeGroups(standings: List<BadgeStanding>, onShow: (Badge) -> Unit, modifier: Modifier) {
    val (levelled, oneTime) = standings.partition { it.badge.isLevelled }
    BoxWithConstraints(modifier) {
        val columns = (maxWidth / PIN_CELL_MIN_WIDTH).toInt().coerceIn(minimumValue = 1, maximumValue = PIN_COLUMNS_MAX)
        val pin = (maxWidth / columns - PIN_PADDING * 2).coerceAtMost(PIN_MAX_SIZE)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BadgeGroupTitle(stringResource(R.string.badges_levelled))
            PinGrid(standings = levelled, columns = columns, pin = pin, onShow = onShow)
            BadgeGroupTitle(stringResource(R.string.badges_one_time))
            PinGrid(standings = oneTime, columns = columns, pin = pin, onShow = onShow)
        }
    }
}

// Six pins to a row on a phone, at most eight on a tablet.
private val PIN_CELL_MIN_WIDTH = 52.dp
private const val PIN_COLUMNS_MAX = 8
private val PIN_PADDING = 4.dp
private val PIN_MAX_SIZE = 56.dp

@Composable
private fun PinGrid(standings: List<BadgeStanding>, columns: Int, pin: Dp, onShow: (Badge) -> Unit) {
    Column {
        standings.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { standing ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        PinButton(standing = standing, size = pin, onClick = { onShow(standing.badge) })
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// TalkBack reads a pin as its name, level and whether it is new; the dialog behind it has the rule and progress.
@Composable
private fun PinButton(standing: BadgeStanding, size: Dp, onClick: () -> Unit) {
    val description =
        listOfNotNull(
                stringResource(standing.nameText),
                stringResource(standing.levelLabel),
                stringResource(R.string.badge_new).takeIf { standing.isNew },
            )
            .joinToString(separator = ", ")
    // An unbounded ripple instead of a clip, so the dot of a new badge is not cut off.
    Box(
        Modifier.clickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = size / 2 + PIN_PADDING),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .testTag("badge_${standing.badge.name.lowercase()}")
            .padding(PIN_PADDING),
    ) {
        BadgePin(standing, size)
        if (standing.isNew) NewDot(Modifier.align(Alignment.TopEnd))
    }
}

// A mustard dot on a pin the ceremony has not shown yet, like the one on Home's profile button.
@Composable
private fun NewDot(modifier: Modifier) {
    Box(
        modifier
            .size(14.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            .border(inkBorder(1.5.dp), CircleShape)
            .testTag("new_sticker"),
    )
}

@Composable
private fun BadgeDialog(standing: BadgeStanding, onDismiss: () -> Unit) {
    DoodleDialog(
        title = stringResource(standing.nameText),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                icon = { BadgePin(standing, size = 72.dp) },
                buttons = { DialogCloseButton(stringResource(R.string.close), onDismiss) },
                alignment = Alignment.CenterHorizontally,
                isHeadingScrolling = true,
            ),
    ) {
        BadgeText(standing, Modifier.fillMaxWidth().testTag("badge_detail"))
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

@Composable
private fun BadgeText(standing: BadgeStanding, modifier: Modifier) {
    val levelColor =
        if (standing.isEarned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val goal = standing.nextGoal.takeUnless { standing.isHidden }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(standing.levelLabel),
                style = MaterialTheme.typography.titleSmall,
                color = levelColor,
            )
            if (standing.isNew) NewSticker()
        }
        Text(
            text = stringResource(standing.ruleText),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        goal?.let { BadgeProgress(progress = standing.progress, goal = it) }
    }
}

// A secret badge shows neither its name nor its rule before it is earned.
private val BadgeStanding.nameText: Int
    get() = if (isHidden) R.string.badge_secret else badge.title

private val BadgeStanding.ruleText: Int
    get() = if (isHidden) R.string.badge_secret_rule else badge.rule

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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
