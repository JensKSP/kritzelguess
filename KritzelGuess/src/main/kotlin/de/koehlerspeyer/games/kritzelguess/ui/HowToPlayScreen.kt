/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val STEP_TILT_DEGREES = 6f

private data class HelpStep(val number: String, @param:StringRes val title: Int, @param:StringRes val body: Int)

private val helpSteps =
    listOf(
        HelpStep(number = "01", title = R.string.help_setup_title, body = R.string.help_setup),
        HelpStep(number = "02", title = R.string.help_draw_title, body = R.string.help_draw),
        HelpStep(number = "03", title = R.string.help_points_title, body = R.string.help_points),
        HelpStep(number = "04", title = R.string.help_turns_title, body = R.string.help_turns),
    )

@Composable
internal fun HowToPlayScreen(isDemo: Boolean, onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Landscape screens show the steps as a 2 × 2 grid so the whole guide fits without scrolling.
        val isTwoColumns = maxWidth >= 900.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = if (isTwoColumns) 1120.dp else 720.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.back))
                }
                Text(
                    stringResource(R.string.help_caption),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.how_to_play), style = MaterialTheme.typography.headlineLarge)
                Text(stringResource(R.string.help_intro), style = MaterialTheme.typography.titleLarge)
                if (isTwoColumns) {
                    helpSteps.chunked(2).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            row.forEach { Instruction(it, Modifier.weight(1f).fillMaxHeight()) }
                        }
                    }
                } else {
                    helpSteps.forEach { Instruction(it, Modifier.fillMaxWidth()) }
                }
                if (isDemo) Text(stringResource(R.string.help_demo), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.help_lifecycle), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Instruction(step: HelpStep, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.comicShadow(shape, LocalDoodlePalette.current.shadow),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(),
    ) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Step numbers are mustard stickers, each slapped on at its own angle.
            Surface(
                modifier = Modifier.rotate(if (step.number.toInt() % 2 == 0) STEP_TILT_DEGREES else -STEP_TILT_DEGREES),
                shape = CircleShape,
                color = Senf,
                contentColor = Ink,
                border = BorderStroke(2.dp, Ink),
            ) {
                Text(
                    step.number,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(step.title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(step.body), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
