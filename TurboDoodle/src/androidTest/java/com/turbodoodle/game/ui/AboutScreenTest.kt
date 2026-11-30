/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.turbodoodle.game.R
import com.turbodoodle.game.data.loadOpenSourceNotices
import com.turbodoodle.game.ui.theme.TurboDoodleTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AboutScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun packagedNoticesIncludeAppModelsFontsAndNativeDependencies() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val notices = loadOpenSourceNotices(context)
        assertTrue(notices.all { it.text.isNotBlank() })
        assertEquals(notices.size, notices.map { it.id }.distinct().size)
        assertTrue(
            notices
                .single { it.id == "licenses/TurboDoodle-MIT.txt" }
                .text
                .contains("Jens Köhler <jens+turbodoodle@koehler-speyer.de>"),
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
    fun aboutShowsAuthorAndOpensOfflineLicenseText() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.setContent { TurboDoodleTheme { AboutScreen {} } }
        compose.onNodeWithTag("app_author").assertTextEquals(context.getString(R.string.author))
        compose.onNodeWithTag("app_author_email").assertTextEquals("jens+turbodoodle@koehler-speyer.de")
        compose.onNodeWithTag("licenses_button").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("license_list").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("license_entry_licenses/TurboDoodle-MIT.txt").performClick()
        compose.onNodeWithText("MIT License", substring = false).assertExists()
        compose.onNodeWithText("Copyright (c) 2026 Jens Köhler", substring = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.close)).performClick()
        compose.onNodeWithTag("license_browser").assertDoesNotExist()
    }
}
