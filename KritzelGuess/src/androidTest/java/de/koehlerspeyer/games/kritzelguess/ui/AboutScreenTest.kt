/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.loadOpenSourceNotices
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AboutScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun packagedNoticesComplete() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val notices = loadOpenSourceNotices(context)
        assertTrue(notices.all { it.text.isNotBlank() })
        assertEquals(notices.size, notices.map { it.id }.distinct().size)
        assertTrue(
            notices
                .single { it.id == "licenses/KritzelGuess-MIT.txt" }
                .text
                .contains("Jens Köhler <jens+kritzelguess@koehler-speyer.de>"),
        )
        assertTrue(
            notices.single { it.id == "ml/licenses/sketchformer-MIT.txt" }.text.contains("Leo Sampaio Ferraz Ribeiro"),
        )
        assertTrue(notices.any { it.id == "fonts/noto-sans-license.txt" })
        assertTrue(notices.any { it.id == "fonts/quicksand-license.txt" })
        assertTrue(notices.any { it.id == "com.google.ai.edge.litert:litert" })
        assertTrue(notices.any { it.id == "org.jetbrains.kotlin:kotlin-stdlib" })
        val nativeNotices = notices.single { it.id == "licenses/dependencies/litert-2.2.0.aar.txt" }.text
        assertTrue(nativeNotices.contains("THIRD_PARTY_NOTICE.txt"))
        assertTrue(nativeNotices.contains("The Regents of the University of California"))
    }

    @Test
    fun privacyAvailableOffline() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { KritzelGuessTheme { AboutScreen {} } }
        compose.onNodeWithTag("privacy_button").performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.privacy_policy)).assertExists()
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.onNodeWithTag("privacy_policy").assertDoesNotExist()
        compose.onNodeWithTag("app_author").assertExists()
    }

    @Test
    fun aboutAndOfflineLicenses() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { KritzelGuessTheme { AboutScreen {} } }
        compose.onNodeWithTag("app_author").assertTextEquals(context.getString(R.string.author))
        compose.onNodeWithTag("app_author_email").assertTextEquals("jens+kritzelguess@koehler-speyer.de")
        compose.onNodeWithTag("licenses_button").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("license_list").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("license_entry_licenses/KritzelGuess-MIT.txt").performClick()
        compose.onNodeWithText("MIT License", substring = false).assertExists()
        compose.onNodeWithText("Copyright (c) 2026 Jens Köhler", substring = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.onNodeWithTag("license_browser").assertDoesNotExist()
    }
}
