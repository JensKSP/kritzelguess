/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingShareCard
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.ShareCardStyle
import de.koehlerspeyer.games.kritzelguess.drawing.ShareCardText
import de.koehlerspeyer.games.kritzelguess.game.GameState
import de.koehlerspeyer.games.kritzelguess.game.RoundOutcome
import de.koehlerspeyer.games.kritzelguess.game.RoundResult
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shares this round's drawing as a picture. It is not offered when the age check failed on this device, when there is
 * no ink to show or for a simulated demo round. Only the player's own drawing is ever shared.
 */
@Composable
internal fun rememberRoundShare(state: GameState, result: RoundResult, drawing: () -> DrawingSnapshot): FeatureGate {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val text = roundShareText(state, result)
    val message = stringResource(R.string.share_message)
    val gate =
        rememberFeatureGate(GatedFeature.SHARING) {
            val snapshot = drawing()
            scope.launch { shareDrawing(context = context, snapshot = snapshot, text = text, message = message) }
        }
    val hasInk = remember(result) { drawing().strokes.isNotEmpty() }
    return gate.copy(isOffered = gate.isOffered && hasInk && !state.isDemo)
}

@Composable
private fun roundShareText(state: GameState, result: RoundResult): ShareCardText {
    val isRecognized = result.outcome == RoundOutcome.RECOGNIZED
    // A missed round names the app's final guess, unless that was the object itself below the recognition bar.
    val lastGuess = result.guessHistory.lastOrNull()?.label.takeIf { !isRecognized && it != result.target }
    val lines = buildList {
        if (isRecognized) {
            add(stringResource(R.string.share_recognized_in, timeText(result.elapsedMilliseconds)))
        } else {
            add(stringResource(R.string.share_not_recognized))
        }
        lastGuess?.let { add(stringResource(R.string.share_last_guess, humanizeLabel(it))) }
        when {
            state.isAllYouCanDraw -> add(stringResource(R.string.streak_score, state.totalScore))
            isRecognized -> add(stringResource(R.string.points_label, result.points))
        }
    }
    return ShareCardText(humanizeLabel(result.target), lines, stringResource(R.string.app_name))
}

private suspend fun shareDrawing(
    context: Context,
    snapshot: DrawingSnapshot,
    text: ShareCardText,
    message: String,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    // A full or failing storage only skips this share; the result screen stays usable.
    val uri =
        withContext(ioDispatcher) {
            val card = DrawingShareCard.render(snapshot, text, shareCardStyle(context))
            try {
                writeSharePicture(context, card)
            } catch (_: IOException) {
                null
            } finally {
                card.recycle()
            }
        } ?: return
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            // The clip lets the share sheet preview the picture and carries the read grant to the chosen app.
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(send, null))
}

/** The light paper look of the game, with its fonts, whatever theme the player uses. */
internal fun shareCardStyle(context: Context) =
    ShareCardStyle(
        background = RautenWeiss.toArgb(),
        sheet = Paper.toArgb(),
        ink = Ink.toArgb(),
        accent = Himmelblau.toArgb(),
        titleFont = ResourcesCompat.getFont(context, R.font.quicksand_bold),
        bodyFont = ResourcesCompat.getFont(context, R.font.noto_sans_medium),
    )

/**
 * Saves a fresh picture per share in the app's cache and returns the content URI other apps may read once granted, or
 * null when the picture could not be written completely. Older pictures are removed once the receiving app had time to
 * copy them.
 */
internal fun writeSharePicture(context: Context, card: Bitmap): Uri? {
    val directory = File(context.cacheDir, SHARE_DIRECTORY).apply { mkdirs() }
    val now = System.currentTimeMillis()
    directory.listFiles().orEmpty().filter { now - it.lastModified() > STALE_SHARE_MS }.forEach(File::delete)
    val file = File(directory, "kritzelguess-$now.png")
    // Compression reports a full disk by returning false, not by throwing, so an incomplete file is never shared.
    val isWritten = file.outputStream().use { card.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    if (!isWritten) {
        file.delete()
        return null
    }
    return FileProvider.getUriForFile(context, "${context.packageName}$SHARE_AUTHORITY_SUFFIX", file)
}

private const val SHARE_DIRECTORY = "shared"
private const val SHARE_AUTHORITY_SUFFIX = ".share"
private const val STALE_SHARE_MS = 60 * 60 * 1000L
private const val PNG_QUALITY = 100
