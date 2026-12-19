/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal sealed interface CampaignLoad {
    /** The journey that was read, or null if that failed. */
    val progress: CampaignProgress?

    /**
     * The saved journey, or an empty one if there is none that this version can read. [hasOldFiles] tells whether such
     * files were set aside.
     */
    data class Loaded(override val progress: CampaignProgress, val hasOldFiles: Boolean = false) : CampaignLoad

    /** The journey could not be read now. It may still be intact, so nothing may be written over it. */
    data object Failed : CampaignLoad {
        override val progress = null
    }
}

/** Where the journey is saved. Writes replace the whole journey or leave the previous one untouched. */
internal interface CampaignStore {
    suspend fun load(): CampaignLoad

    /**
     * Applies [change] to the journey as it is saved now, which another window may have written. Returns the result, or
     * null if it is not safely stored.
     */
    suspend fun update(change: (CampaignProgress) -> CampaignProgress): CampaignProgress?

    /** Returns true only when nothing of the journey is left. */
    suspend fun clear(): Boolean
}

/**
 * One window's journey in memory and its writes, one after the other. Only what this window changed goes to the disk,
 * so it keeps what another window saved meanwhile. Used from the main thread only.
 */
internal class CampaignJournal(private val store: CampaignStore) {
    private val order = Mutex()

    // Nothing is written before the journey has been read.
    private var isRead = false
    private val unsaved = mutableListOf<(CampaignProgress) -> CampaignProgress>()

    var progress = CampaignProgress()
        private set

    /** The disk also holds files of a journey that this version cannot read. */
    var hasOldFiles = false
        private set

    suspend fun load(): Boolean = order.withLock {
        val saved = store.load() as? CampaignLoad.Loaded
        if (saved != null) {
            isRead = true
            hasOldFiles = saved.hasOldFiles
            follow(saved.progress)
        }
        saved != null
    }

    /** Counts at once and reaches the disk with the next write. [change] may run again on a newer journey. */
    fun update(change: (CampaignProgress) -> CampaignProgress) {
        unsaved += change
        progress = change(progress)
    }

    /** Also brings in what other windows have saved. */
    suspend fun save(): Boolean = order.withLock { write(unsaved.toList()) }

    /** Counts only once it is on the disk. */
    suspend fun commit(change: (CampaignProgress) -> CampaignProgress): Boolean = order.withLock {
        write(unsaved + change)
    }

    suspend fun clear(): Boolean = order.withLock {
        store.clear().also { isCleared ->
            if (isCleared) {
                unsaved.clear()
                hasOldFiles = false
                progress = CampaignProgress()
            }
        }
    }

    private suspend fun write(changes: List<(CampaignProgress) -> CampaignProgress>): Boolean {
        val waiting = unsaved.size
        val saved = if (isRead) store.update { changes.applyTo(it) } else null
        if (saved != null) {
            unsaved.subList(fromIndex = 0, toIndex = waiting).clear()
            follow(saved)
        }
        return saved != null
    }

    // Changes made during a write are not part of it yet.
    private fun follow(saved: CampaignProgress) {
        val routeRevision = saved.routeRevision.coerceAtLeast(CampaignRoute.REVISION)
        progress = unsaved.applyTo(saved.withReachedStops().copy(routeRevision = routeRevision))
    }

    private fun List<(CampaignProgress) -> CampaignProgress>.applyTo(saved: CampaignProgress) =
        fold(saved) { journey, change -> change(journey) }
}
