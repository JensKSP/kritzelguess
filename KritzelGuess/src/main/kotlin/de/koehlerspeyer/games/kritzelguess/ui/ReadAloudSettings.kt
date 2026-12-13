/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.RautenWeiss

/**
 * The language button with the switch for reading the word aloud beside it, as the voice speaks the language chosen
 * there. The switch is the speaker sticker of the game screen, so it takes no extra line in the phone dialog. A narrow
 * column of the wide options panel, which has room below, gets the switch under the button with its name beside it.
 * Where the language has no voice, a note under them offers the speech engine's voice downloads.
 */
@Composable
internal fun LanguageAndVoiceSettings(preferences: HomePreferences, isStacked: Boolean = false) {
    val switch =
        @Composable {
            ReadAloudSwitch(isOn = preferences.isReadAloudEnabled, onChange = preferences.onReadAloud)
        }
    if (isStacked) {
        LanguageSettings()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            switch()
            // The switch already carries this name for TalkBack.
            Text(
                text = stringResource(R.string.read_aloud_setting),
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
                style = MaterialTheme.typography.titleSmall,
            )
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LanguageSettings(Modifier.weight(1f))
            switch()
        }
    }
    if (isVoiceMissing(preferences)) NoVoiceNote()
}

/** Whether reading aloud is on but the language on screen has no voice, so the options show the download note. */
@Composable
internal fun isVoiceMissing(preferences: HomePreferences) =
    preferences.isReadAloudEnabled && LocalPromptVoice.current.isMissing

// Sky blue with waves while on, like the speaker beside the prompt; white and struck through while off.
@Composable
private fun ReadAloudSwitch(isOn: Boolean, onChange: (Boolean) -> Unit) {
    val label = stringResource(R.string.read_aloud_setting)
    Surface(
        modifier = Modifier.size(48.dp).rotate(SPEAKER_TILT_DEGREES).comicShadow(CircleShape, Ink, 3.dp),
        shape = CircleShape,
        color = if (isOn) Himmelblau else RautenWeiss,
        border = BorderStroke(2.dp, Ink),
    ) {
        SpeakerGlyph(
            isSpeaking = false,
            color = Ink,
            isMuted = !isOn,
            modifier =
                Modifier.toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
                    .semantics { contentDescription = label }
                    .testTag("read_aloud_toggle")
                    .padding(11.dp),
        )
    }
}

@Composable
private fun NoVoiceNote() {
    val voice = LocalPromptVoice.current
    val context = LocalContext.current
    // The note keeps the full width, so a long word never breaks; the button sits under it like a dialog's action.
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.read_aloud_no_voice),
            modifier = Modifier.testTag("read_aloud_no_voice"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = {
                if (!voice.openInstaller(context)) {
                    Toast.makeText(context, R.string.read_aloud_no_installer, Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.align(Alignment.End).testTag("install_voice"),
        ) {
            Text(stringResource(R.string.read_aloud_install_voice))
        }
    }
}
