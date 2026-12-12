/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.MainActivity
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.KritzelGuessTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** On a narrow window in a long language, About wraps and Player 1 keeps room for the name. */
class HomeProfileRowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun aboutLeavesRoomForTheName() {
        // A 320 dp window leaves about 232 dp for this row in Points challenge.
        compose.activity.setContent {
            KritzelGuessTheme {
                Box(Modifier.width(ROW_WIDTH).testTag("row")) {
                    ProfileAboutRow(
                        profile = { HomeProfileButton(PlayerProfile("Maximilian", PlayerSymbol.STAG), onClick = {}) },
                        about = {
                            TextButton(onClick = {}, modifier = Modifier.testTag("about")) {
                                Text("\u3053\u306e\u30a2\u30d7\u30ea\u306b\u3064\u3044\u3066")
                            }
                        },
                    )
                }
            }
        }
        compose.onNodeWithTag("profile_button").assertWidthIsAtLeast(ROW_WIDTH * PROFILE_SHARE)
        val row = compose.onNodeWithTag("row").getBoundsInRoot()
        val about = compose.onNodeWithTag("about").getBoundsInRoot()
        val profile = compose.onNodeWithTag("profile_button").getBoundsInRoot()
        assertTrue("About stays inside the row", about.right <= row.right)
        assertTrue("About and the profile do not overlap", profile.right <= about.left)
    }

    private companion object {
        val ROW_WIDTH = 232.dp
        const val PROFILE_SHARE = 0.6f
    }
}
