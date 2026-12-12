/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.koehlerspeyer.games.kritzelguess.game.AppRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * After Android ends the process, the new view model starts on Home. A page that was open comes back with what its
 * screen saved, and a page that was closed stays closed.
 */
class PageRestorationTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var route: MutableState<AppRoute>

    @Test
    fun openPageSurvivesProcessDeath() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            // Plain remember: like the view model, the route does not survive the process.
            route = remember { mutableStateOf(AppRoute.Home) }
            val nav = rememberNavController()
            GameNavigationEffect(route.value, nav) { page -> route.value = page }
            NavHost(nav, startDestination = AppRoute.Home.name) {
                composable(AppRoute.Home.name) { Text(text = "Home", modifier = Modifier.testTag("home")) }
                composable(AppRoute.Profile.name) {
                    // Saved with the page, like an unsaved profile edit.
                    BasicTextField(state = rememberTextFieldState(), modifier = Modifier.testTag("draft"))
                }
            }
        }
        compose.runOnIdle { route.value = AppRoute.Profile }
        compose.onNodeWithTag("draft").performTextReplacement("Ben")
        tester.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("draft").assertTextEquals("Ben")
        compose.runOnIdle { assertEquals(AppRoute.Profile, route.value) }
        // Back on Home, a later restore keeps Home.
        compose.runOnIdle { route.value = AppRoute.Home }
        compose.onNodeWithTag("home").assertExists()
        tester.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("home").assertExists()
        compose.onNodeWithTag("draft").assertDoesNotExist()
        compose.runOnIdle { assertEquals(AppRoute.Home, route.value) }
    }
}
