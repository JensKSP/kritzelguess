/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R

/**
 * Players whose drawings this device chose not to see. Google Play asks apps with shared drawings for a way to block
 * other players' content; with no server, hiding on this device is that block. It lasts until the player leaves Play
 * together, so a later match against the same players stays hidden too.
 */
@Stable
internal class HiddenReplays(private val hiddenIds: SnapshotStateList<String>, private val selfId: String) {
    fun isHidden(playerId: String): Boolean = playerId in hiddenIds

    fun canHide(playerId: String): Boolean = playerId != selfId

    fun hide(playerId: String) {
        if (canHide(playerId) && playerId !in hiddenIds) hiddenIds += playerId
    }

    fun show(playerId: String) {
        hiddenIds -= playerId
    }
}

internal val LocalHiddenReplays = staticCompositionLocalOf<HiddenReplays?> { null }

@Composable
internal fun rememberHiddenReplays(selfId: String): HiddenReplays {
    val ids =
        rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
            mutableStateListOf<String>()
        }
    return remember(ids, selfId) { HiddenReplays(ids, selfId) }
}

/** Shown in the enlarged replay, so the grid keeps the size the one-screen layout checks rely on. */
@Composable
internal fun HideReplayButton(playerId: String, name: String, onHidden: () -> Unit) {
    val hidden = LocalHiddenReplays.current ?: return
    if (!hidden.canHide(playerId)) return
    TextButton(
        onClick = {
            hidden.hide(playerId)
            onHidden()
        },
        modifier = Modifier.testTag("multiplayer_replay_hide"),
    ) {
        Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(R.string.multiplayer_replay_hide, name), Modifier.padding(start = 6.dp))
    }
}

@Composable
internal fun HiddenReplayPlaceholder(playerId: String, name: String, aspectRatio: Float) {
    val hidden = LocalHiddenReplays.current ?: return
    Column(
        Modifier.fillMaxWidth().aspectRatio(aspectRatio).testTag("multiplayer_replay_hidden_$playerId"),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Text(
            stringResource(R.string.multiplayer_replay_hidden),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = { hidden.show(playerId) }) {
            Text(stringResource(R.string.multiplayer_replay_show, name), textAlign = TextAlign.Center)
        }
    }
}
