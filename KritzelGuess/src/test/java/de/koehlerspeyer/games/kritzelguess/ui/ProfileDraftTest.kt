/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.saveable.SaverScope
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileDraftTest {
    private val mia = PlayerProfile("Mia", PlayerSymbol.TREE)
    private val scope = SaverScope { true }

    private fun saved(base: PlayerProfile): Any {
        val draft =
            ProfileDraft(base).apply {
                name = "Ben"
                symbol = PlayerSymbol.HEART
            }
        return requireNotNull(with(ProfileDraft.saver(base)) { scope.save(draft) })
    }

    @Test
    fun editsSurviveRecreation() {
        val restored = requireNotNull(ProfileDraft.saver(mia).restore(saved(mia)))
        assertEquals(PlayerProfile("Ben", PlayerSymbol.HEART), restored.toProfile())
        assertEquals(mia, restored.base)
    }

    @Test
    fun newerSavesDropOldEdits() {
        // Another window saved Lena while Android kept this window's old edit.
        val lena = PlayerProfile("Lena", PlayerSymbol.STAG)
        val restored = requireNotNull(ProfileDraft.saver(lena).restore(saved(mia)))
        assertEquals(lena, restored.toProfile())
        assertEquals(lena, restored.base)
    }
}
