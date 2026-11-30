/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.turbodoodle.game.R
import com.turbodoodle.game.data.HighScoreRepository
import com.turbodoodle.game.data.HighScoreTable
import com.turbodoodle.game.game.*

@Composable
fun TurboDoodleApp(gameViewModel: GameViewModel) {
    val state by gameViewModel.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val musicPreferences = remember { context.getSharedPreferences("audio", 0) }
    val experiencePreferences = remember { context.getSharedPreferences("experience", 0) }
    val highScoreRepository = remember { HighScoreRepository(context) }
    var highScores by remember { mutableStateOf(highScoreRepository.load()) }
    var showHighScores by rememberSaveable { mutableStateOf(false) }
    var pendingHighScore by rememberSaveable { mutableStateOf<Int?>(null) }
    var handledSession by rememberSaveable { mutableLongStateOf(-1L) }
    var musicEnabled by remember { mutableStateOf(musicPreferences.getBoolean("music_enabled", true)) }
    var autoAdvanceSeconds by remember {
        mutableIntStateOf(experiencePreferences.getInt("auto_advance_seconds", 0).takeIf { it in setOf(0, 3, 5) } ?: 0)
    }
    val music = remember { GameMusicController(context) }
    val nav = rememberNavController()
    DisposableEffect(music) { onDispose { music.close() } }
    LaunchedEffect(
        state.route,
        state.phase,
        state.paused,
        state.sessionId,
        state.roundResults.size,
        musicEnabled,
    ) {
        music.update(state, musicEnabled)
    }
    LaunchedEffect(state.phase, state.sessionId) {
        if (state.phase == GamePhase.GameComplete && state.sessionId != handledSession) {
            val score = HighScoreTable.normalizedScore(state.roundResults)
            if (state.roundResults.size == state.totalRounds && HighScoreTable.qualifies(highScores, score)) {
                pendingHighScore = score
            } else handledSession = state.sessionId
        }
    }
    DisposableEffect(owner) {
        fun update() = gameViewModel.setResumed(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, _ -> update() }
        owner.lifecycle.addObserver(observer)
        update()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            gameViewModel.setResumed(false)
        }
    }
    LaunchedEffect(state.route) {
        if (nav.currentDestination?.route != state.route.name) {
            nav.navigate(state.route.name) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    var confirm by remember { mutableStateOf(false) }
    // Measured here rather than with BoxWithConstraints: subcomposing the NavHost would let the
    // route effect above run before the navigation graph exists.
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val wideDialogs =
        with(LocalDensity.current) {
            val width = rootSize.width.toDp()
            val height = rootSize.height.toDp()
            width >= 900.dp && height >= 560.dp && width > height
        }
    Surface(Modifier.fillMaxSize().onSizeChanged { rootSize = it }, color = MaterialTheme.colorScheme.background) {
        NavHost(nav, startDestination = AppRoute.Home.name, modifier = Modifier.safeDrawingPadding()) {
            composable(AppRoute.Home.name) {
                HomeScreen(
                    state,
                    gameViewModel::playAgain,
                    gameViewModel::help,
                    gameViewModel::about,
                    { showHighScores = true },
                    gameViewModel::setGuessTiming,
                    gameViewModel::setRoundDuration,
                    gameViewModel::setGameMode,
                    musicEnabled,
                    { enabled ->
                        musicEnabled = enabled
                        musicPreferences.edit { putBoolean("music_enabled", enabled) }
                    },
                    autoAdvanceSeconds,
                    { seconds ->
                        autoAdvanceSeconds = seconds
                        experiencePreferences.edit { putInt("auto_advance_seconds", seconds) }
                    },
                )
            }
            composable(AppRoute.Help.name) { HowToPlayScreen(state.demo, gameViewModel::home) }
            composable(AppRoute.About.name) { AboutScreen(gameViewModel::home) }
            composable(AppRoute.Game.name) {
                GameScreen(
                    gameViewModel,
                    highScores,
                    autoAdvanceSeconds,
                    onExit = { confirm = true },
                    onHighScores = { showHighScores = true },
                )
            }
        }
    }
    // Register after NavHost so Back always follows the session's explicit policy.
    BackHandler(state.route != AppRoute.Home) {
        if (state.route == AppRoute.Game) confirm = true else gameViewModel.home()
    }
    if (confirm)
        EndGameDialog(
            onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                gameViewModel.home()
            },
        )
    if (state.error != null) ModelErrorDialog(state, gameViewModel)
    pendingHighScore?.let { score ->
        HighScoreNameDialog(
            score,
            onSubmit = { name ->
                highScores = highScoreRepository.submit(name, score, HighScoreTable.details(state.roundResults))
                pendingHighScore = null
                handledSession = state.sessionId
                showHighScores = false
            },
            onSkip = {
                pendingHighScore = null
                handledSession = state.sessionId
            },
        )
    }
    if (showHighScores && pendingHighScore == null) {
        HighScoresDialog(highScores, twoColumns = wideDialogs) { showHighScores = false }
    }
}

@Composable
private fun EndGameDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.end_title)) },
        text = { Text(stringResource(R.string.end_body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.end_game)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.resume)) } },
    )
}

@Composable
private fun ModelErrorDialog(state: GameState, gameViewModel: GameViewModel) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.error_title)) },
        text = { Text(state.error.orEmpty()) },
        confirmButton = {
            Column {
                TextButton(onClick = gameViewModel::retry) { Text(stringResource(R.string.retry)) }
                if (state.allowDemo)
                    TextButton(onClick = gameViewModel::continueInDemo) {
                        Text(stringResource(R.string.continue_demo))
                    }
            }
        },
        dismissButton = { TextButton(onClick = gameViewModel::home) { Text(stringResource(R.string.home)) } },
    )
}

@Composable
private fun HomeScreen(
    state: GameState,
    onPlay: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    onHighScores: () -> Unit,
    onTiming: (Long, Long) -> Unit,
    onDuration: (Long) -> Unit,
    onMode: (GameMode) -> Unit,
    musicEnabled: Boolean,
    onMusicEnabled: (Boolean) -> Unit,
    autoAdvanceSeconds: Int,
    onAutoAdvance: (Int) -> Unit,
) {
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    val toggleOptions = { optionsOpen = !optionsOpen }
    val options: @Composable (Boolean) -> Unit = { twoColumns ->
        OptionsContent(state, onTiming, onDuration, onMode, autoAdvanceSeconds, onAutoAdvance, twoColumns)
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val expanded = maxWidth >= 840.dp && maxWidth > maxHeight
        if (expanded) {
            // Hero and controls each own half of a centred band and share one centre line.
            // Open options replace the hero, so the buttons never move.
            Row(
                Modifier.widthIn(max = HOME_MAX_WIDTH).fillMaxHeight().padding(horizontal = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(48.dp),
            ) {
                if (optionsOpen) OptionsPanel(toggleOptions, Modifier.weight(1f).fillMaxHeight()) { options(true) }
                else HomeHero(state, large = true, modifier = Modifier.weight(1f))
                FillingScrollColumn(
                    Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 28.dp),
                ) {
                    HomeControls(
                        state,
                        onPlay,
                        onHelp,
                        onAbout,
                        onHighScores,
                        musicEnabled,
                        onMusicEnabled,
                        { OptionsSettings(optionsOpen, toggleOptions, inlineContent = null) },
                        Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH).fillMaxWidth(),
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
                    state,
                    onPlay,
                    onHelp,
                    onAbout,
                    onHighScores,
                    musicEnabled,
                    onMusicEnabled,
                    { OptionsSettings(optionsOpen, toggleOptions) { options(false) } },
                    Modifier.widthIn(max = HOME_CONTROLS_MAX_WIDTH).fillMaxWidth(),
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
            stringResource(R.string.app_name),
            style =
                MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (large) 56.sp else 40.sp,
                    lineHeight = if (large) 62.sp else 46.sp,
                ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.tagline),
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
                stringResource(R.string.rounds_blurb, state.totalRounds),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun HomeControls(
    state: GameState,
    onPlay: () -> Unit,
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    onHighScores: () -> Unit,
    musicEnabled: Boolean,
    onMusicEnabled: (Boolean) -> Unit,
    options: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier,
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
                onClick = onPlay,
                enabled = !state.loading && state.error == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("play"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.play), style = MaterialTheme.typography.titleMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onHelp,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.how_to_play), textAlign = TextAlign.Center)
                }
                OutlinedButton(
                    onClick = onHighScores,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("high_scores"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.high_scores), textAlign = TextAlign.Center)
                }
            }
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { onMusicEnabled(!musicEnabled) }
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
                        checked = musicEnabled,
                        onCheckedChange = onMusicEnabled,
                        modifier = Modifier.testTag("music_toggle"),
                    )
                }
            }
            options()
            if (state.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onAbout, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("about")) {
                Text(stringResource(R.string.about), textAlign = TextAlign.Center)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CapabilityNote(state.demo, centered = true)
            Text(
                stringResource(R.string.offline_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun CapabilityNote(demo: Boolean, centered: Boolean = false) {
    Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            stringResource(if (demo) R.string.demo_notice else R.string.real_notice),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
        Text(
            stringResource(R.string.writing_inactive),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DoodleMark(modifier: Modifier) {
    Surface(
        modifier.rotate(-8f),
        shape = RoundedCornerShape(28.dp),
        color = colorResource(R.color.icon_background),
    ) {
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().scale(1.35f),
        )
    }
}
