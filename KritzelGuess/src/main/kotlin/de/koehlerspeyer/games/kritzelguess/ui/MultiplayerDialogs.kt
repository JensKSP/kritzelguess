/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.ConnectionVerification

/** The host lets a new player in by name; the joining guest already chose this lobby and is not asked. */
@Composable
internal fun JoinRequestDialog(pending: ConnectionVerification, onConnection: (Boolean) -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.mp_join_request, pending.name),
        onDismiss = { onConnection(false) },
        parts =
            DialogParts(
                icon = {
                    HeroIcon(
                        icon = Icons.Rounded.PersonAdd,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("multiplayer_join_request"),
                    )
                },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.mp_let_in),
                                onClick = { onConnection(true) },
                                tag = "multiplayer_confirm",
                            ),
                        dismiss =
                            DialogAction(
                                text = stringResource(R.string.mp_decline),
                                onClick = { onConnection(false) },
                                tag = "multiplayer_cancel",
                            ),
                    )
                },
                dismissal = Dismissal.Never,
            ),
    ) {
        Text(
            stringResource(R.string.mp_join_known_person),
            Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

/** Only the host is asked, because leaving ends the group for everyone. */
@Composable
internal fun LeaveDialog(isHost: Boolean, onDismiss: () -> Unit, onLeave: () -> Unit) {
    DoodleDialog(
        title = stringResource(R.string.mp_leave_title),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                kicker = stringResource(R.string.dialog_leave_kicker),
                isPainted = true,
                icon = {
                    HeroIcon(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                buttons = {
                    DialogButtons(
                        confirm =
                            DialogAction(
                                text = stringResource(R.string.mp_leave),
                                onClick = onLeave,
                                tag = "multiplayer_leave_confirm",
                            ),
                        dismiss =
                            DialogAction(
                                text = stringResource(R.string.mp_cancel),
                                onClick = onDismiss,
                                tag = "multiplayer_leave_cancel",
                            ),
                        isDestructive = true,
                    )
                },
            ),
    ) {
        Text(
            stringResource(if (isHost) R.string.mp_leave_body else R.string.mp_leave_guest_body),
            modifier = Modifier.fillMaxWidth().testTag("multiplayer_leave_dialog"),
            textAlign = TextAlign.Center,
        )
    }
}

/** Connection news such as removal, a full lobby or a closed lobby, until the player taps OK. */
@Composable
internal fun NoticeDialog(notice: Int, onDismiss: () -> Unit) {
    DoodleDialog(
        title = stringResource(noticeTitle(notice)),
        onDismiss = onDismiss,
        parts =
            DialogParts(
                icon = {
                    HeroIcon(
                        icon = noticeIcon(notice),
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                    )
                },
                buttons = { DialogCloseButton(stringResource(R.string.mp_ok), onDismiss) },
            ),
    ) {
        Text(
            stringResource(notice),
            Modifier.fillMaxWidth().testTag("multiplayer_notice"),
            textAlign = TextAlign.Center,
        )
    }
}

private fun noticeIcon(notice: Int): ImageVector =
    when (notice) {
        R.string.mp_connection_removed -> Icons.Rounded.PersonRemove
        R.string.mp_connection_closed -> Icons.AutoMirrored.Rounded.Logout
        R.string.mp_connection_lost,
        R.string.mp_connection_defeat_body -> Icons.Rounded.LinkOff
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
        R.string.mp_connection_lost,
        R.string.mp_connection_defeat_body -> R.string.mp_notice_left_title
        R.string.mp_connection_full,
        R.string.mp_connection_rejected,
        R.string.mp_connection_cancelled -> R.string.mp_notice_join_title
        else -> R.string.mp_notice_connection_title
    }

/** A quiet text button for the secondary way out of a dialog or panel. */
@Composable
internal fun LeaveTextButton(onLeave: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onLeave, modifier = modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.mp_leave))
    }
}
