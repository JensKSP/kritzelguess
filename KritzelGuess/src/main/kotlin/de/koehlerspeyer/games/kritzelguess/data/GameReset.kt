/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Process
import java.io.File

/**
 * Makes the game as new: no journey, drawings, badges, scores, players or options. Running parts of the game would
 * write some of that back. So the app only leaves a note, starts again and deletes everything before anything reads it.
 */
internal object GameReset {
    private const val NOTE = "reset-requested"
    private const val PREFERENCES_ENDING = ".xml"

    // Android moves the old file here while it writes a new one, and brings it back if the writing was interrupted.
    private const val BACKUP_ENDING = ".bak"

    fun restartAsNew(activity: Activity) {
        request(activity)
        activity.startActivity(Intent.makeRestartActivityTask(activity.componentName))
        // Ends at once, so nothing gets to save what it still holds.
        Process.killProcess(Process.myPid())
    }

    fun request(context: Context) {
        note(context).createNewFile()
    }

    /** Runs before anything else in a new process. Interrupted, it starts over the next time. */
    fun finishRequested(context: Context) {
        val note = note(context)
        if (!note.exists()) return
        listOf(context.filesDir, context.cacheDir).forEach { directory ->
            directory.listFiles().orEmpty().forEach { it.deleteRecursively() }
        }
        val files = File(context.dataDir, "shared_prefs").list().orEmpty().asSequence()
        files
            .map { it.removeSuffix(BACKUP_ENDING) }
            .filter { it.endsWith(PREFERENCES_ENDING) }
            .map { it.removeSuffix(PREFERENCES_ENDING) }
            .distinct()
            .filter { it != PlayTogetherAccessRepository.PREFERENCES }
            .forEach(context::deleteSharedPreferences)
        PlayTogetherAccessRepository.forgetRules(context)
        AppLanguage.followDevice(context)
        note.delete()
    }

    private fun note(context: Context) = File(context.noBackupFilesDir, NOTE)
}
