/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReferenceFixtureCoverageTest {
    @Test
    fun allIdsHaveExplicitProvenance() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val ids = assets.open("ml/ids.txt").bufferedReader().use { it.readLines().toSet() }
        val manifest = ReferenceFixtures.manifest
        val entries = manifest.getJSONObject("entries")
        assertEquals(950, ids.size)
        assertEquals(ids, entries.keys().asSequence().toSet())
        val counts = ids.groupingBy { entries.getJSONObject(it).getString("kind") }.eachCount()
        assertEquals(mapOf("original_vectors" to 778, "source_raster" to 172), counts)
        assertEquals(counts["original_vectors"], manifest.getJSONObject("counts").getInt("original_vectors"))
        assertEquals(counts["source_raster"], manifest.getJSONObject("counts").getInt("source_raster"))
        for (target in ids) {
            val entry = entries.getJSONObject(target)
            val bytes = assets.open("references/$target.png").use { it.readBytes() }
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            assertEquals(target, entry.getString("referencePngSha256"), hash)
            assertTrue(target, entry.getString("sourceArchive").isNotBlank())
            assertTrue(target, entry.getString("sourceSha256").length == 64)
            assertTrue(target, entry.getString("license").isNotBlank())
            if (entry.getString("kind") == "original_vectors") {
                assertTrue(target, entry.getJSONArray("strokes").length() > 0)
            } else {
                assertEquals("source_raster", entry.getString("kind"))
            }
        }
    }
}
