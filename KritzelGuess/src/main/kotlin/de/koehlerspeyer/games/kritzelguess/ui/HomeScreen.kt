/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val DOODLE_TILT_DEGREES = -8f
private const val DOODLE_MARK_SCALE = 1.35f
private const val HEART_TILT_DEGREES = 12f
private const val BLURB_TILT_DEGREES = -2f
private val HEART_OFFSET_X = 78.dp
private val HEART_OFFSET_Y = (-20).dp

@Composable
internal fun HomeScreen(
    state: GameState,
    actions: HomeActions,
    preferences: HomePreferences,
) {
    var isOptionsOpen by rememberSaveable { mutableStateOf(false) }
    val toggleOptions = { isOptionsOpen = !isOptionsOpen }
    val options: @Composable (Boolean) -> Unit = { twoColumns ->
        OptionsContent(
            state = state,
            twoColumns = twoColumns,
            preferences = preferences,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val isExpanded = maxWidth >= 840.dp && maxWidth > maxHeight
        if (isExpanded) {
            // Hero and controls each own half of a centred band and share one centre line.
            // Open options replace the hero, so the buttons never move.
            Row(
                Modifier.widthIn(max = HOME_MAX_WIDTH).fillMaxHeight().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(48.dp),
            ) {
                if (isOptionsOpen) {
                    OptionsPanel(toggleOptions, Modifier.weight(1f).fillMaxHeight()) { options(true) }
                } else {
                    HomeHero(state, large = true, modifier = Modifier.weight(1f))
                }
                FillingScrollColumn(
                    Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 28.dp),
                ) {
                    HomeControls(
                        state = state,
                        options = { OptionsSettings(isOptionsOpen, toggleOptions, inlineContent = null) },
                        modifier = Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH).fillMaxWidth(),
                        actions = actions,
                        preferences = preferences,
                    )
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HomeHero(state, large = false)
                HomeControls(
                    state = state,
                    options = { OptionsSettings(isOptionsOpen, toggleOptions) { options(false) } },
                    modifier = Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH).fillMaxWidth(),
                    actions = actions,
                    preferences = preferences,
                )
            }
        }
    }
}

private val HOME_MAX_WIDTH = 1440.dp
private val HOME_CONTROLS_MAX_WIDTH = 480.dp

@Composable
private fun HomeHero(state: GameState, large: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Bunting(Modifier.widthIn(max = if (large) 520.dp else 400.dp))
        Box(Modifier.padding(bottom = 12.dp)) {
            DoodleMark(Modifier.size(if (large) 152.dp else 108.dp))
            GingerbreadHeart(
                text = stringResource(R.string.home_greeting),
                modifier =
                    Modifier.align(Alignment.TopEnd)
                        .offset(x = HEART_OFFSET_X, y = HEART_OFFSET_Y)
                        .rotate(HEART_TILT_DEGREES),
            )
        }
        Text(
            text = stringResource(R.string.app_name),
            // Mustard on paper; the darker container keeps chalk text readable on the slate.
            modifier = Modifier.markerUnderline(MaterialTheme.colorScheme.secondaryContainer),
            style =
                MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (large) 56.sp else 40.sp,
                    lineHeight = if (large) 62.sp else 46.sp,
                ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Surface(
            modifier =
                Modifier.padding(top = 4.dp)
                    .rotate(BLURB_TILT_DEGREES)
                    .comicShadow(MaterialTheme.shapes.small, LocalDoodlePalette.current.shadow, 3.dp),
            shape = MaterialTheme.shapes.small,
            color = Senf,
            contentColor = Ink,
            border = BorderStroke(2.dp, Ink),
        ) {
            Text(
                text = stringResource(R.string.rounds_blurb, state.totalRounds),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HomeControls(
    state: GameState,
    options: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: HomeActions,
    preferences: HomePreferences,
) {
    val isPlayEnabled = !state.isLoading && state.error == null
    Surface(
        modifier = modifier.comicShadow(MaterialTheme.shapes.extraLarge, LocalDoodlePalette.current.shadow, 6.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
            Column(
                Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlayButtons(isPlayEnabled, actions)
                MusicToggle(preferences)
                options()
                if (state.isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(
                    onClick = actions.onAbout,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("about"),
                ) {
                    Text(stringResource(R.string.about), textAlign = TextAlign.Center)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CapabilityNote(state.isDemo, centered = true)
            }
        }
    }
}

@Composable
private fun PlayButtons(isPlayEnabled: Boolean, actions: HomeActions) {
    val palette = LocalDoodlePalette.current
    Button(
        onClick = actions.onPlay,
        enabled = isPlayEnabled,
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 64.dp)
                .comicShadow(MaterialTheme.shapes.medium, palette.shadow, visible = isPlayEnabled)
                .testTag("play"),
        shape = MaterialTheme.shapes.medium,
        border = if (isPlayEnabled) inkBorder() else null,
    ) {
        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.play), style = MaterialTheme.typography.titleMedium)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = actions.onHelp,
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            shape = MaterialTheme.shapes.medium,
            border = inkBorder(),
        ) {
            Text(stringResource(R.string.how_to_play), textAlign = TextAlign.Center)
        }
        OutlinedButton(
            onClick = actions.onHighScores,
            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("high_scores"),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            shape = MaterialTheme.shapes.medium,
            border = inkBorder(),
        ) {
            Text(stringResource(R.string.high_scores), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DoodleMark(modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Surface(
        modifier = modifier.rotate(DOODLE_TILT_DEGREES).comicShadow(shape, LocalDoodlePalette.current.shadow, 5.dp),
        shape = shape,
        color = colorResource(R.color.icon_background),
        border = inkBorder(3.dp),
    ) {
        // Both adaptive-icon layers, cropped to the launcher's visible area like on the home screen.
        Image(
            painterResource(R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(DOODLE_MARK_SCALE),
        )
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(DOODLE_MARK_SCALE),
        )
    }
}

@Composable
private fun MusicToggle(preferences: HomePreferences) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { preferences.onMusicEnabled(!preferences.isMusicEnabled) }
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.music),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
            )
            Switch(
                checked = preferences.isMusicEnabled,
                onCheckedChange = preferences.onMusicEnabled,
                modifier = Modifier.testTag("music_toggle"),
            )
        }
    }
}
