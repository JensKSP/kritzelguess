/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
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

    private val openedUrls = mutableListOf<String>()

    private fun showAbout() {
        val browser =
            object : UriHandler {
                override fun openUri(uri: String) {
                    openedUrls += uri
                }
            }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides browser) { KritzelGuessTheme { AboutScreen {} } }
        }
        // Activity/window attachment can finish after setContent returns when this fixture follows other UI tests.
        compose.waitUntil(timeoutMillis = ABOUT_READY_MS) {
            compose.onAllNodesWithTag("privacy_button").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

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
                .contains("Jens Köhler <anliegen.jk@koehler-speyer.de>"),
        )
        assertTrue(notices.single { it.id == "ml/ViTamin-LICENSE.txt" }.text.contains("Jieneng Chen"))
        val credits = notices.single { it.id == "licenses/artwork/credits.txt" }.text
        context.assets.open("ml/ids.txt").bufferedReader().useLines { ids ->
            ids.forEach { assertTrue(credits.contains("[$it]")) }
        }

        assertTrue(notices.any { it.id == "fonts/noto-sans-license.txt" })
        assertTrue(notices.any { it.id == "fonts/quicksand-license.txt" })
        assertTrue(notices.any { it.id == "com.microsoft.onnxruntime:onnxruntime-android" })
        assertTrue(notices.any { it.id == "org.jetbrains.kotlin:kotlin-stdlib" })
    }

    @Test
    fun privacyAvailableOffline() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        showAbout()
        compose.onNodeWithTag("privacy_button").performScrollTo().performClick()
        val paragraphs = context.getString(R.string.privacy_policy).split("\n\n")
        compose.onNodeWithText(paragraphs.first()).assertExists()
        compose.onNodeWithText(paragraphs.last()).performScrollTo().assertExists()
        assertTrue(openedUrls.isEmpty())
        compose.onNodeWithText(context.getString(R.string.privacy_online)).performClick()
        assertEquals(listOf(context.getString(R.string.privacy_web_url)), openedUrls)
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.onNodeWithTag("privacy_policy").assertDoesNotExist()
        compose.onNodeWithTag("app_author").assertExists()
    }

    @Test
    fun aboutAndOfflineLicenses() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        showAbout()
        compose.onNodeWithTag("app_author").assertTextEquals(context.getString(R.string.author))
        compose.onNodeWithTag("app_author_email").assertTextEquals("anliegen.jk@koehler-speyer.de")
        compose.onNodeWithTag("app_made_with").assertTextEquals(context.getString(R.string.about_made_with))
        compose.onNodeWithTag("licenses_button").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("license_list").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("license_entry_licenses/KritzelGuess-MIT.txt").performClick()
        compose.onNodeWithText("MIT License", substring = false).assertExists()
        compose.onNodeWithText("Copyright (c) 2026 Jens Köhler", substring = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.onNodeWithTag("license_browser").assertDoesNotExist()
        compose.onNodeWithTag("credits_button").performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.creation_tools_notice)).performScrollTo().assertExists()
    }

    private companion object {
        const val ABOUT_READY_MS = 10_000L
    }
}
