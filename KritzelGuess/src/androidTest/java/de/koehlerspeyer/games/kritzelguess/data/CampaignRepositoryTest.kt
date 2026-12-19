/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignLoad
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.withUnfinished
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CampaignRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.filesDir, "picture-journey.gz")
    private val stroke = Stroke(listOf(StrokePoint(x = 1.5f, y = 2.5f, timestampMs = 0)), width = 24f)
    private val journey =
        CampaignProgress()
            .withUnfinished(CampaignRoute.farm.places.first(), UnfinishedDrawing("rabbit", listOf(stroke)))

    private fun leftovers() = context.filesDir.listFiles { _, name -> name.startsWith(file.name) }.orEmpty().toList()

    @Before
    @After
    fun removeFiles() {
        leftovers().forEach { it.deleteRecursively() }
    }

    @Test
    fun savedJourneyReturns() = runBlocking {
        assertEquals(CampaignLoad.Loaded(CampaignProgress()), CampaignRepository(context).load())
        assertTrue(CampaignRepository(context).save(journey))
        assertEquals(CampaignLoad.Loaded(journey), CampaignRepository(context).load())
        assertTrue(CampaignRepository(context).clear())
        assertEquals(emptyList<File>(), leftovers())
        assertEquals(CampaignLoad.Loaded(CampaignProgress()), CampaignRepository(context).load())
    }

    @Test
    fun unreadableFilesAreKept() = runBlocking {
        val repository = CampaignRepository(context)
        val damaged = listOf("first", "second").map { it.encodeToByteArray() }
        for (bytes in damaged) {
            file.writeBytes(bytes)
            assertEquals(CampaignLoad.Loaded(CampaignProgress()), repository.load())
            assertFalse(file.exists())
        }
        assertTrue(repository.save(journey))
        assertEquals(CampaignLoad.Loaded(journey), repository.load())
        damaged.forEachIndexed { index, bytes ->
            assertArrayEquals(bytes, File(context.filesDir, "${file.name}.${index + 1}.unreadable").readBytes())
        }
        // Clearing the journey leaves no picture behind, also not in a file that was set aside.
        assertTrue(repository.clear())
        assertEquals(emptyList<File>(), leftovers())
    }

    @Test
    fun diskErrorsAreReported() = runBlocking {
        // A folder in the file's place can neither be read nor replaced.
        assertTrue(File(file, "blocker").mkdirs())
        val repository = CampaignRepository(context)
        assertEquals(CampaignLoad.Failed, repository.load())
        assertFalse(repository.save(journey))
        assertFalse(repository.clear())
        assertTrue(File(file, "blocker").exists())
    }
}
