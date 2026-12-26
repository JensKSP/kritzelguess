/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.content.Context
import android.util.AtomicFile
import androidx.core.util.readBytes
import androidx.core.util.tryWrite
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignCodec
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignLoad
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignProgress
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The picture journey in one private file. Backup excludes it like all app data. */
internal class CampaignRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CampaignStore {
    private val directory = context.applicationContext.filesDir
    private val file = AtomicFile(File(directory, FILE_NAME))

    private suspend fun <T> access(block: () -> T): T = lock.withLock { withContext(ioDispatcher) { block() } }

    override suspend fun load(): CampaignLoad = access {
        try {
            read()
        } catch (_: IOException) {
            CampaignLoad.Failed
        }
    }

    private fun read(): CampaignLoad {
        val isThere = file.baseFile.exists()
        val saved = if (isThere) CampaignCodec.decode(file.readBytes()) else CampaignProgress()
        val isSafeToReplace = saved != null || setAside()
        if (!isSafeToReplace) return CampaignLoad.Failed
        val hasOldFiles = directory.list().orEmpty().any { it.startsWith(FILE_NAME) && it.endsWith(ASIDE) }
        return CampaignLoad.Loaded(saved ?: CampaignProgress(), hasOldFiles)
    }

    // A file this version cannot read may hold a child's pictures, so it is kept beside the new one.
    private fun setAside(): Boolean {
        val free = generateSequence(1) { it + 1 }.map { File(directory, "$FILE_NAME.$it$ASIDE") }.first { !it.exists() }
        return file.baseFile.renameTo(free)
    }

    override suspend fun update(change: (CampaignProgress) -> CampaignProgress): CampaignProgress? = access {
        try {
            read().progress?.let { saved -> change(saved).takeIf { it == saved || write(it) } }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun write(progress: CampaignProgress): Boolean {
        val bytes = CampaignCodec.encode(progress)
        file.tryWrite { output ->
            output.write(bytes)
            output.fd.sync()
        }
        // AtomicFile only logs a failed replacement of the old file.
        return file.readBytes().contentEquals(bytes)
    }

    // The journey itself goes last. If anything else cannot be deleted, it is still there.
    override suspend fun clear(): Boolean = access {
        val files = directory.listFiles { _, name -> name.startsWith(FILE_NAME) }
        files != null && files.sortedBy { it == file.baseFile }.all { it.delete() }
    }

    private companion object {
        const val FILE_NAME = "picture-journey.gz"
        const val ASIDE = ".unreadable"

        // A newly opened journey must see any write still pending from the last one.
        val lock = Mutex()
    }
}
