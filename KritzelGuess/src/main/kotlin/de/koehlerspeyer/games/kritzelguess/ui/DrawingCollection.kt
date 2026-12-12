/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.DoodleNames
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.game.DrawingTally
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.collected
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import java.io.FileNotFoundException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How many drawings of each catalog Player 1 has had recognized, out of 950, and the way into the collection. */
@Composable
internal fun DrawingsPanel(stats: PlayerStats, onShow: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfileSectionTitle(stringResource(R.string.drawings_title))
        DrawingDifficulty.entries.forEach { difficulty ->
            CollectionLine(
                label = stringResource(difficulty.label),
                count = stats.collected(difficulty),
                total = difficulty.classCount,
                tag = "collection_${difficulty.name.lowercase()}",
            )
        }
        CollectionLine(
            label = stringResource(R.string.drawings_all),
            count = stats.collected(),
            total = DrawingDifficulty.entries.sumOf { it.classCount },
            tag = "collection_all",
        )
        AboutLinkButton(
            icon = Icons.Rounded.GridView,
            label = stringResource(R.string.drawings_show),
            onClick = onShow,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("drawings_button"),
        )
    }
}

@Composable
private fun CollectionLine(label: String, count: Int, total: Int, tag: String) {
    Column(
        Modifier.semantics(mergeDescendants = true) {}.testTag(tag),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.badge_progress, count, total), style = MaterialTheme.typography.labelLarge)
        }
        // The count above already says it; the bar alone would be read as a bare percentage.
        LinearProgressIndicator(
            progress = { count.toFloat() / total },
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
        )
    }
}

/**
 * Every drawing of one difficulty: recognized ones with their reference picture and how often, missed ones faded, and
 * never-drawn ones as "?", so the collection keeps its surprises.
 */
@Composable
internal fun DrawingCollectionDialog(
    stats: PlayerStats,
    onDismiss: () -> Unit,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    var difficulty by rememberSaveable { mutableStateOf(DrawingDifficulty.EASY) }
    val names = rememberDoodleNames()
    DoodleDialog(
        title = stringResource(R.string.drawings_title),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                buttons = { DialogCloseButton(stringResource(R.string.close), onDismiss) },
                maxWidth = COLLECTION_WIDTH,
                isScrollable = false,
            ),
    ) {
        // Each difficulty gets its own catalog and scroll position, so a switch never shows the previous drawings.
        key(difficulty) {
            CollectionGrid(stats = stats, difficulty = difficulty, names = names, ioDispatcher = ioDispatcher) {
                difficulty = it
            }
        }
    }
}

// The filters and the count scroll with the drawings, so even a short window keeps room for the grid.
@Composable
private fun ColumnScope.CollectionGrid(
    stats: PlayerStats,
    difficulty: DrawingDifficulty,
    names: DoodleNames,
    ioDispatcher: CoroutineDispatcher,
    onSelect: (DrawingDifficulty) -> Unit,
) {
    val assets = LocalContext.current.assets
    val ids by
        produceState<List<String>?>(initialValue = null, assets) {
            value = withContext(ioDispatcher) { catalog(assets, difficulty) }
        }
    val gridState = rememberLazyGridState()
    // Large text widens the tiles, so the status labels keep their words.
    val statuses = listOf(stringResource(R.string.drawings_not_drawn), stringResource(R.string.drawings_missed))
    val words = widestWord(statuses, MaterialTheme.typography.labelSmall)
    val tileWidth = textCellWidth(fixed = TILE_PADDING * 2, text = TILE_TEXT_WIDTH, words = words)
    // The grid waits for its catalog: measured with the filters alone, it would clamp a scroll position restored after
    // a rotation or after Android ended the process.
    ids?.let { catalog ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(tileWidth),
            modifier = Modifier.weight(1f, fill = false).testTag("collection_grid"),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { CollectionFilter(stats, difficulty, onSelect) }
            items(catalog, key = { it }) { id ->
                DrawingTile(id = id, tally = stats.drawings[id], names = names, ioDispatcher = ioDispatcher)
            }
        }
    } ?: CollectionFilter(stats, difficulty, onSelect)
}

@Composable
private fun CollectionFilter(stats: PlayerStats, difficulty: DrawingDifficulty, onSelect: (DrawingDifficulty) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DrawingDifficulty.entries.forEach { option ->
                FilterChip(
                    selected = option == difficulty,
                    onClick = { onSelect(option) },
                    label = { Text(stringResource(option.label)) },
                    modifier = Modifier.testTag("collection_tab_${option.name.lowercase()}"),
                )
            }
        }
        Text(
            text = stringResource(R.string.badge_progress, stats.collected(difficulty), difficulty.classCount),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private val COLLECTION_WIDTH = 640.dp
private val TILE_PADDING = 6.dp
private val TILE_TEXT_WIDTH = 80.dp

private fun catalog(assets: AssetManager, difficulty: DrawingDifficulty): List<String> =
    assets.open("ml/${difficulty.name.lowercase()}.txt").bufferedReader().use { LabelCatalog.parse(it.readText()).ids }

@Composable
private fun DrawingTile(id: String, tally: DrawingTally?, names: DoodleNames, ioDispatcher: CoroutineDispatcher) {
    val drawn = tally?.takeIf { it.drawn > 0 }
    Surface(
        modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("drawing_$id"),
        shape = MaterialTheme.shapes.medium,
        color = if (drawn != null) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
        border = inkBorder(1.dp),
    ) {
        Column(
            Modifier.padding(TILE_PADDING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (drawn == null) {
                UnknownDrawing()
            } else {
                DrawnDrawing(id = id, tally = drawn, name = names.displayName(id), ioDispatcher = ioDispatcher)
            }
        }
    }
}

@Composable
private fun UnknownDrawing() {
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        // The label below already says the drawing is unknown.
        Text(
            text = "?",
            modifier = Modifier.clearAndSetSemantics {},
            fontSize = UNKNOWN_SIZE,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    TileLabel(stringResource(R.string.drawings_not_drawn))
}

// Missed drawings stay faded until they are recognized once.
@Composable
private fun DrawnDrawing(id: String, tally: DrawingTally, name: String, ioDispatcher: CoroutineDispatcher) {
    val isRecognized = tally.recognized > 0
    ReferenceThumbnail(id, ioDispatcher, Modifier.alpha(if (isRecognized) 1f else MISSED_ALPHA))
    TileLabel(name, maxLines = NAME_LINES)
    if (isRecognized) {
        val description = stringResource(R.string.drawings_recognized_description, tally.recognized)
        // The compact count reads as a bare number; TalkBack hears what it counts.
        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.drawings_recognized_times, tally.recognized),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    } else {
        TileLabel(stringResource(R.string.drawings_missed), MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// Names keep two lines and end in an ellipsis, so tiles stay small; TalkBack reads the whole name. Status labels wrap
// as far as they need.
@Composable
private fun TileLabel(text: String, color: Color = Color.Unspecified, maxLines: Int = Int.MAX_VALUE) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val MISSED_ALPHA = .4f
private const val NAME_LINES = 2
private val UNKNOWN_SIZE = 32.sp

// Reference pictures are 224 px; half of that is plenty for a tile and keeps a long scroll light.
@Composable
private fun ReferenceThumbnail(id: String, ioDispatcher: CoroutineDispatcher, modifier: Modifier) {
    val assets = LocalContext.current.assets
    val bitmap by
        produceState<ImageBitmap?>(initialValue = null, id, assets) {
            value =
                withContext(ioDispatcher) {
                    try {
                        assets.open("references/$id.png").use { stream ->
                            val options = BitmapFactory.Options().apply { inSampleSize = THUMBNAIL_SAMPLE }
                            BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                        }
                    } catch (_: FileNotFoundException) {
                        null
                    }
                }
        }
    // The pictures are black lines on white, like the drawing paper, also in the dark theme. The paper keeps its place
    // while the picture loads, so the tiles never jump.
    Box(modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.small).background(Color.White)) {
        bitmap?.let { picture ->
            Image(bitmap = picture, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
    }
}

private const val THUMBNAIL_SAMPLE = 2
