/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.rules.ExternalResource

/** Puts the saved journey aside during a test, as its stars earn pins of their own. The player gets it back. */
class JourneyAside : ExternalResource() {
    private val saved = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
    private val aside = File(saved, "journey-aside")

    override fun before() {
        // An earlier run may have ended before it could put the journey back.
        if (!aside.exists()) move(from = saved, target = aside)
    }

    override fun after() {
        journeyFiles(saved).forEach { it.delete() }
        move(from = aside, target = saved)
        aside.delete()
    }

    private fun move(from: File, target: File) {
        target.mkdirs()
        journeyFiles(from).forEach { check(it.renameTo(File(target, it.name))) { "Could not move ${it.name}" } }
    }

    private fun journeyFiles(folder: File) =
        folder.listFiles { file -> file.isFile && file.name.startsWith("picture-journey.gz") }.orEmpty().toList()
}
