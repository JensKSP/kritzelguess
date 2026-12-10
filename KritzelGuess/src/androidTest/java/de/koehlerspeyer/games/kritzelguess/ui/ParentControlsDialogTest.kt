/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.PlayTogetherAccessRule
import de.koehlerspeyer.games.kritzelguess.data.ParentControlsRepository
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain

class ParentControlsDialogTest {
    private val compose = createComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(PlayTogetherAccessRule(isAllowed = null)).around(compose)
    private val restoration = StateRestorationTester(compose)
    private var isShown by mutableStateOf(true)

    @Test
    fun adultChoosesFeaturesSeparately() {
        show()
        type(tag = "parent_year", value = "1970")
        type(tag = "parent_month", value = "1")
        type(tag = "parent_day", value = "1")
        type(tag = "parent_pin", value = "732946")
        type(tag = "parent_pin_confirm", value = "732946")
        confirm()
        awaitChoices()
        compose.onNodeWithTag("parent_nearby").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag("parent_sharing").performScrollTo().assertIsOff()
        confirm()
        compose.waitUntil(10_000) { !isShown }
        val repository = ParentControlsRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        assertTrue(repository.read().isNearbyEnabled)
        assertFalse(repository.read().isSharingEnabled)
        compose.runOnIdle { isShown = true }
        compose.onNodeWithTag("parent_nearby").assertDoesNotExist()
        type(tag = "parent_pin", value = "000000")
        confirm()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("parent_error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("parent_error").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("parent_pin").performScrollTo().performTextReplacement("732946")
        confirm()
        awaitChoices()
        compose.onNodeWithTag("parent_nearby").performScrollTo().assertIsOn()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("parent_nearby").assertDoesNotExist()
        compose.onNodeWithTag("parent_pin").assertIsDisplayed()
    }

    @Test
    fun birthdateIsNotRestored() {
        show()
        type(tag = "parent_year", value = "1970")
        type(tag = "parent_pin", value = "732946")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("parent_year").assertIsDisplayed()
        assertEquals(
            "",
            compose.onNodeWithTag("parent_year").fetchSemanticsNode().config[SemanticsProperties.EditableText].text,
        )
        assertFalse(
            ParentControlsRepository(InstrumentationRegistry.getInstrumentation().targetContext).read().hasParentPin,
        )
    }

    private fun show() {
        restoration.setContent { KritzelGuessTheme { if (isShown) ParentControlsDialog { isShown = false } } }
    }

    private fun type(tag: String, value: String) {
        compose.onNodeWithTag(tag).performScrollTo().performTextInput(value)
    }

    private fun confirm() {
        compose.onNodeWithTag("parent_confirm").performClick()
    }

    private fun awaitChoices() {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("parent_nearby").fetchSemanticsNodes().isNotEmpty() }
    }
}
