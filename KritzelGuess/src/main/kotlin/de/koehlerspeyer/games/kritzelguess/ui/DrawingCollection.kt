/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.res.AssetManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import de.koehlerspeyer.games.kritzelguess.data.DrawingCollectionRepository
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.game.DrawingTally
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.collected
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How many drawings of each catalog Player 1 has had recognized, out of 950, and the way into the collection. */
@Composable
internal fun DrawingsPanel(stats: PlayerStats, onShow: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

/** Player 1's collection, with a hint behind each unanswered question mark. */
@Composable
internal fun DrawingCollectionDialog(
    stats: PlayerStats,
    onDismiss: () -> Unit,
    onPractice: (String) -> Unit,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    // A dialog has its own saved state registry. Keep the grid with the profile while practice replaces the dialog.
    val content = rememberSaveableStateHolder()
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
        content.SaveableStateProvider("collection") { CollectionGrid(stats, ioDispatcher, onPractice) }
    }
}

@Composable
private fun ColumnScope.CollectionGrid(
    stats: PlayerStats,
    ioDispatcher: CoroutineDispatcher,
    onPractice: (String) -> Unit,
) {
    val names = rememberDoodleNames()
    val focus = LocalFocusManager.current
    var filter by rememberCollectionFilter()
    val context = LocalContext.current
    val assets = context.assets
    val pictures = remember(context, ioDispatcher) { DrawingCollectionRepository(context, ioDispatcher) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val catalogs by
        produceState<Map<DrawingDifficulty, List<String>>?>(initialValue = null, assets) {
            value = withContext(ioDispatcher) { DrawingDifficulty.entries.associateWith { catalog(assets, it) } }
        }
    // The grid waits for its catalog: measured with the filters alone, it would clamp a scroll position restored after
    // a rotation or after Android ended the process.
    catalogs?.let { loaded ->
        val results =
            remember(loaded, filter, stats.drawings, names) {
                filter.results(loaded, stats.drawings, names::displayName)
            }
        CollectionResults(
            results = results,
            filter = filter,
            stats = stats,
            onFilter = { filter = it },
        ) { id ->
            DrawingTile(id = id, tally = stats.drawings[id], names = names, pictures = pictures) {
                focus.clearFocus()
                selected = id
            }
        }
    }
    selected?.let { id ->
        val recognized = stats.drawings[id]?.recognized ?: 0
        CollectionPictureDialog(
            id = id,
            pictures = pictures,
            recognized = recognized,
            onPractice = { onPractice(id) },
        ) {
            selected = null
        }
    }
}

@Composable
private fun ColumnScope.CollectionResults(
    results: List<String>,
    filter: CollectionFilter,
    stats: PlayerStats,
    onFilter: (CollectionFilter) -> Unit,
    tile: @Composable (String) -> Unit,
) {
    val gridState = rememberLazyGridState()
    // Large text widens the tiles, so the status labels keep their words.
    val statuses = listOf(stringResource(R.string.drawings_not_drawn), stringResource(R.string.drawings_missed))
    val words = widestWord(statuses, MaterialTheme.typography.labelSmall)
    val tileWidth = textCellWidth(fixed = TILE_PADDING * 2, text = TILE_TEXT_WIDTH, words = words)
    var filterHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.weight(1f)) {
        // The controls stay above the tiles. On a short screen the whole panel can scroll to make room for the grid.
        val controlsHeight = with(LocalDensity.current) { filterHeight.toDp() }
        val gridHeight = (maxHeight - controlsHeight).coerceAtLeast(maxHeight / 2)
        Column(Modifier.verticalScroll(rememberKeptScroll())) {
            CollectionControls(
                filter = filter,
                stats = stats,
                modifier = Modifier.onSizeChanged { filterHeight = it.height }.padding(bottom = 8.dp),
            ) { updated ->
                onFilter(updated)
                gridState.requestScrollToItem(0)
            }
            // Measuring a taller provisional grid can move a restored last row offscreen.
            if (filterHeight > 0) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(tileWidth),
                    modifier = Modifier.height(gridHeight).testTag("collection_grid"),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (results.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = stringResource(R.string.drawings_no_matches),
                                modifier =
                                    Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("collection_empty"),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    items(results, key = { it }) { id -> tile(id) }
                }
            }
        }
    }
}

private val COLLECTION_WIDTH = 640.dp
private val TILE_PADDING = 6.dp
private val TILE_TEXT_WIDTH = 80.dp

private fun catalog(assets: AssetManager, difficulty: DrawingDifficulty): List<String> =
    assets.open("ml/${difficulty.name.lowercase()}.txt").bufferedReader().use { LabelCatalog.parse(it.readText()).ids }

@Composable
private fun DrawingTile(
    id: String,
    tally: DrawingTally?,
    names: DoodleNames,
    pictures: DrawingCollectionRepository,
    onOpen: () -> Unit,
) {
    val drawn = tally?.takeIf { it.drawn > 0 }
    Surface(
        modifier = Modifier.testTag("drawing_$id").clickable(onClick = onOpen),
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
                UnknownDrawing(id = id, name = names.displayName(id), pictures = pictures)
            } else {
                DrawnDrawing(id = id, tally = drawn, name = names.displayName(id), pictures = pictures)
            }
        }
    }
}

@Composable
private fun UnknownDrawing(id: String, name: String, pictures: DrawingCollectionRepository) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        CollectionThumbnail(id = id, pictures = pictures, recognized = 0, modifier = Modifier.alpha(HINT_ALPHA))
        // Announce the practice target in place of the question mark. The tile label supplies its status.
        Text(
            text = "?",
            modifier = Modifier.clearAndSetSemantics { contentDescription = name },
            fontSize = UNKNOWN_SIZE,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    TileLabel(stringResource(R.string.drawings_not_drawn))
}

// Missed drawings stay faded until they are recognized once.
@Composable
private fun DrawnDrawing(id: String, tally: DrawingTally, name: String, pictures: DrawingCollectionRepository) {
    val isRecognized = tally.recognized > 0
    CollectionThumbnail(
        id = id,
        pictures = pictures,
        recognized = tally.recognized,
        modifier = Modifier.alpha(if (isRecognized) 1f else MISSED_ALPHA),
    )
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

private const val HINT_ALPHA = .16f
private const val MISSED_ALPHA = .4f
private const val NAME_LINES = 2
private val UNKNOWN_SIZE = 32.sp
