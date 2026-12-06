/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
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
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private const val DOODLE_TILT_DEGREES = -8f
private const val DOODLE_MARK_SCALE = 1.35f
private const val HEART_TILT_DEGREES = 12f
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
                    HomeHero(large = true, modifier = Modifier.weight(1f))
                }
                FillingScrollColumn(
                    Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 28.dp),
                ) {
                    HomeControls(
                        state = state,
                        optionsButton = { OptionsButton(isOptionsOpen, toggleOptions, it) },
                        modifier = Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH).fillMaxWidth(),
                        actions = actions,
                        preferences = preferences,
                    )
                }
            }
        } else {
            // Portrait tablets get the big logo; phones the compact one.
            val isLargeHero = maxWidth >= 600.dp
            // Phones get one page: hero and controls share the height, and scrolling remains only
            // as a fallback for very small screens or large font sizes.
            FillingScrollColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                HomeHero(large = isLargeHero)
                HomeControls(
                    state = state,
                    optionsButton = { OptionsButton(isOptionsOpen, toggleOptions, it) },
                    modifier = Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH).fillMaxWidth(),
                    actions = actions,
                    preferences = preferences,
                )
            }
            if (isOptionsOpen) OptionsDialog(onClose = toggleOptions) { options(false) }
        }
    }
}

private val HOME_MAX_WIDTH = 1440.dp
private val HOME_CONTROLS_MAX_WIDTH = 480.dp

@Composable
private fun HomeHero(large: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (large) 12.dp else 8.dp),
    ) {
        Bunting(Modifier.widthIn(max = if (large) 520.dp else 400.dp))
        Box(Modifier.padding(bottom = 8.dp)) {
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
    }
}

@Composable
private fun HomeControls(
    state: GameState,
    optionsButton: @Composable (Modifier) -> Unit,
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
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PlayButtons(isPlayEnabled, actions)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MusicToggle(preferences, Modifier.weight(1f))
                    optionsButton(Modifier.weight(1f))
                }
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
                DemoNotice(state.isDemo, centered = true)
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
                .heightIn(min = 60.dp)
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
private fun MusicToggle(preferences: HomePreferences, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { preferences.onMusicEnabled(!preferences.isMusicEnabled) }
                .padding(start = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
