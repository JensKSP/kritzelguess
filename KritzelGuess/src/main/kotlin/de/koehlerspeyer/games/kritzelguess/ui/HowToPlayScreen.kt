/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val STEP_TILT_DEGREES = 6f
private const val WIDE_CARD_RATIO = 1.4f
private const val WIDE_DOODLE_SHARE = .4f
private const val TEXT_SHARE = .6f

private data class HelpStep(
    val number: String,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    val picture: HelpPicture,
)

private data class Tip(@param:StringRes val title: Int, @param:StringRes val body: Int, val picture: HelpPicture)

private data class HelpGuide(@param:StringRes val intro: Int, val steps: List<HelpStep>) {
    // Tips are numbered in the order they are listed, as stickers "01", "02", …
    constructor(
        @StringRes intro: Int,
        vararg tips: Tip,
    ) : this(
        intro,
        tips.mapIndexed { index, tip ->
            HelpStep(
                number = (index + 1).toString().padStart(2, '0'),
                title = tip.title,
                body = tip.body,
                picture = tip.picture,
            )
        },
    )
}

private val pointsGuide =
    HelpGuide(
        R.string.help_intro,
        Tip(title = R.string.help_setup_title, body = R.string.help_setup, picture = HelpPicture.Players),
        Tip(title = R.string.help_draw_title, body = R.string.help_draw, picture = HelpPicture.Pencil),
        Tip(title = R.string.help_points_title, body = R.string.help_points, picture = HelpPicture.Stopwatch),
        Tip(title = R.string.help_turns_title, body = R.string.help_turns, picture = HelpPicture.Trophy),
    )

private val streakGuide =
    HelpGuide(
        R.string.streak_rules,
        Tip(title = R.string.streak_help_setup_title, body = R.string.streak_help_setup, picture = HelpPicture.Level),
        Tip(title = R.string.help_draw_title, body = R.string.streak_help_draw, picture = HelpPicture.Pencil),
        Tip(
            title = R.string.streak_help_streak_title,
            body = R.string.streak_help_streak,
            picture = HelpPicture.Streak,
        ),
        Tip(title = R.string.streak_help_end_title, body = R.string.streak_help_end, picture = HelpPicture.Trophy),
    )

/** What the header needs to show and switch the rules of either game mode. */
private class HelpMode(val guide: HelpGuide, val onMode: (isAllYouCanDraw: Boolean) -> Unit) {
    val isAllYouCanDraw
        get() = guide == streakGuide
}

/** The rules of both formats. */
@Composable
internal fun HowToPlayScreen(
    isDemo: Boolean,
    isAllYouCanDraw: Boolean,
    onBack: () -> Unit,
) {
    // Help opens on the selected mode's rules; the chips switch to the other mode without changing the game.
    var isShowingStreak by rememberSaveable { mutableStateOf(isAllYouCanDraw) }
    val mode = HelpMode(if (isShowingStreak) streakGuide else pointsGuide) { isShowingStreak = it }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Landscape screens show the steps as a 2 × 2 grid; phones swipe through one card per step.
        // Either way the whole guide fits one screen.
        // The grid needs real height; short landscape tablets page through wide cards instead.
        if (maxWidth >= 900.dp && maxHeight >= 760.dp) {
            GridHelp(mode, isDemo, onBack)
        } else {
            PagedHelp(mode = mode, isDemo = isDemo, onBack = onBack, compact = maxWidth < 600.dp)
        }
    }
}

@Composable
private fun HelpHeader(mode: HelpMode, onBack: () -> Unit, compact: Boolean) {
    if (compact) {
        // Phones put the title next to the back arrow, leaving the height for the tips.
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.how_to_play),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium,
            )
            MultiplayerConnectionHelp(compact = true)
        }
    } else {
        // Back and the connection help share the top row, so the info button never sits alone under the title.
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.back))
            }
            Spacer(Modifier.weight(1f))
            MultiplayerConnectionHelp(compact = true)
        }
        Text(
            stringResource(R.string.help_caption),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(R.string.how_to_play), style = MaterialTheme.typography.headlineLarge)
    }
    ModeChips(mode)
    Text(
        stringResource(mode.guide.intro),
        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun ModeChips(mode: HelpMode) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to R.string.points_challenge, true to R.string.all_you_can_draw).forEach { (isStreak, label) ->
            FilterChip(
                selected = mode.isAllYouCanDraw == isStreak,
                onClick = { mode.onMode(isStreak) },
                label = { Text(stringResource(label)) },
                modifier = Modifier.testTag(if (isStreak) "help_all_you_can_draw" else "help_points_challenge"),
            )
        }
    }
}

@Composable
private fun GridHelp(mode: HelpMode, isDemo: Boolean, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            HelpHeader(mode, onBack, compact = false)
            mode.guide.steps.chunked(2).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    row.forEach { Instruction(it, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
            if (isDemo) Text(stringResource(R.string.help_demo), color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.help_lifecycle), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PagedHelp(mode: HelpMode, isDemo: Boolean, onBack: () -> Unit, compact: Boolean) {
    val steps = mode.guide.steps
    // Switching modes starts the other guide at its first tip.
    val pager = key(mode.guide) { rememberPagerState { steps.size } }
    val scope = rememberCoroutineScope()
    val focus = rememberInitialFocus()
    Column(
        Modifier.fillMaxSize().pagerKeys(pager, scope, focus).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HelpHeader(mode, onBack, compact = compact)
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("help_pager"),
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
        ) { page ->
            // Equal cards like a deck; the padding keeps each comic shadow inside the pager's clip.
            BoxWithConstraints(Modifier.fillMaxSize().padding(end = 6.dp, bottom = 6.dp)) {
                // Height decides whether the doodle fits, so phones show it too; only short windows drop it.
                val layout =
                    when {
                        maxWidth >= 600.dp && maxWidth > maxHeight * WIDE_CARD_RATIO && maxHeight >= 240.dp ->
                            CardLayout.Wide
                        maxHeight >= 400.dp && maxWidth < 480.dp -> CardLayout.Narrow
                        maxHeight >= 400.dp -> CardLayout.Tall
                        else -> CardLayout.Compact
                    }
                Instruction(
                    step = steps[page],
                    modifier = Modifier.fillMaxSize(),
                    layout = layout,
                    maxTextHeight = maxHeight * TEXT_SHARE,
                )
            }
        }
        HelpPagerControls(pager, onDone = onBack)
        if (isDemo) {
            Text(
                stringResource(R.string.help_demo),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            stringResource(R.string.help_lifecycle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Grid cards show text only; swiped cards add a doodle once they have room for one. */
private enum class CardLayout {
    Grid,
    Compact,
    Narrow,
    Tall,
    Wide,
}

@Composable
private fun Instruction(
    step: HelpStep,
    modifier: Modifier,
    layout: CardLayout = CardLayout.Grid,
    maxTextHeight: Dp = Dp.Infinity,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.comicShadow(shape, LocalDoodlePalette.current.shadow),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(),
    ) {
        when (layout) {
            CardLayout.Tall -> TallCard(step, isNarrow = false, maxTextHeight)
            CardLayout.Narrow -> TallCard(step, isNarrow = true, maxTextHeight)
            CardLayout.Wide -> WideCard(step)
            CardLayout.Grid -> TextCard(step, compact = false)
            CardLayout.Compact -> TextCard(step, compact = true)
        }
    }
}

// Phone cards use tighter spacing and smaller text, and scroll only as a fallback for very
// small screens or large font sizes.
@Composable
private fun TextCard(step: HelpStep, compact: Boolean) {
    val scroll = if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier
    Row(
        scroll.padding(if (compact) 16.dp else 20.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
    ) {
        StepSticker(step.number)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(step.title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(step.body),
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

// Portrait screens: the doodle fills whatever height the text leaves. Phones use smaller text, and the text
// scrolls only as a fallback for large font sizes, so the doodle always keeps part of the card.
@Composable
private fun TallCard(step: HelpStep, isNarrow: Boolean, maxTextHeight: Dp) {
    val look = tallCardLook(isNarrow)
    Column(Modifier.padding(look.padding), verticalArrangement = Arrangement.spacedBy(look.gap)) {
        HelpIllustration(step.picture, Modifier.fillMaxWidth().weight(1f))
        Column(
            Modifier.heightIn(max = maxTextHeight).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(look.textGap),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StepSticker(step.number)
                Text(stringResource(step.title), style = look.title)
            }
            Text(stringResource(step.body), style = look.body)
        }
    }
}

private data class TallCardLook(
    val padding: Dp,
    val gap: Dp,
    val textGap: Dp,
    val title: TextStyle,
    val body: TextStyle,
)

@Composable
private fun tallCardLook(isNarrow: Boolean): TallCardLook {
    val type = MaterialTheme.typography
    return if (isNarrow) {
        TallCardLook(padding = 18.dp, gap = 12.dp, textGap = 8.dp, title = type.titleLarge, body = type.bodyLarge)
    } else {
        TallCardLook(
            padding = 24.dp,
            gap = 16.dp,
            textGap = 16.dp,
            title = type.headlineSmall,
            body = type.bodyLarge.copy(fontSize = 19.sp, lineHeight = 28.sp),
        )
    }
}

// Landscape tablets: doodle on the left, text on the right; the text scrolls only as a fallback.
@Composable
private fun WideCard(step: HelpStep) {
    Row(
        Modifier.padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HelpIllustration(step.picture, Modifier.weight(WIDE_DOODLE_SHARE).fillMaxHeight())
        Column(
            Modifier.weight(1f - WIDE_DOODLE_SHARE).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StepSticker(step.number)
                Text(stringResource(step.title), style = MaterialTheme.typography.titleLarge)
            }
            Text(
                stringResource(step.body),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

// Step numbers are mustard stickers, each slapped on at its own angle.
@Composable
private fun StepSticker(number: String) {
    Surface(
        modifier = Modifier.rotate(if (number.toInt() % 2 == 0) STEP_TILT_DEGREES else -STEP_TILT_DEGREES),
        shape = CircleShape,
        color = Senf,
        contentColor = Ink,
        border = BorderStroke(2.dp, Ink),
    ) {
        Text(
            number,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
