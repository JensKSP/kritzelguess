/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

@Composable
internal fun HomeScreen(
    state: GameState,
    actions: HomeActions,
    preferences: HomePreferences,
) {
    var isOptionsOpen by rememberSaveable { mutableStateOf(false) }
    val toggleOptions = { isOptionsOpen = !isOptionsOpen }
    val options: @Composable (Boolean) -> Unit = { twoColumns ->
        OptionsContent(state = state, twoColumns = twoColumns, preferences = preferences)
    }
    val selector: @Composable () -> Unit = { FormatSelector(state, preferences) }
    val buttons: @Composable () -> Unit = {
        HomeMenuButtons(
            state = state,
            optionsButton = { OptionsButton(isOptionsOpen, toggleOptions, it) },
            actions = actions,
            preferences = preferences,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val isExpanded = maxWidth >= 840.dp && maxWidth > maxHeight
        // Desktop windows and big tablets get a bigger logo instead of a phone-sized one in a wide field.
        val heroSize = if (maxWidth >= 1100.dp && maxHeight >= 680.dp) HeroSize.Huge else HeroSize.Large
        if (isExpanded) {
            Row(
                Modifier.widthIn(max = HOME_MAX_WIDTH).fillMaxHeight().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(48.dp),
            ) {
                HomeHeroOrOptions(
                    isOptionsOpen = isOptionsOpen,
                    onClose = toggleOptions,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    heroSize = heroSize,
                    options = options,
                )
                FillingScrollColumn(
                    Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 28.dp),
                ) {
                    HomeControls(selector, buttons)
                }
            }
        } else {
            PortraitHome(
                largeHero = maxWidth >= 600.dp,
                compact = state.isAllYouCanDraw && maxWidth < 600.dp && maxHeight < 840.dp,
                selector = selector,
                buttons = buttons,
            )
        }
        if (isOptionsOpen && !isExpanded) {
            OptionsDialog(onClose = toggleOptions, isCrowded = isVoiceMissing(preferences)) { options(false) }
        }
    }
}

@Composable
private fun HomeHeroOrOptions(
    isOptionsOpen: Boolean,
    onClose: () -> Unit,
    modifier: Modifier,
    heroSize: HeroSize,
    options: @Composable (Boolean) -> Unit,
) {
    if (isOptionsOpen) {
        OptionsPanel(onClose = onClose, modifier = modifier) { options(true) }
    } else {
        HomeHero(size = heroSize, modifier = modifier)
    }
}

@Composable
private fun PortraitHome(
    largeHero: Boolean,
    compact: Boolean,
    selector: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    FillingScrollColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        if (compact) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Bunting(Modifier.widthIn(max = 400.dp))
                CompactHomeTitle()
            }
        } else {
            HomeHero(size = if (largeHero) HeroSize.Large else HeroSize.Small)
        }
        HomeControls(selector, buttons, compact)
    }
}

private val HOME_MAX_WIDTH = 1440.dp
private val HOME_CONTROLS_MAX_WIDTH = 480.dp

@Composable
private fun HomeControls(selector: @Composable () -> Unit, buttons: @Composable () -> Unit, compact: Boolean = false) {
    Surface(
        modifier =
            Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH)
                .fillMaxWidth()
                .comicShadow(MaterialTheme.shapes.extraLarge, LocalDoodlePalette.current.shadow, 6.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
            Column(
                Modifier.padding(horizontal = if (compact) 12.dp else 20.dp, vertical = if (compact) 12.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
            ) {
                selector()
                buttons()
            }
        }
    }
}

@Composable
private fun HomeMenuButtons(
    state: GameState,
    optionsButton: @Composable (Modifier) -> Unit,
    actions: HomeActions,
    preferences: HomePreferences,
) {
    PlayButtons(!state.isLoading && state.error == null, actions)
    // Loden green, like the jackets at a village fair: the way to play with others.
    Button(
        onClick = actions.onTogether,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("play_together"),
        shape = MaterialTheme.shapes.medium,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
        border = inkBorder(),
    ) {
        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.mp_play_together), Modifier.padding(start = 8.dp))
    }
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
    // Player 1 shares the About row, so Home keeps its height and still fits a phone without scrolling.
    ProfileAboutRow(
        // Like Play: while recognition loads a game may be starting, and it keeps the name it started with.
        profile = {
            HomeProfileButton(
                profile = preferences.profile,
                hasNewBadges = preferences.stats.unseen.isNotEmpty(),
                onClick = actions.onProfile,
                enabled = !state.isLoading,
            )
        },
        about = {
            TextButton(onClick = actions.onAbout, modifier = Modifier.heightIn(min = 48.dp).testTag("about")) {
                Text(stringResource(R.string.about), textAlign = TextAlign.Center)
            }
        },
    )
    DemoNotice(state.isDemo, centered = true)
}

@Composable
private fun FormatSelector(state: GameState, preferences: HomePreferences) {
    val labels =
        GameFormat.entries.associateWith { format ->
            stringResource(
                if (format == GameFormat.ALL_YOU_CAN_DRAW) R.string.all_you_can_draw else R.string.points_challenge,
            )
        }
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val chip: @Composable (GameFormat, Modifier) -> Unit = { format, modifier ->
        FilterChip(
            selected = state.format == format,
            onClick = { preferences.onFormat(format) },
            enabled = !state.isLoading,
            label = {
                Text(
                    text = labels.getValue(format),
                    maxLines = 1,
                    autoSize =
                        TextAutoSize.StepBased(minFontSize = FORMAT_LABEL_MIN_SIZE, maxFontSize = style.fontSize),
                )
            },
            modifier = modifier,
        )
    }
    BoxWithConstraints {
        // Both formats share one row so the home screen fits short phones such as the Galaxy S25; long labels shrink
        // a little. When even the smallest labels do not fit, for example with large system fonts, the chips wrap.
        fun chipWidth(label: String, fontSize: TextUnit) =
            measurer.measure(text = label, style = style.copy(fontSize = fontSize), maxLines = 1).size.width +
                with(density) { FORMAT_CHIP_INSET.roundToPx() }
        val spacing = with(density) { FORMAT_CHIP_SPACING.roundToPx() } * (labels.size - 1)
        if (labels.values.sumOf { chipWidth(it, FORMAT_LABEL_MIN_SIZE) } + spacing <= constraints.maxWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(FORMAT_CHIP_SPACING)) {
                // Weighting by natural width keeps labels that fit at full size and shrinks long ones evenly.
                labels.forEach { (format, label) ->
                    chip(format, Modifier.weight(chipWidth(label, style.fontSize).toFloat(), fill = false))
                }
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FORMAT_CHIP_SPACING)) {
                labels.keys.forEach { chip(it, Modifier) }
            }
        }
    }
    if (state.isAllYouCanDraw) {
        DifficultySelector(state, preferences.onMode)
        Text(stringResource(R.string.streak_rules), style = MaterialTheme.typography.bodySmall)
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

// Material's filter chip pads a label without icons by 16 dp on each side.
private val FORMAT_CHIP_INSET = 32.dp
private val FORMAT_CHIP_SPACING = 8.dp
private val FORMAT_LABEL_MIN_SIZE = 11.sp

// Material's switch track is 52 dp wide; the label keeps 8 dp from it.
private val SWITCH_SPACE = 60.dp
private val MUSIC_LABEL_MIN_SIZE = 10.sp

@Composable
private fun MusicToggle(preferences: HomePreferences, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.music)
    val style = MaterialTheme.typography.titleSmall
    val measurer = rememberTextMeasurer()
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { preferences.onMusicEnabled(!preferences.isMusicEnabled) }
                .padding(start = 14.dp, end = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Longer words such as Musique shrink beside the switch instead of breaking mid-word. When even the
            // smallest size does not fit, for example on narrow screens or with large system fonts, the switch
            // moves below the label.
            val smallest =
                measurer.measure(text = label, style = style.copy(fontSize = MUSIC_LABEL_MIN_SIZE), maxLines = 1)
            val besideSwitch = constraints.maxWidth - with(LocalDensity.current) { SWITCH_SPACE.roundToPx() }
            if (smallest.size.width <= besideSwitch) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OneLineMusicLabel(label, style, Modifier.weight(1f))
                    MusicSwitch(preferences)
                }
            } else {
                Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OneLineMusicLabel(label, style)
                    MusicSwitch(preferences)
                }
            }
        }
    }
}

@Composable
private fun OneLineMusicLabel(label: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text = label,
        modifier = modifier,
        style = style,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = MUSIC_LABEL_MIN_SIZE, maxFontSize = style.fontSize),
    )
}

@Composable
private fun MusicSwitch(preferences: HomePreferences) {
    Switch(
        checked = preferences.isMusicEnabled,
        onCheckedChange = preferences.onMusicEnabled,
        modifier = Modifier.testTag("music_toggle"),
    )
}
