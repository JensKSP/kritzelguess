/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.data.PlayPreferences
import org.junit.rules.ExternalResource

/** Reset the play settings before the activity creates its model and after it shuts down. */
internal class DefaultPlaySettingsRule : ExternalResource() {
    override fun before() = clearSettings()

    override fun after() = clearSettings()

    private fun clearSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences(PlayPreferences.PREFERENCES_NAME, 0).edit(commit = true) { clear() }
    }
}
