/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf
import kotlinx.coroutines.launch

private const val STEP_TILT_DEGREES = 6f
private const val WIDE_CARD_RATIO = 1.4f
private const val WIDE_DOODLE_SHARE = .4f

private data class HelpStep(val number: String, @param:StringRes val title: Int, @param:StringRes val body: Int)

private data class HelpGuide(@param:StringRes val intro: Int, val steps: List<HelpStep>)

private val pointsGuide =
    HelpGuide(
        R.string.help_intro,
        listOf(
            HelpStep(number = "01", title = R.string.help_setup_title, body = R.string.help_setup),
            HelpStep(number = "02", title = R.string.help_draw_title, body = R.string.help_draw),
            HelpStep(number = "03", title = R.string.help_points_title, body = R.string.help_points),
            HelpStep(number = "04", title = R.string.help_turns_title, body = R.string.help_turns),
        ),
    )

private val streakGuide =
    HelpGuide(
        R.string.streak_rules,
        listOf(
            HelpStep(number = "01", title = R.string.game_mode_setting, body = R.string.streak_help_setup),
            HelpStep(number = "02", title = R.string.help_draw_title, body = R.string.streak_help_draw),
        ),
    )

@Composable
internal fun HowToPlayScreen(isDemo: Boolean, isAllYouCanDraw: Boolean, onBack: () -> Unit) {
    val guide = if (isAllYouCanDraw) streakGuide else pointsGuide
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Landscape screens show the steps as a 2 × 2 grid; phones swipe through one card per step.
        // Either way the whole guide fits one screen.
        // The grid needs real height; short landscape tablets page through wide cards instead.
        if (maxWidth >= 900.dp && maxHeight >= 760.dp) {
            GridHelp(guide, isDemo, onBack)
        } else {
            PagedHelp(guide = guide, isDemo = isDemo, onBack = onBack, compact = maxWidth < 600.dp)
        }
    }
}

@Composable
private fun HelpHeader(onBack: () -> Unit, compact: Boolean, @StringRes intro: Int) {
    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.back))
    }
    // Phones skip the decorative caption so every language's longest tip still fits its card.
    if (!compact) {
        Text(
            stringResource(R.string.help_caption),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    Text(stringResource(R.string.how_to_play), style = MaterialTheme.typography.headlineLarge)
    Text(
        stringResource(intro),
        style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun GridHelp(guide: HelpGuide, isDemo: Boolean, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            HelpHeader(
                onBack,
                compact = false,
                intro = guide.intro,
            )
            guide.steps.chunked(2).forEach { row ->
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
private fun PagedHelp(guide: HelpGuide, isDemo: Boolean, onBack: () -> Unit, compact: Boolean) {
    val pager = rememberPagerState { guide.steps.size }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HelpHeader(
            onBack,
            compact = compact,
            intro = guide.intro,
        )
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("help_pager"),
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
        ) { page ->
            // Equal cards like a deck; the padding keeps each comic shadow inside the pager's clip.
            BoxWithConstraints(Modifier.fillMaxSize().padding(end = 6.dp, bottom = 6.dp)) {
                val layout =
                    when {
                        maxWidth >= 600.dp && maxWidth > maxHeight * WIDE_CARD_RATIO && maxHeight >= 240.dp ->
                            CardLayout.Wide
                        maxWidth >= 480.dp && maxHeight >= 420.dp -> CardLayout.Tall
                        else -> CardLayout.Compact
                    }
                Instruction(guide.steps[page], Modifier.fillMaxSize(), layout)
            }
        }
        PageDots(pager)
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

@Composable
private fun PageDots(pager: PagerState) {
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(pager.pageCount) { page ->
            val isCurrent = pager.currentPage == page
            val description = stringResource(R.string.help_step_position, page + 1, pager.pageCount)
            Box(
                Modifier.size(40.dp)
                    .clickable { scope.launch { pager.animateScrollToPage(page) } }
                    .semantics {
                        contentDescription = description
                        selected = isCurrent
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(if (isCurrent) 14.dp else 10.dp)
                        .background(
                            if (isCurrent) Himmelblau else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape,
                        )
                        .border(1.5.dp, LocalDoodlePalette.current.outline, CircleShape),
                )
            }
        }
    }
}

/** Grid cards show text only; swiped cards add a doodle once they have room for one. */
private enum class CardLayout {
    Grid,
    Compact,
    Tall,
    Wide,
}

@Composable
private fun Instruction(step: HelpStep, modifier: Modifier, layout: CardLayout = CardLayout.Grid) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.comicShadow(shape, LocalDoodlePalette.current.shadow),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(),
    ) {
        when (layout) {
            CardLayout.Tall -> TallCard(step)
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

// Portrait tablets: the doodle fills whatever height the larger text leaves.
@Composable
private fun TallCard(step: HelpStep) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HelpIllustration(step.number.toInt() - 1, Modifier.fillMaxWidth().weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StepSticker(step.number)
            Text(stringResource(step.title), style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            stringResource(step.body),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 28.sp),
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
        HelpIllustration(step.number.toInt() - 1, Modifier.weight(WIDE_DOODLE_SHARE).fillMaxHeight())
        Column(
            Modifier.weight(1f - WIDE_DOODLE_SHARE).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StepSticker(step.number)
                Text(stringResource(step.title), style = MaterialTheme.typography.titleLarge)
            }
            Text(stringResource(step.body), style = MaterialTheme.typography.bodyLarge)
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
