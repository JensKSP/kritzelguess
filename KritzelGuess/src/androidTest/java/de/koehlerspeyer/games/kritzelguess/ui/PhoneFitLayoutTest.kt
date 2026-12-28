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
import de.koehlerspeyer.games.kritzelguess.ui.campaign.farmProgress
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
                    val overflow = with(density) { scrollRange().toDp() }
                    val problems =
                        listOfNotNull("scrolls by $overflow".takeIf { overflow > 0.dp }) +
                            if (case.screen.name.startsWith("HOME")) wordProblems(case.locale) else emptyList()
                    problems.joinToString(prefix = "$case ").takeIf { problems.isNotEmpty() }
                }
        assertTrue(overflows.joinToString(separator = "\n", prefix = "\n"), overflows.isEmpty())
    }

    // Home is the first thing a child sees, so its words stay whole.
    private fun wordProblems(language: String) =
        compose.textLayouts().filter { it.isCut() }.map { "cuts ${it.layoutInput.text}" } +
            compose.brokenWords(Locale.forLanguageTag(language)).map { "breaks a word after $it" }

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
                FitSetup(QuickGame.STREAK, GameMode.EASY, isLoading = isLoading)
            }
        }
        compose.onNodeWithTag("mode_difficult").performClick()
        compose.onNodeWithTag("confirm_difficulty").assertIsNotEnabled()
        compose.runOnIdle { isLoading = false }
        compose.onNodeWithTag("confirm_difficulty").assertIsEnabled()
        compose.onNodeWithTag("mode_difficult").assertIsSelected()
    }

    @Test
    fun widePagesFitInEveryLanguage() {
        var case by mutableStateOf(WideCase("en", DpSize(width = 848.dp, height = 480.dp), HomePage.START))
        lateinit var density: Density
        compose.setContent {
            density = LocalDensity.current
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(case.size) then
                    DeviceConfigurationOverride.FontScale(1f) then
                    DeviceConfigurationOverride.Locales(LocaleList(case.locale)),
            ) {
                key(case) { FitHome(page = case.page, journey = LaterJourney, timePercent = 175) }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val problems =
            context.resources.getStringArray(R.array.supported_language_tags).flatMap { tag ->
                WIDE_SIZES.flatMap { size ->
                    HomePage.entries.flatMap { page ->
                        compose.runOnIdle { case = WideCase(tag, size, page) }
                        val overflow = with(density) { scrollRange().toDp() }
                        (listOfNotNull("scrolls by $overflow".takeIf { overflow > 0.dp }) + wordProblems(tag)).map {
                            "$case $it"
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

// A small tablet, the Honor tablet and a desktop window.
private val WIDE_SIZES =
    listOf(
        DpSize(width = 848.dp, height = 620.dp),
        DpSize(width = 1115.dp, height = 660.dp),
        DpSize(width = 1280.dp, height = 752.dp),
    )

private data class WideCase(val locale: String, val size: DpSize, val page: HomePage)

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
    HOME_OPTIONS({ FitHome(page = HomePage.OPTIONS, journey = LaterJourney) }),
    HOME_OPTIONS_STORE({ FitHome(page = HomePage.OPTIONS) }),
    // Reading aloud is on, but the language has no voice: the options also offer a download.
    HOME_OPTIONS_NO_VOICE({
        CompositionLocalProvider(LocalPromptVoice provides PromptVoice(FakePromptSpeaker(VoiceStatus.MISSING))) {
            FitHome(page = HomePage.OPTIONS, journey = LaterJourney)
        }
    }),
    SETUP_POINTS({ FitSetup(QuickGame.POINTS, GameMode.INCREASING) }),
    SETUP_STREAK({ FitSetup(QuickGame.STREAK, GameMode.DIFFICULT) }),
    SETUP_GUESTS({ FitSetup(QuickGame.TURNS, GameMode.RANDOM, count = 2) }),
    SETUP_FOUR({ FitSetup(QuickGame.TURNS, GameMode.INCREASING, count = 4) }),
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
    HOME({ FitHome(stats = NEW_BADGES) }),
    HOME_LATER({ FitHome(journey = LaterJourney) }),
    HOME_LOADING({ FitHome(journey = LaterJourney, isLoading = true) }),
    HOME_QUICK_GAMES({ FitHome(page = HomePage.QUICK_GAME) }),
    HOME_QUICK_GAMES_LOADING({ FitHome(page = HomePage.QUICK_GAME, isLoading = true) }),
    HOME_SCORES({
        HighScoresDialog(
            entries = HighScoreTable.starterEntries(List(HighScoreTable.MAX_ENTRIES) { "Mia" }),
            legacyEntries = emptyList(),
            formats = ScoreFormats(isEnabled = true, onFormat = {}),
            onClose = {},
        )
    }),
    HOME_STREAK_SCORES({
        HighScoresDialog(
            entries =
                HighScoreTable.streakStarterEntries(List(HighScoreTable.MAX_ENTRIES) { "Mia" }, DrawingDifficulty.EASY),
            legacyEntries = emptyList(),
            streakMode = GameMode.EASY,
            formats = ScoreFormats(isEnabled = true, onFormat = {}),
            onClose = {},
        )
    }),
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
private fun FitSetup(game: QuickGame, mode: GameMode, count: Int = 1, isLoading: Boolean = false) {
    val state = GameState(format = game.format, gameMode = mode, isLoading = isLoading)
    PlayerSetupDialog(
        initial = PlayerSetup(count),
        playerOne = PlayerProfile(name = "Maximilian", symbol = PlayerSymbol.STAG),
        game = state.localGameChoice(timePercent = 25, game = game),
        onConfirm = { _, _ -> },
        onDismiss = {},
    )
}

// Two unseen badges put the dot on Player 1's symbol; a long name fills the row beside it.
private val NEW_BADGES =
    PlayerStats(
        badges = mapOf(Badge.FIRST_DOODLE to 1, Badge.LIGHTNING to 1),
        unseen =
            listOf(BadgeLevel(badge = Badge.FIRST_DOODLE, level = 1), BadgeLevel(badge = Badge.LIGHTNING, level = 1)),
    )

private val LaterJourney = HomeJourney(progress = farmProgress(finished = 4))

@Composable
private fun FitHome(
    page: HomePage = HomePage.START,
    journey: HomeJourney = HomeJourney(),
    isLoading: Boolean = false,
    stats: PlayerStats = PlayerStats(),
    timePercent: Int = 100,
) {
    HomeStage(
        state = GameState(isLoading = isLoading, isDemo = false),
        actions = HomeActions(onQuickGame = {}, onHelp = {}, onAbout = {}, onHighScores = {}, journey = journey),
        preferences = homePreferences().copy(timePercent = timePercent, stats = stats),
        firstPage = page,
    )
}
