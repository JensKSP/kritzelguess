/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.data.PlayerRepository
import de.koehlerspeyer.games.kritzelguess.data.profileName
import de.koehlerspeyer.games.kritzelguess.game.limitPlayerName
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol

/** Player 1's saved profile for the screens. Saving writes it at once and ends the first-start page. */
@Stable
internal class ProfileState(private val repository: PlayerRepository) {
    var profile by mutableStateOf(repository.profile())
        private set

    var isConfirmed by mutableStateOf(repository.isProfileConfirmed())
        private set

    /**
     * Saves [draft] and reports whether it did. It refuses a name that became empty with the last keystroke, and an
     * edit that started before another window saved, which would otherwise undo that save. Either way the screens then
     * show the saved profile, so a refused edit restarts from it.
     */
    fun save(draft: ProfileDraft): Boolean {
        val updated = draft.toProfile()
        val isSaved = updated.name.isNotEmpty() && repository.profile() == draft.base
        if (isSaved) repository.saveProfile(updated)
        refresh()
        return isSaved
    }

    /** Player 1's name as saved at this moment, for a game that starts now: another window may have saved since. */
    fun currentName(fallback: String): String {
        refresh()
        return profile.name.ifBlank { fallback }
    }

    fun refresh() {
        profile = repository.profile()
        isConfirmed = repository.isProfileConfirmed()
    }
}

/** Follows saved changes, so a second window of the app never plays under an older profile. */
@Composable
internal fun rememberProfileState(): ProfileState {
    val context = LocalContext.current
    val repository = remember(context) { PlayerRepository(context) }
    val state = remember(repository) { ProfileState(repository) }
    DisposableEffect(repository, state) {
        val stop = repository.observe(state::refresh)
        onDispose { stop() }
    }
    return state
}

/** The name games show for Player 1; only a profile that was never saved falls back to "Player 1". */
@Composable
internal fun PlayerProfile.displayName(): String = name.ifBlank { stringResource(R.string.player_number, 1) }

/** An unsaved edit of [base], the saved profile it started from, that survives rotation; the name is required. */
@Stable
internal class ProfileDraft(val base: PlayerProfile) {
    var name by mutableStateOf(base.name)
    var symbol by mutableStateOf(base.symbol)

    // Judged on the name as it will be saved, so a name of only spaces or control characters is not complete.
    val isComplete
        get() = profileName(name).isNotEmpty()

    fun toProfile() = PlayerProfile(name = profileName(name), symbol = symbol)

    companion object {
        /**
         * Brings an edit back after Android recreates the app, but only while [current] is still the profile it started
         * from. Otherwise another window saved in between, and the old edit would undo that save.
         */
        fun saver(current: PlayerProfile) =
            listSaver<ProfileDraft, String>(
                save = { listOf(it.base.name, it.base.symbol.name, it.name, it.symbol.name) },
                restore = { (baseName, baseSymbol, savedName, savedSymbol) ->
                    ProfileDraft(current).apply {
                        if (PlayerProfile(baseName, PlayerSymbol.fromSaved(baseSymbol)) == current) {
                            name = savedName
                            symbol = PlayerSymbol.fromSaved(savedSymbol)
                        }
                    }
                },
            )
    }
}

// A profile saved in another window restarts the draft, so saving here never brings back a name or symbol
// that was already replaced there.
@Composable
internal fun rememberProfileDraft(initial: PlayerProfile): ProfileDraft =
    rememberSaveable(initial, saver = ProfileDraft.saver(initial)) { ProfileDraft(initial) }

/** The name field and the symbol grid, shared by the first-start page and the edit dialog. */
@Composable
internal fun ProfileEditor(draft: ProfileDraft) {
    // An empty field on the first start is an invitation; it turns red only once the player has cleared it.
    var hasTyped by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { typed ->
                hasTyped = true
                draft.name = limitPlayerName(typed)
            },
            label = { Text(stringResource(R.string.mp_nickname)) },
            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
            singleLine = true,
            isError = hasTyped && !draft.isComplete,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().testTag("profile_name"),
        )
        Text(stringResource(R.string.mp_symbol_title), style = MaterialTheme.typography.titleSmall)
        SymbolGrid(name = draft.name, selected = draft.symbol) { draft.symbol = it }
    }
}

/** Changes Player 1's name and symbol from Home; nothing is saved until the player confirms. */
@Composable
internal fun ProfileDialog(profile: PlayerProfile, onSave: (ProfileDraft) -> Unit, onDismiss: () -> Unit) {
    val draft = rememberProfileDraft(profile)
    DoodleDialog(
        title = stringResource(R.string.profile_title),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                icon = {
                    PlayerAvatar(name = draft.name, seat = 0, symbol = draft.symbol, status = null, size = 56.dp)
                },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.profile_save),
                                onClick = { onSave(draft) },
                                tag = "profile_save",
                                isEnabled = draft.isComplete,
                            ),
                        dismiss =
                            DialogAction(text = stringResource(R.string.cancel_player_setup), onClick = onDismiss),
                    )
                },
                dismissal = Dismissal.BackOnly,
            ),
    ) {
        Text(
            stringResource(R.string.profile_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProfileEditor(draft)
    }
}
