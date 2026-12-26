/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.HighScoreTable
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.game.Badge
import de.koehlerspeyer.games.kritzelguess.game.BadgeLevel
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameMode
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.PlayerSetup
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.multiplayer.MultiplayerSettings
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.multiplayer.LobbyRole
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// The Galaxy S25 at its default display size: 1080 × 2340 px at 480 dpi is 360 × 780 dp, and the status bar (34.3 dp)
// and three-button navigation bar (48 dp) leave 697.7 dp.
private val S25_VIEWPORT = DpSize(width = 360.dp, height = 697.dp)

/** Checks the S25 title screens and tablet options in every language. */
@OptIn(ExperimentalTestApi::class)
class PhoneFitLayoutTest {
    @get:Rule val compose = createComposeRule()

    private var shown by mutableStateOf<FitCase?>(null)

    @Test
    fun titleScreensFitTheS25() {
        lateinit var density: Density
        compose.setContent {
            density = LocalDensity.current
            shown?.let { case ->
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(S25_VIEWPORT) then
                        DeviceConfigurationOverride.FontScale(1f) then
                        DeviceConfigurationOverride.Locales(LocaleList(case.locale)),
                ) {
                    KritzelGuessTheme { key(case) { case.screen.content() } }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locales = context.resources.getStringArray(R.array.supported_language_tags)
        val overflows =
            locales
                .flatMap { locale -> FitScreen.entries.map { FitCase(locale = locale, screen = it) } }
                .mapNotNull { case ->
                    shown = case
                    compose.waitForIdle()
                    if (case.screen == FitScreen.HOME_OPTIONS || case.screen == FitScreen.HOME_OPTIONS_NO_VOICE) {
                        compose.onNodeWithTag("options_button").performClick()
                        compose.onNodeWithTag("close_options").assertIsDisplayed()
                    }
                    val overflow = with(density) { scrollRange().toDp() }
                    "$case scrolls by $overflow".takeIf { overflow > 0.dp }
                }
        assertTrue(overflows.joinToString(separator = "\n", prefix = "\n"), overflows.isEmpty())
    }

    @Test
    fun lobbyHeadingsAreNeverCut() {
        var case by mutableStateOf(HeadingCase("en", width = 360.dp, fontScale = 1f))
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width = case.width, height = S25_VIEWPORT.height)) then
                    DeviceConfigurationOverride.FontScale(case.fontScale) then
                    DeviceConfigurationOverride.Locales(LocaleList(case.locale)),
            ) {
                KritzelGuessTheme { key(case) { FitGroupLobby(LobbyRole.HOST, guests = SeatStatus.WAITING) } }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cases =
            context.resources.getStringArray(R.array.supported_language_tags).flatMap { tag ->
                listOf(360.dp, 220.dp).flatMap { width ->
                    listOf(1f, 2f).map { HeadingCase(tag, width = width, fontScale = it) }
                }
            }
        val problems = cases.flatMap { next ->
            compose.runOnIdle { case = next }
            val layouts = compose.textLayouts(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
            assertTrue("$next The title and the lobby name are headings", layouts.size >= 2)
            val name = compose.onNodeWithTag("multiplayer_rules_name", useUnmergedTree = true).fetchSemanticsNode()
            val edit = compose.onNodeWithTag("multiplayer_settings_edit").fetchSemanticsNode()
            // Beside the button the name keeps to one line; the button moves below a name that needs more room.
            val line = with(layouts.first().layoutInput.density) { NAME_LINE_HEIGHT.toPx() }
            // Position and size ignore the scroll viewport, which can hide the whole card.
            val isBeside = edit.positionInRoot.y < name.positionInRoot.y + name.size.height
            val isSqueezed = isBeside && name.size.height > line * 1.5f
            val broken =
                layouts.mapNotNull { it.brokenWord(Locale.forLanguageTag(next.locale)) }.takeIf { next.hasRoomForWords }
            layouts.filter { it.isCut() }.map { "$next ${it.layoutInput.text} is cut off" } +
                broken.orEmpty().map { "$next A heading breaks a word after $it" } +
                listOfNotNull("$next The button squeezes the game name".takeIf { isSqueezed })
        }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    @Test
    fun restoredSetupWaitsForModel() {
        var isLoading by mutableStateOf(true)
        compose.setContent {
            KritzelGuessTheme {
                FitSetup(GameFormat.ALL_YOU_CAN_DRAW, GameMode.EASY, isLoading = isLoading)
            }
        }
        compose.onNodeWithTag("mode_difficult").performClick()
        compose.onNodeWithTag("confirm_difficulty").assertIsNotEnabled()
        compose.runOnIdle { isLoading = false }
        compose.onNodeWithTag("confirm_difficulty").assertIsEnabled()
        compose.onNodeWithTag("mode_difficult").assertIsSelected()
    }

    @Test
    fun tabletOptionsKeepWordsTogether() {
        var width by mutableStateOf(848.dp)
        var language by mutableStateOf("de")
        var delay by mutableStateOf(DEFAULT_AUTO_ADVANCE_SECONDS)
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width, 620.dp)) then
                    DeviceConfigurationOverride.FontScale(1f) then
                    DeviceConfigurationOverride.Locales(LocaleList(language)),
            ) {
                KritzelGuessTheme { FitHome(GameState(isLoading = false), timePercent = 175, delay = delay) }
            }
        }
        compose.onNodeWithTag("options_button").performClick()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val problems =
            context.resources.getStringArray(R.array.supported_language_tags).flatMap { tag ->
                listOf(848.dp, 1115.dp, 1280.dp).flatMap { size ->
                    compose.runOnIdle {
                        width = size
                        language = tag
                    }
                    compose.onNodeWithTag("auto_advance_0").assertIsDisplayed()
                    listOf(0, DEFAULT_AUTO_ADVANCE_SECONDS).flatMap { seconds ->
                        compose.runOnIdle { delay = seconds }
                        compose.brokenWords(Locale.forLanguageTag(tag)).map {
                            "[$tag $size $seconds] $it breaks a word"
                        }
                    }
                }
            }
        assertTrue(problems.joinToString(separator = "\n", prefix = "\n"), problems.isEmpty())
    }

    private fun scrollRange(): Float {
        val axis = SemanticsProperties.VerticalScrollAxisRange
        return compose.onAllNodes(SemanticsMatcher.keyIsDefined(axis)).fetchSemanticsNodes().maxOfOrNull {
            it.config[axis].maxValue()
        } ?: 0f
    }
}

private val NAME_LINE_HEIGHT = 24.sp

private data class HeadingCase(val locale: String, val width: Dp, val fontScale: Float) {
    // Doubled text leaves no readable size at which a long word still fits a very narrow window.
    val hasRoomForWords
        get() = width >= S25_VIEWPORT.width || fontScale <= 1f
}

private data class FitCase(val locale: String, val screen: FitScreen) {
    override fun toString() = "${screen.name.lowercase()} [$locale]"
}

private enum class FitScreen(val content: @Composable () -> Unit) {
    PROFILE_SETUP({
        // The viewport already excludes the system bars.
        Box(Modifier.consumeWindowInsets(WindowInsets.safeDrawing)) {
            ProfileSetupScreen(PlayerProfile(name = "", symbol = PlayerSymbol.HAT)) {}
        }
    }),
    HOME_OPTIONS({ FitHome(GameState(isLoading = false, isDemo = false)) }),
    // Reading aloud is on, but the language has no voice: the options also offer a download.
    HOME_OPTIONS_NO_VOICE({
        CompositionLocalProvider(LocalPromptVoice provides PromptVoice(FakePromptSpeaker(VoiceStatus.MISSING))) {
            FitHome(GameState(isLoading = false, isDemo = false))
        }
    }),
    SETUP_POINTS({ FitSetup(GameFormat.POINTS_CHALLENGE, GameMode.INCREASING) }),
    SETUP_STREAK({ FitSetup(GameFormat.ALL_YOU_CAN_DRAW, GameMode.DIFFICULT) }),
    SETUP_GUESTS({ FitSetup(GameFormat.POINTS_CHALLENGE, GameMode.RANDOM, count = 2) }),
    SETUP_FOUR({ FitSetup(GameFormat.POINTS_CHALLENGE, GameMode.INCREASING, count = 4) }),
    STREAK_SCORES({
        HighScoresDialog(
            entries =
                HighScoreTable.streakStarterEntries(List(HighScoreTable.MAX_ENTRIES) { "Mia" }, DrawingDifficulty.EASY),
            legacyEntries = emptyList(),
            streakMode = GameMode.EASY,
            onClose = {},
        )
    }),
    LOBBY_SETTINGS({ SettingsDialog(MultiplayerSettings(), onSettings = {}, onDone = {}) }),
    HOME_POINTS({ FitHome(GameState(isLoading = false, isDemo = false)) }),
    HOME_NEW_BADGES({ FitHome(GameState(isLoading = false, isDemo = false), stats = NEW_BADGES) }),
    // Debug builds offer the picture journey beside playing together, in the same row.
    HOME_JOURNEY({ FitHome(GameState(isLoading = false, isDemo = false), stats = NEW_BADGES, onJourney = {}) }),
    HOME_JOURNEY_STREAK({ FitHome(streak(GameMode.DIFFICULT), onJourney = {}) }),
    HOME_STREAK_EASY({ FitHome(streak(GameMode.EASY)) }),
    HOME_STREAK_MEDIUM({ FitHome(streak(GameMode.MEDIUM)) }),
    HOME_STREAK_DIFFICULT({ FitHome(streak(GameMode.DIFFICULT)) }),
    HELP_POINTS({ HowToPlayScreen(isDemo = false, isAllYouCanDraw = false, onBack = {}) }),
    HELP_STREAK({ HowToPlayScreen(isDemo = false, isAllYouCanDraw = true, onBack = {}) }),
    ABOUT({ AboutScreen(onBack = {}) }),
    LOBBY_ALONE({ FitSoloLobby() }),
    LOBBY_NEARBY({ FitSoloLobby(found = 3) }),
    LOBBY_HOST({ FitGroupLobby(LobbyRole.HOST, guests = SeatStatus.WAITING) }),
    LOBBY_HOST_STREAK({ FitGroupLobby(LobbyRole.HOST, guests = SeatStatus.READY, GameFormat.ALL_YOU_CAN_DRAW) }),
    LOBBY_HOST_MISMATCH({
        FitGroupLobby(LobbyRole.HOST, guests = SeatStatus.INCOMPATIBLE, GameFormat.ALL_YOU_CAN_DRAW)
    }),
    LOBBY_HOST_OFFLINE({ FitGroupLobby(LobbyRole.HOST, guests = SeatStatus.OFFLINE, GameFormat.ALL_YOU_CAN_DRAW) }),
    LOBBY_GUEST({ FitGroupLobby(LobbyRole.GUEST, guests = SeatStatus.READY) }),
    LOBBY_GUEST_STREAK({ FitGroupLobby(LobbyRole.GUEST, guests = SeatStatus.WAITING, GameFormat.ALL_YOU_CAN_DRAW) }),
}

@Composable
private fun FitSetup(format: GameFormat, mode: GameMode, count: Int = 1, isLoading: Boolean = false) {
    PlayerSetupDialog(
        initial = PlayerSetup(count),
        playerOne = PlayerProfile(name = "Maximilian", symbol = PlayerSymbol.STAG),
        game = GameState(format = format, gameMode = mode, isLoading = isLoading).localGameChoice(timePercent = 25),
        onConfirm = { _, _ -> },
        onDismiss = {},
    )
}

private fun streak(mode: GameMode) =
    GameState(isLoading = false, isDemo = false, format = GameFormat.ALL_YOU_CAN_DRAW, gameMode = mode)

// Two unseen badges put the dot on Player 1's symbol; a long name fills the row beside it.
private val NEW_BADGES =
    PlayerStats(
        badges = mapOf(Badge.FIRST_DOODLE to 1, Badge.LIGHTNING to 1),
        unseen =
            listOf(BadgeLevel(badge = Badge.FIRST_DOODLE, level = 1), BadgeLevel(badge = Badge.LIGHTNING, level = 1)),
    )

@Composable
private fun FitHome(
    state: GameState,
    stats: PlayerStats = PlayerStats(),
    timePercent: Int = 100,
    delay: Int = DEFAULT_AUTO_ADVANCE_SECONDS,
    onJourney: (() -> Unit)? = null,
) {
    HomeScreen(
        state = state,
        actions = HomeActions(onPlay = {}, onHelp = {}, onAbout = {}, onHighScores = {}, onJourney = onJourney),
        preferences =
            HomePreferences(
                onFormat = {},
                timePercent = timePercent,
                onTimePercent = {},
                isMusicEnabled = true,
                onMusicEnabled = {},
                autoAdvanceSeconds = delay,
                onAutoAdvance = {},
                profile = PlayerProfile(name = "Maximilian", symbol = PlayerSymbol.STAG),
                stats = stats,
            ),
    )
}
