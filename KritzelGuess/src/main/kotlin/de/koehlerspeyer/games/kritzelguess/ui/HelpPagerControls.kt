/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Previous, the page dots and Next under the tip cards, so mouse and keyboard players need not swipe. On the last tip
 * Next becomes Got it and closes the guide.
 */
@Composable
internal fun HelpPagerControls(pager: PagerState, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == pager.pageCount - 1
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (pager.currentPage > 0) {
                OutlinedIconButton(
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    border = inkBorder(1.5.dp),
                    modifier = Modifier.testTag("help_previous"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.help_previous))
                }
            }
        }
        PageDots(pager, Modifier.weight(1f))
        Button(
            onClick = {
                if (isLast) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("help_next"),
        ) {
            Text(stringResource(if (isLast) R.string.help_done else R.string.help_next), maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Icon(
                if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PageDots(pager: PagerState, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    Row(modifier, horizontalArrangement = Arrangement.Center) {
        repeat(pager.pageCount) { page ->
            val isCurrent = pager.currentPage == page
            val description = stringResource(R.string.help_step_position, page + 1, pager.pageCount)
            // Each dot shares the width left between Previous and Next, up to its full 40 dp target.
            Box(
                Modifier.weight(1f, fill = false)
                    .widthIn(max = 40.dp)
                    .fillMaxWidth()
                    .height(40.dp)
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

/** A focus requester that takes focus once on first composition, so keyboard shortcuts work without a click. */
@Composable
internal fun rememberInitialFocus(): FocusRequester {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return focus
}

/**
 * Arrow, Page Up/Down, Home and End keys page through the tips. The guide takes [focus] when it opens so the keys work
 * before anything else was focused; Tab still reaches every button.
 */
internal fun Modifier.pagerKeys(pager: PagerState, scope: CoroutineScope, focus: FocusRequester): Modifier =
    focusRequester(focus).focusable().onKeyEvent { event ->
        val target =
            when (event.key) {
                Key.DirectionRight,
                Key.PageDown -> pager.currentPage + 1
                Key.DirectionLeft,
                Key.PageUp -> pager.currentPage - 1
                Key.MoveHome -> 0
                Key.MoveEnd -> pager.pageCount - 1
                else -> null
            }
        if (target != null && event.type == KeyEventType.KeyDown) {
            scope.launch {
                pager.animateScrollToPage(target.coerceIn(minimumValue = 0, maximumValue = pager.pageCount - 1))
            }
        }
        target != null
    }
