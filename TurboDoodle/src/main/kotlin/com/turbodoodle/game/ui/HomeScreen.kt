/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.turbodoodle.game.R
import com.turbodoodle.game.game.GameState

private const val DOODLE_TILT_DEGREES = -8f
private const val DOODLE_MARK_SCALE = 1.35f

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
        DoodleMark(Modifier.padding(bottom = 12.dp).size(if (large) 152.dp else 108.dp))
        Text(
            text = stringResource(R.string.app_name),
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
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text(
                text = stringResource(R.string.rounds_blurb, state.totalRounds),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelMedium,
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
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = actions.onPlay,
                enabled = !state.isLoading && state.error == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("play"),
                shape = MaterialTheme.shapes.medium,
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
                ) {
                    Text(stringResource(R.string.how_to_play), textAlign = TextAlign.Center)
                }
                OutlinedButton(
                    onClick = actions.onHighScores,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("high_scores"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.high_scores), textAlign = TextAlign.Center)
                }
            }
            MusicToggle(preferences)
            options()
            if (state.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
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

@Composable
private fun DoodleMark(modifier: Modifier) {
    Surface(
        modifier.rotate(DOODLE_TILT_DEGREES),
        shape = RoundedCornerShape(28.dp),
        color = colorResource(R.color.icon_background),
    ) {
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
