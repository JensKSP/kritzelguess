/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource

/** Starts and ends a test without a saved journey. Only runs in an isolated app, as a player's journey lives there. */
class EmptyJourney : ExternalResource() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    val file = File(context.filesDir, "picture-journey.gz")

    // A failed assumption here also skips after().
    override fun before() {
        assumeTrue("Journey tests delete the saved journey", context.packageName.endsWith(".qa"))
        clear()
    }

    override fun after() {
        clear()
    }

    private fun clear() {
        context.filesDir
            .listFiles { _, name -> name.startsWith(file.name) }
            .orEmpty()
            .forEach { it.deleteRecursively() }
    }
}
