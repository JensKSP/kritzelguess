/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.badgeStandings
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Player 1's page: the profile with its edit action above three tabs, the badges on the felt hat and in a grid, the
 * drawings collection and the statistics. Each tab fits a phone without scrolling. Looking at it changes nothing: new
 * badges stay new until their ceremony.
 */
@Composable
internal fun ProfileScreen(
    profile: PlayerProfile,
    stats: PlayerStats,
    onSave: (ProfileDraft) -> Boolean,
    onBack: () -> Unit,
) {
    var isEditing by rememberSaveable { mutableStateOf(false) }
    var isCollectionOpen by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(ProfileTab.BADGES) }
    var statsFilter by rememberStatsFilter()
    val standings = remember(stats) { stats.badgeStandings() }
    val summaries = remember(stats) { FilterSummaries(stats) }
    // Each tab keeps its scroll position, which only large text or a short window ever needs.
    val scrolls = ProfileTab.entries.associateWith { rememberKeptScroll() }
    Box(Modifier.fillMaxSize().testTag("profile_page"), contentAlignment = Alignment.TopCenter) {
        PageLayout(
            header = {
                ProfileTopBar(profile = profile, standings = standings, onBack = onBack, onEdit = { isEditing = true })
                ProfileTabs(selected = tab, onSelect = { tab = it })
            },
            modifier = Modifier.widthIn(max = PAGE_MAX_WIDTH).fillMaxSize(),
        ) {
            TabPage(scrolls.getValue(tab)) {
                when (tab) {
                    ProfileTab.BADGES -> BadgesTab(standings)
                    ProfileTab.DRAWINGS -> DrawingsPanel(stats, onShow = { isCollectionOpen = true })
                    ProfileTab.STATISTICS ->
                        StatisticsPanel(
                            stats = stats,
                            summaries = summaries,
                            filter = statsFilter,
                            onFilter = { statsFilter = it },
                        )
                }
            }
        }
    }
    if (isEditing) {
        ProfileDialog(
            profile = profile,
            onSave = { draft -> if (onSave(draft)) isEditing = false },
            onDismiss = { isEditing = false },
        )
    }
    if (isCollectionOpen) DrawingCollectionDialog(stats, onDismiss = { isCollectionOpen = false })
}

/** The parts of the profile page, one tab each. */
internal enum class ProfileTab(@param:StringRes val label: Int) {
    BADGES(R.string.badges_title),
    DRAWINGS(R.string.profile_tab_drawings),
    STATISTICS(R.string.stats_title),
}

private val PAGE_MAX_WIDTH = 1040.dp
private val TAB_LABEL_MIN_SIZE = 11.sp
private const val TAB_LABEL_MAX_LINES = 2

// The header stays put above the tab, which fills the rest of the window and scrolls by itself. When the header leaves
// the tab too little room, in a very short window or with very large text, the whole page scrolls instead, so every
// tab stays in reach.
@Composable
private fun PageLayout(header: @Composable () -> Unit, modifier: Modifier, tab: @Composable () -> Unit) {
    val pageScroll = rememberKeptScroll()
    BoxWithConstraints(modifier) {
        val window = constraints.maxHeight
        val least = with(LocalDensity.current) { TAB_MIN_HEIGHT.roundToPx() }
        Layout(
            content = {
                Column { header() }
                Box { tab() }
            },
            modifier = Modifier.fillMaxWidth().verticalScroll(pageScroll),
        ) { (top, page), parts ->
            val width = parts.maxWidth
            val bar = top.measure(Constraints(maxWidth = width))
            val height = maxOf(a = window - bar.height, b = least)
            val body = page.measure(Constraints.fixed(width = width, height = height))
            layout(width = width, height = bar.height + height) {
                bar.place(x = 0, y = 0)
                body.place(x = 0, y = bar.height)
            }
        }
    }
}

private val TAB_MIN_HEIGHT = 200.dp

@Composable
private fun TabPage(scroll: ScrollState, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .testTag("profile_content")
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        content()
    }
}

// A new window or text size lays the page out anew, and a layout in which it fits resets its scroll position to the
// top. So whenever the room to scroll changes, the scroll returns to the position Player 1 last scrolled to, as far as
// the new layout allows. Positions that only a layout forced are not kept. Player 1 scrolling at the same time wins:
// that cancels only the return, and the new position is kept instead.
@Composable
private fun rememberKeptScroll(): ScrollState {
    val scroll = rememberScrollState()
    val kept = rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scroll, kept) {
        var room = -1
        var restore: Job? = null
        snapshotFlow { scroll.value to scroll.maxValue }
            .collect { (offset, max) ->
                val target = minOf(a = kept.intValue, b = max)
                if (max != room) {
                    room = max
                    restore?.cancel()
                    if (offset != target) restore = launch { scroll.scrollTo(target) }
                } else if (offset != target) {
                    kept.intValue = offset
                }
            }
    }
    return scroll
}

// The way back, Player 1's symbol and name with the badge count, and the edit action in one row. Where the badge count
// does not fit beside the symbol on one line, as in a narrow window with very large text, the name and count take a
// row of their own under the others, so the name still shows.
@Composable
private fun ProfileTopBar(
    profile: PlayerProfile,
    standings: List<BadgeStanding>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    val name = profile.displayName()
    val count = stringResource(R.string.profile_badge_count, standings.count { it.isEarned }, standings.size)
    val countStyle = MaterialTheme.typography.bodySmall
    val measurer = rememberTextMeasurer()
    val countLine =
        remember(count, countStyle, measurer) { measurer.measure(count, countStyle, softWrap = false).size.width }
    val identity: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            Text(
                text = name,
                modifier = Modifier.semantics { heading() }.testTag("profile_page_name"),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = count,
                modifier = Modifier.testTag("profile_badge_count"),
                style = countStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 4.dp)) {
        val room = maxWidth - BAR_BUTTON_SIZE * 2 - BAR_AVATAR_SIZE - BAR_SPACING * 3
        val isCompact = with(LocalDensity.current) { countLine.toDp() } > room
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BAR_SPACING),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("page_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                SymbolAvatar(name = name, seat = 0, symbol = profile.symbol, status = null, size = BAR_AVATAR_SIZE)
                if (isCompact) Spacer(Modifier.weight(1f)) else identity(Modifier.weight(1f))
                IconButton(onClick = onEdit, modifier = Modifier.testTag("profile_edit")) {
                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.profile_edit))
                }
            }
            if (isCompact) identity(Modifier.padding(horizontal = BAR_SPACING))
        }
    }
}

// An icon button's touch target, Player 1's symbol and the room between them in the bar.
private val BAR_BUTTON_SIZE = 48.dp
private val BAR_AVATAR_SIZE = 44.dp
private val BAR_SPACING = 8.dp

@Composable
private fun ProfileTabs(selected: ProfileTab, onSelect: (ProfileTab) -> Unit) {
    val labels = ProfileTab.entries.map { stringResource(it.label) }
    val style = MaterialTheme.typography.titleSmall
    val smallest = style.copy(fontSize = TAB_LABEL_MIN_SIZE)
    val smallestWord = widestWord(labels, smallest)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Measured outside the row: a tab measures its name's intrinsic size, which a BoxWithConstraints cannot give.
    BoxWithConstraints {
        // In whole pixels, as the tab row splits its width, so a name never gets a pixel more here than in its tab.
        val labelPixels =
            (constraints.maxWidth / labels.size - with(density) { TAB_TEXT_PADDING.roundToPx() } * 2).coerceAtLeast(0)
        val labelWidth = with(density) { labelPixels.toDp() }
        // Very large text can leave a name no room even at the smallest size, as a word that does not fit or as more
        // lines than a tab shows; then the tabs scroll sideways instead.
        val isCramped =
            remember(labels, smallest, labelPixels, measurer) {
                labels.any { label ->
                    measurer
                        .measure(text = label, style = smallest, constraints = Constraints(maxWidth = labelPixels))
                        .lineCount > TAB_LABEL_MAX_LINES
                }
            }
        val isScrolling = isCramped || smallestWord > labelWidth
        // A scrolling tab takes its name's width, yet no more than the window: a longer name shrinks or wraps there.
        // The name is capped, not the tab, which would fill all the width it is allowed.
        val nameRoom = maxWidth - TAB_TEXT_PADDING * 2
        // Where each tab lies in the row, left to right in pixels, as last laid out.
        val spans = remember { arrayOfNulls<IntRange>(ProfileTab.entries.size) }
        val tabs: @Composable () -> Unit = {
            ProfileTab.entries.forEach { tab ->
                Tab(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    modifier =
                        Modifier.testTag("profile_tab_${tab.name.lowercase()}").onPlaced { tabPlace ->
                            val left = tabPlace.positionInParent().x.roundToInt()
                            spans[tab.ordinal] = left..left + tabPlace.size.width
                        },
                    text = {
                        val label = labels[tab.ordinal]
                        if (isScrolling) {
                            TabLabel(label, nameRoom, Modifier.widthIn(max = nameRoom))
                        } else {
                            TabLabel(label, labelWidth)
                        }
                    },
                )
            }
        }
        if (isScrolling) {
            ScrollingTabRow(
                selected = selected,
                spans = spans,
                window = constraints.maxWidth,
                labels = labels,
                tabs = tabs,
            )
        } else {
            PrimaryTabRow(
                selectedTabIndex = selected.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                tabs = tabs,
            )
        }
    }
}

// Material brings the selected tab into view only when the selection changes. So once a new window width, text size
// or language is laid out, the row scrolls the selected tab into view itself, by where spans says each tab lies. The
// row stays composed, so a tab focused from a keyboard keeps its focus.
@Composable
private fun ScrollingTabRow(
    selected: ProfileTab,
    spans: Array<IntRange?>,
    window: Int,
    labels: List<String>,
    tabs: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(key1 = window, key2 = density, key3 = labels) {
        withFrameNanos {}
        spans[selected.ordinal]?.let { span ->
            when {
                span.first < scroll.value -> scroll.scrollTo(span.first)
                span.last > scroll.value + window -> scroll.scrollTo(span.last - window)
            }
        }
    }
    PrimaryScrollableTabRow(
        selectedTabIndex = selected.ordinal,
        scrollState = scroll,
        containerColor = MaterialTheme.colorScheme.background,
        edgePadding = 0.dp,
        tabs = tabs,
    )
}

// Material's padding on each side of a tab's name.
private val TAB_TEXT_PADDING = 16.dp

// A tab's name on one line, shrunk a little when long. Only a name that does not fit even then wraps, between its
// words, so a single word never breaks.
@Composable
private fun TabLabel(label: String, width: Dp, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.titleSmall
    val locale = LocalConfiguration.current.locales[0]
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val smallest =
        remember(label, style, measurer, density) {
            val layout =
                measurer.measure(text = label, style = style.copy(fontSize = TAB_LABEL_MIN_SIZE), softWrap = false)
            with(density) { layout.size.width.toDp() }
        }
    val isWrapping = smallest > width && label.unbreakablePieces(locale).size > 1
    Text(
        text = label,
        modifier = modifier,
        style = style,
        maxLines = if (isWrapping) TAB_LABEL_MAX_LINES else 1,
        textAlign = TextAlign.Center,
        autoSize = TextAutoSize.StepBased(minFontSize = TAB_LABEL_MIN_SIZE, maxFontSize = style.fontSize),
    )
}

/** Player 1's statistics as saved, following each recorded game while shown. */
@Stable
private class PlayerStatsState(private val repository: PlayerStatsRepository) {
    var stats by mutableStateOf(repository.load())
        private set

    fun refresh() {
        stats = repository.load()
    }
}

@Composable
internal fun rememberPlayerStats(): PlayerStats {
    val context = LocalContext.current
    val repository = remember(context) { PlayerStatsRepository(context) }
    val state = remember(repository) { PlayerStatsState(repository) }
    DisposableEffect(repository, state) {
        // A game may have been recorded between the first load and this observer.
        state.refresh()
        val stop = repository.observe(state::refresh)
        onDispose { stop() }
    }
    return state.stats
}
