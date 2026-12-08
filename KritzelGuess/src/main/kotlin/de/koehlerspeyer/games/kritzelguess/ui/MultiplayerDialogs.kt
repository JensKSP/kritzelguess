/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.ConnectionVerification

/**
 * A sticker dialog with an icon, a short title and actions underneath. [isDismissible] keeps pauses and verification on
 * screen until the game or the player resolves them.
 */
@Composable
internal fun MultiplayerDialog(
    icon: (@Composable () -> Unit)?,
    title: String,
    onDismiss: () -> Unit,
    isDismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = isDismissible, dismissOnClickOutside = isDismissible),
    ) {
        StickerCard(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                icon?.invoke()
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                content()
            }
        }
    }
}

/** Both players compare the code before the first connection is trusted. */
@Composable
internal fun VerificationDialog(pending: ConnectionVerification, onConnection: (Boolean) -> Unit) {
    MultiplayerDialog(
        icon = {
            HeroIcon(
                icon = Icons.Rounded.Pin,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
        title = stringResource(R.string.mp_verification_title),
        onDismiss = { onConnection(false) },
        isDismissible = false,
    ) {
        Text(pending.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer,
            border = inkBorder(),
        ) {
            Text(
                text = pending.code,
                style = MaterialTheme.typography.displaySmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).testTag("multiplayer_code"),
            )
        }
        Text(stringResource(R.string.mp_verification_code), textAlign = TextAlign.Center)
        DialogButtons(
            confirm = stringResource(R.string.mp_confirm),
            onConfirm = { onConnection(true) },
            tagPrefix = "multiplayer",
            dismiss = stringResource(R.string.mp_cancel),
            onDismiss = { onConnection(false) },
        )
    }
}

/** Only the host is asked, because leaving ends the group for everyone. */
@Composable
internal fun LeaveDialog(isHost: Boolean, onDismiss: () -> Unit, onLeave: () -> Unit) {
    MultiplayerDialog(
        icon = {
            HeroIcon(
                icon = Icons.AutoMirrored.Rounded.Logout,
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        },
        title = stringResource(R.string.mp_leave_title),
        onDismiss = onDismiss,
    ) {
        Text(
            stringResource(if (isHost) R.string.mp_leave_body else R.string.mp_leave_guest_body),
            modifier = Modifier.testTag("multiplayer_leave_dialog"),
            textAlign = TextAlign.Center,
        )
        DialogButtons(
            confirm = stringResource(R.string.mp_leave),
            onConfirm = onLeave,
            tagPrefix = "multiplayer_leave",
            dismiss = stringResource(R.string.mp_cancel),
            onDismiss = onDismiss,
        )
    }
}

/** Connection news such as removal, a full lobby or a closed lobby, until the player taps OK. */
@Composable
internal fun NoticeDialog(notice: Int, onDismiss: () -> Unit) {
    MultiplayerDialog(
        icon = {
            HeroIcon(
                icon = noticeIcon(notice),
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
            )
        },
        title = stringResource(noticeTitle(notice)),
        onDismiss = onDismiss,
    ) {
        Text(stringResource(notice), Modifier.testTag("multiplayer_notice"), textAlign = TextAlign.Center)
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.mp_ok))
        }
    }
}

private fun noticeIcon(notice: Int): ImageVector =
    when (notice) {
        R.string.mp_connection_removed -> Icons.Rounded.PersonRemove
        R.string.mp_connection_closed -> Icons.AutoMirrored.Rounded.Logout
        R.string.mp_connection_lost -> Icons.Rounded.LinkOff
        R.string.mp_connection_full,
        R.string.mp_connection_rejected,
        R.string.mp_connection_cancelled -> Icons.Rounded.Block
        R.string.mp_connection_failed,
        R.string.mp_connection_service_failed -> Icons.Rounded.SyncProblem
        R.string.mp_incompatible -> Icons.Rounded.Warning
        else -> Icons.Rounded.Info
    }

private fun noticeTitle(notice: Int): Int =
    when (notice) {
        R.string.mp_connection_removed,
        R.string.mp_connection_closed,
        R.string.mp_connection_lost -> R.string.mp_notice_left_title
        R.string.mp_connection_full,
        R.string.mp_connection_rejected,
        R.string.mp_connection_cancelled -> R.string.mp_notice_join_title
        else -> R.string.mp_notice_connection_title
    }

@Composable
internal fun DialogButtons(
    confirm: String,
    onConfirm: () -> Unit,
    tagPrefix: String,
    dismiss: String,
    onDismiss: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("${tagPrefix}_cancel"),
            border = inkBorder(),
        ) {
            Text(dismiss, textAlign = TextAlign.Center)
        }
        Button(
            onClick = onConfirm,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("${tagPrefix}_confirm"),
        ) {
            Text(confirm, textAlign = TextAlign.Center)
        }
    }
}

/** A quiet text button for the secondary way out of a dialog or panel. */
@Composable
internal fun LeaveTextButton(onLeave: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onLeave, modifier = modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.mp_leave))
    }
}
