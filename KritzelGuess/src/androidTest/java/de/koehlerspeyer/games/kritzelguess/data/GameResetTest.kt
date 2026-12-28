/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Uses the app's second storage area, which the game itself leaves empty. The other tests' data stays as it is. */
class GameResetTest {
    private val context =
        InstrumentationRegistry.getInstrumentation().targetContext.createDeviceProtectedStorageContext()
    private val journey = File(context.filesDir, "picture-journey.gz")
    private val collected = File(context.filesDir, "recognized-drawings/rabbit.gz")
    private val shared = File(context.cacheDir, "shared/drawing.png")
    private val files = listOf(journey, collected, shared)

    // The language belongs to the whole app, not to one of its storage areas.
    private val language =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            null
        } else {
            context.getSystemService(LocaleManager::class.java)
        }
    private var chosen: LocaleList? = null

    private fun preferences(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Before
    fun play() {
        chosen = language?.applicationLocales
        files.forEach { file ->
            checkNotNull(file.parentFile).mkdirs()
            file.writeText("drawing")
        }
        SAVED.forEach { name -> preferences(name).edit(commit = true) { putString("name", "Lena") } }
        preferences(PlayTogetherAccessRepository.PREFERENCES).edit(commit = true) {
            putInt("rules_version", 1)
            putBoolean("google_blocked", true)
        }
    }

    @After
    fun cleanUp() {
        GameReset.request(context)
        GameReset.finishRequested(context)
        context.deleteSharedPreferences(PlayTogetherAccessRepository.PREFERENCES)
        chosen?.let { language?.applicationLocales = it }
    }

    @Test
    fun everythingGoes() {
        GameReset.request(context)
        GameReset.finishRequested(context)
        assertEquals(emptyList<File>(), files.filter { it.exists() })
        SAVED.forEach { name -> assertEquals(name, emptyMap<String, Any>(), preferences(name).all) }
        // A child cannot get around Google's restriction this way.
        val access = preferences(PlayTogetherAccessRepository.PREFERENCES).all
        assertEquals(mapOf("google_blocked" to true), access)
    }

    // Android would bring a file back that it had put aside to write a new one.
    @Test
    fun interruptedWritesStayAway() {
        val folder = File(context.dataDir, "shared_prefs")
        val aside = File(folder, "profile_old.xml.bak")
        aside.writeText("<map><string name=\"name\">Lena</string></map>")
        GameReset.request(context)
        GameReset.finishRequested(context)
        assertEquals(emptyMap<String, Any>(), preferences("profile_old").all)
        assertFalse(aside.exists())
    }

    @Test
    fun onlyOnRequestAndOnce() {
        GameReset.finishRequested(context)
        assertTrue(files.all { it.exists() })
        GameReset.request(context)
        GameReset.finishRequested(context)
        journey.writeText("new")
        GameReset.finishRequested(context)
        assertTrue(journey.exists())
        assertFalse(collected.exists())
    }

    private companion object {
        val SAVED = listOf("players", "profile", "player_stats", "high_scores_time_v1", "experience", "audio")
    }
}
