/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerStatsRepository
import de.koehlerspeyer.games.kritzelguess.game.BadgeStanding
import de.koehlerspeyer.games.kritzelguess.game.PlayerStats
import de.koehlerspeyer.games.kritzelguess.game.badgeStandings
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

/**
 * Player 1's page: the profile with its edit action, the felt hat with the earned pins, every badge, the statistics and
 * the drawings collection. Looking at it changes nothing: new badges stay new until their ceremony.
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
    var statsFilter by rememberStatsFilter()
    val standings = remember(stats) { stats.badgeStandings() }
    val sections =
        ProfileSections(
            header = { ProfileHeader(profile, standings, onEdit = { isEditing = true }) },
            hat = { ProfileHat(standings, Modifier.widthIn(max = HAT_MAX_WIDTH).fillMaxWidth()) },
            badges = { columns -> BadgeBoard(standings, columns) },
            statistics = { columns ->
                StatisticsPanel(stats = stats, columns = columns, filter = statsFilter, onFilter = { statsFilter = it })
            },
            drawings = { DrawingsPanel(stats, onShow = { isCollectionOpen = true }) },
        )
    // Each layout keeps its scroll position while a resized window shows the other one.
    val tallScroll = rememberScrollState()
    val wideScrolls = WideScrolls(side = rememberScrollState(), main = rememberScrollState())
    BoxWithConstraints(Modifier.fillMaxSize().testTag("profile_page")) {
        if (maxWidth >= WIDE_MIN_WIDTH && maxWidth > maxHeight) {
            WideProfile(onBack = onBack, sections = sections, scrolls = wideScrolls)
        } else {
            TallProfile(
                onBack = onBack,
                sections = sections,
                isLarge = maxWidth >= LARGE_MIN_WIDTH,
                scroll = tallScroll,
            )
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

private data class ProfileSections(
    val header: @Composable () -> Unit,
    val hat: @Composable () -> Unit,
    val badges: @Composable (columns: Int) -> Unit,
    val statistics: @Composable (columns: Int) -> Unit,
    val drawings: @Composable () -> Unit,
)

private val WIDE_MIN_WIDTH = 840.dp
private val LARGE_MIN_WIDTH = 600.dp
private val TALL_MAX_WIDTH = 760.dp
private val WIDE_MAX_WIDTH = 1440.dp
private val HAT_MAX_WIDTH = 400.dp
private const val LARGE_BADGE_COLUMNS = 2
private const val PHONE_STAT_COLUMNS = 2
private const val LARGE_STAT_COLUMNS = 4
private const val WIDE_STAT_COLUMNS = 3

// Phones and portrait tablets: one column that scrolls, two badge columns once there is room.
@Composable
private fun TallProfile(onBack: () -> Unit, sections: ProfileSections, isLarge: Boolean, scroll: ScrollState) {
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = TALL_MAX_WIDTH).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            PageBackButton(onBack)
            sections.header()
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { sections.hat() }
            sections.badges(if (isLarge) LARGE_BADGE_COLUMNS else 1)
            sections.statistics(if (isLarge) LARGE_STAT_COLUMNS else PHONE_STAT_COLUMNS)
            sections.drawings()
        }
    }
}

// Landscape tablets and desktop windows: the profile, hat and collection beside the badges and statistics.
@Composable
private fun WideProfile(onBack: () -> Unit, sections: ProfileSections, scrolls: WideScrolls) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.widthIn(max = WIDE_MAX_WIDTH).fillMaxWidth()) { PageBackButton(onBack) }
        Row(
            Modifier.widthIn(max = WIDE_MAX_WIDTH).fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            ProfileColumn(Modifier.weight(SIDE_SHARE), scrolls.side) {
                sections.header()
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { sections.hat() }
                sections.drawings()
            }
            ProfileColumn(Modifier.weight(1f - SIDE_SHARE), scrolls.main) {
                sections.badges(LARGE_BADGE_COLUMNS)
                sections.statistics(WIDE_STAT_COLUMNS)
            }
        }
    }
}

private const val SIDE_SHARE = .4f

private data class WideScrolls(val side: ScrollState, val main: ScrollState)

@Composable
private fun ProfileColumn(modifier: Modifier, scroll: ScrollState, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxHeight().verticalScroll(scroll).padding(PaddingValues(top = 8.dp, bottom = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        content()
    }
}

// A sticker card like the Home menu: symbol, name, how many badges are earned and the edit action.
@Composable
private fun ProfileHeader(profile: PlayerProfile, standings: List<BadgeStanding>, onEdit: () -> Unit) {
    val name = profile.displayName()
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier.fillMaxWidth().comicShadow(shape, LocalDoodlePalette.current.shadow, 6.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
            Row(
                Modifier.padding(start = 18.dp, top = 14.dp, end = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SymbolAvatar(name = name, seat = 0, symbol = profile.symbol, status = null, size = 72.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = name,
                        modifier = Modifier.semantics { heading() }.testTag("profile_page_name"),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.profile_badge_count,
                                standings.count { it.isEarned },
                                standings.size,
                            ),
                        modifier = Modifier.testTag("profile_badge_count"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = onEdit,
                modifier =
                    Modifier.padding(start = 18.dp, top = 12.dp, end = 18.dp, bottom = 14.dp)
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_edit"),
                shape = MaterialTheme.shapes.medium,
                border = inkBorder(),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.profile_edit))
            }
        }
    }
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
