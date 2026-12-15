/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.content.res.Configuration
import android.provider.Settings
import android.view.WindowInsets
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import androidx.test.espresso.Espresso.closeSoftKeyboard
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import de.koehlerspeyer.games.kritzelguess.game.GameFormat
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.symbolLabel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The first start asks for Player 1's profile; the profile page edits it, and every local game starts with it. */
class ProfileSetupTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun viewModel() = ViewModelProvider(compose.activity)[GameViewModel::class.java]

    private fun repository() = PlayerRepository(compose.activity)

    @Before
    fun startFresh() {
        clearProfile()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
    }

    @After
    fun restore() {
        compose.runOnIdle {
            viewModel().home()
            viewModel().setFormat(GameFormat.POINTS_CHALLENGE)
        }
        clearProfile()
        KritzelGuessTestRunner.confirmProfile(compose.activity)
    }

    private fun clearProfile() {
        compose.activity.getSharedPreferences(PlayerRepository.PREFERENCES_NAME, 0).edit(commit = true) { clear() }
        compose.activity.getSharedPreferences(PlayerRepository.PROFILE_PREFERENCES_NAME, 0).edit(commit = true) {
            clear()
        }
    }

    @Test
    fun profileUsesSafeArea() {
        val root = compose.onRoot().fetchSemanticsNode().boundsInWindow
        val profile = compose.onNodeWithTag("profile_setup").fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val decor = compose.activity.window.decorView
            val types = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()
            val insets = decor.rootWindowInsets.getInsets(types)
            val width = decor.width.toFloat()
            val height = decor.height.toFloat()
            assertEquals(Rect(left = 0f, top = 0f, right = width, bottom = height), root)
            assertEquals(
                Rect(
                    left = insets.left.toFloat(),
                    top = insets.top.toFloat(),
                    right = width - insets.right,
                    bottom = height - insets.bottom,
                ),
                profile,
            )
        }
    }

    @Test
    fun profileResizesForKeyboard() {
        val activity = compose.activity
        assumeTrue(
            "Requires an on-screen keyboard",
            activity.resources.configuration.keyboard == Configuration.KEYBOARD_NOKEYS ||
                Settings.Secure.getInt(activity.contentResolver, "show_ime_with_hard_keyboard", 0) == 1,
        )
        val profile = compose.onNodeWithTag("profile_setup")
        val initialBottom = profile.fetchSemanticsNode().boundsInWindow.bottom
        compose.onNodeWithTag("profile_name").performScrollTo().performClick()
        try {
            val ime = WindowInsets.Type.ime()
            val decor = compose.runOnIdle { activity.window.decorView }
            compose.waitUntil(10_000) {
                compose.runOnUiThread { decor.rootWindowInsets.isVisible(ime) }
            }
            // A floating keyboard can leave the bottom safe area unchanged.
            val expectedBottom = compose.runOnIdle {
                val imeTop = decor.height.toFloat() - decor.rootWindowInsets.getInsets(ime).bottom
                minOf(a = initialBottom, b = imeTop)
            }
            compose.waitUntil(10_000) {
                profile.fetchSemanticsNode().boundsInWindow.bottom == expectedBottom
            }
        } finally {
            closeSoftKeyboard()
        }
    }

    @Test
    fun firstStartAsksForNameAndSymbol() {
        compose.onNodeWithTag("profile_setup").assertExists()
        compose.onNodeWithTag("play").assertDoesNotExist()
        compose.onNodeWithTag("profile_name").performTextReplacement("   ")
        compose.onNodeWithTag("profile_confirm").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("profile_name").performTextReplacement("Mia")
        compose.onNodeWithTag("symbol_stag").performScrollTo().performClick()
        // Rotation keeps the unsaved choice.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("profile_name").assertTextContains("Mia")
        compose.onNodeWithTag("symbol_stag").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("profile_confirm").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("profile_button").performScrollTo().assertTextContains("Mia")
        assertTrue(repository().isProfileConfirmed())
        assertEquals(PlayerProfile("Mia", PlayerSymbol.STAG), repository().profile())
        // The page never comes back once the profile is saved.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("profile_setup").assertDoesNotExist()
        compose.onNodeWithTag("profile_button").performScrollTo().assertTextContains("Mia")
    }

    @Test
    fun profilePageEditsTheProfile() {
        compose.runOnIdle { repository().saveProfile(PlayerProfile("Mia", PlayerSymbol.TREE)) }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("profile_button").performScrollTo().performClick()
        compose.onNodeWithTag("profile_page_name").assertTextContains("Mia")
        compose.onNodeWithTag("profile_edit").performClick()
        compose.onNodeWithTag("profile_name").performTextReplacement("Ben")
        compose.tapDialogButton(hasText(compose.activity.getString(R.string.cancel_player_setup)))
        compose.onNodeWithTag("profile_page_name").assertTextContains("Mia")
        compose.onNodeWithTag("profile_edit").performClick()
        compose.onNodeWithTag("profile_name").assertTextContains("Mia").performTextReplacement("Ben")
        compose.onNodeWithTag("symbol_heart").performScrollTo().performClick()
        compose.tapDialogButton(hasTestTag("profile_save"))
        compose.onNodeWithTag("profile_page_name").assertTextContains("Ben")
        assertEquals(PlayerProfile("Ben", PlayerSymbol.HEART), repository().profile())
        compose.tapPageBack()
        compose.onNodeWithTag("profile_button").performScrollTo().assertTextContains("Ben")
    }

    @Test
    fun otherWindowsRestartTheEdit() {
        compose.runOnIdle { repository().saveProfile(PlayerProfile("Mia", PlayerSymbol.TREE)) }
        compose.activityRule.scenario.recreate()
        val tree = compose.activity.getString(symbolLabel(PlayerSymbol.TREE))
        // TalkBack hears the symbol beside the name.
        compose.onNodeWithTag("profile_button").performScrollTo().assert(hasContentDescription(tree)).performClick()
        compose.onNodeWithTag("profile_edit").performClick()
        compose.onNodeWithTag("symbol_heart").performScrollTo().performClick()
        // Another window renames the player while this one still edits the old profile.
        compose.runOnIdle { repository().saveProfile(PlayerProfile("Ben", PlayerSymbol.TREE)) }
        compose.onNodeWithTag("profile_name").assertTextContains("Ben")
        compose.onNodeWithTag("symbol_tree").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("symbol_stag").performScrollTo().performClick()
        compose.tapDialogButton(hasTestTag("profile_save"))
        assertEquals(PlayerProfile("Ben", PlayerSymbol.STAG), repository().profile())
    }

    @Test
    fun gamesStartWithTheProfile() {
        compose.runOnIdle {
            repository().saveProfile(PlayerProfile("Mia", PlayerSymbol.EDELWEISS))
            viewModel().setFormat(GameFormat.POINTS_CHALLENGE)
        }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
        // Points challenge shows Player 1 fixed and asks only for guests.
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("player_profile").assertTextContains("Mia", substring = true)
        compose.onNodeWithTag("player_name_0").assertDoesNotExist()
        compose.onNodeWithTag("player_count_2").performScrollTo().performClick()
        val guest = compose.activity.getString(R.string.player_number, 2)
        compose.onNodeWithTag("player_name_1").performScrollTo().assertTextContains(guest)
        compose.tapDialogButton(hasTestTag("confirm_players"))
        compose.waitUntil(10_000) { viewModel().state.value.isRoundStartEnabled }
        compose.runOnIdle { assertEquals(listOf("Mia", guest), viewModel().state.value.players) }
        compose.runOnIdle { viewModel().home() }
        // All you can draw asks only for the difficulty.
        compose.runOnIdle { viewModel().setFormat(GameFormat.ALL_YOU_CAN_DRAW) }
        compose.waitUntil(10_000) { !viewModel().state.value.isLoading }
        compose.onNodeWithTag("play").performScrollTo().performClick()
        compose.onNodeWithTag("confirm_players").assertDoesNotExist()
        compose.onNodeWithTag("confirm_difficulty").performClick()
        compose.waitUntil(10_000) { viewModel().state.value.route == AppRoute.Game }
        compose.runOnIdle { assertEquals(listOf("Mia"), viewModel().state.value.players) }
    }
}
