/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.EmptyJourney
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignLoad
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignRoute
import de.koehlerspeyer.games.kritzelguess.game.campaign.UnfinishedDrawing
import de.koehlerspeyer.games.kritzelguess.game.campaign.withUnfinished
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CampaignRepositoryTest {
    @get:Rule val disk = EmptyJourney()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val stroke = Stroke(listOf(StrokePoint(x = 1.5f, y = 2.5f, timestampMs = 0)), width = 24f)
    private val journey =
        CampaignProgress()
            .withUnfinished(CampaignRoute.farm.places.first(), UnfinishedDrawing("rabbit", listOf(stroke)))

    @Test
    fun savedJourneyReturns() = runBlocking {
        assertEquals(CampaignLoad.Loaded(CampaignProgress()), CampaignRepository(context).load())
        assertEquals(journey, CampaignRepository(context).update { journey })
        assertEquals(CampaignLoad.Loaded(journey), CampaignRepository(context).load())
        assertTrue(CampaignRepository(context).clear())
        assertEquals(emptyList<File>(), disk.files())
        assertEquals(CampaignLoad.Loaded(CampaignProgress()), CampaignRepository(context).load())
    }

    @Test
    fun unreadableFilesAreKept() = runBlocking {
        val repository = CampaignRepository(context)
        val damaged = listOf("first", "second").map { it.encodeToByteArray() }
        for (bytes in damaged) {
            disk.file.writeBytes(bytes)
            assertEquals(CampaignLoad.Loaded(CampaignProgress(), hasOldFiles = true), repository.load())
            assertFalse(disk.file.exists())
        }
        assertEquals(journey, repository.update { journey })
        assertEquals(CampaignLoad.Loaded(journey, hasOldFiles = true), repository.load())
        damaged.forEachIndexed { index, bytes ->
            assertArrayEquals(bytes, File(context.filesDir, "${disk.file.name}.${index + 1}.unreadable").readBytes())
        }
        // Clearing the journey leaves no picture behind, also not in a file that was set aside.
        assertTrue(repository.clear())
        assertEquals(emptyList<File>(), disk.files())
    }

    @Test
    fun diskErrorsAreReported() = runBlocking {
        // A folder in the file's place can neither be read nor replaced.
        assertTrue(File(disk.file, "blocker").mkdirs())
        val repository = CampaignRepository(context)
        assertEquals(CampaignLoad.Failed, repository.load())
        assertNull(repository.update { journey })
        assertFalse(repository.clear())
        assertTrue(File(disk.file, "blocker").exists())
    }

    @Test
    fun windowsAddToTheSameJourney() = runBlocking {
        val (left, right) = List(2) { CampaignRepository(context) }
        val (rabbit, pig) = CampaignRoute.farm.places
        val drafts = listOf(rabbit, pig).associate { it.id to UnfinishedDrawing(it.promptId, listOf(stroke)) }
        assertEquals(CampaignLoad.Loaded(CampaignProgress()), right.load())
        left.update { it.withUnfinished(rabbit, drafts[rabbit.id]) }
        right.update { it.withUnfinished(pig, drafts[pig.id]) }
        assertEquals(drafts, left.load().progress?.unfinished)
    }

    @Test
    fun failedClearingKeepsTheJourney() = runBlocking {
        val repository = CampaignRepository(context)
        assertEquals(journey, repository.update { journey })
        // A folder with something in it cannot be deleted like a file.
        assertTrue(File(context.filesDir, "${disk.file.name}.1.unreadable/blocker").mkdirs())
        assertFalse(repository.clear())
        assertEquals(CampaignLoad.Loaded(journey, hasOldFiles = true), repository.load())
    }
}
