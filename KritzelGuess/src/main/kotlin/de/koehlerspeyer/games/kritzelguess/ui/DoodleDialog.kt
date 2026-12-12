/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

/** How a [DoodleDialog] may be closed without one of its buttons. */
internal enum class Dismissal {
    /** Back and a tap beside the dialog both close it. */
    Anywhere,

    /** Back closes it, but a stray tap beside it does nothing. */
    BackOnly,

    /** Only the dialog's own buttons close it, for pauses and verification the game must resolve. */
    Never,
}

/**
 * The optional parts of a [DoodleDialog]: a round [icon] above the title, [buttons] pinned under the body, how it may
 * be dismissed, and how wide it gets. Content that scrolls by itself, such as a leaderboard, sets [isScrollable] to
 * false and fills the body with a weight. [alignment] centers short status content such as a pause notice. [kicker] is
 * a short Bavarian aside above the title, such as "Pfiat di already?" before leaving. [isPainted] hangs the icon in a
 * painted house window when the dialog is tall enough; only dialogs with a plain icon on the white pane set it.
 */
internal data class DialogParts(
    val icon: (@Composable () -> Unit)? = null,
    val buttons: (@Composable () -> Unit)? = null,
    val dismissal: Dismissal = Dismissal.Anywhere,
    val maxWidth: Dp = DialogWidth,
    val isScrollable: Boolean = true,
    val alignment: Alignment.Horizontal = Alignment.Start,
    val kicker: String? = null,
    val isPainted: Boolean = false,
)

private val DialogWidth = 420.dp
private val ShortDialogHeight = 360.dp
private val PaintedWindowMinHeight = 560.dp

/**
 * The one dialog of the game: an ink-outlined sticker with a centered title, a body that scrolls when it is long and
 * the [DialogParts] around it. Only the body scrolls, so the title and the way out stay in reach on a short window.
 */
@Composable
internal fun DoodleDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    parts: DialogParts = DialogParts(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isWide = parts.maxWidth > DialogWidth
    Dialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                dismissOnBackPress = parts.dismissal != Dismissal.Never,
                dismissOnClickOutside = parts.dismissal == Dismissal.Anywhere,
                usePlatformDefaultWidth = !isWide,
            ),
    ) {
        BoxWithConstraints {
            // A short window, or a keyboard taking the room, would squeeze the body to nothing between the pinned
            // header and buttons. There the icon goes and the whole card scrolls instead.
            val isShort = maxHeight < ShortDialogHeight
            // Only a tall dialog area has room for the painted house window, so a keyboard or a short window keeps the
            // plain sticker.
            val isPainted = parts.isPainted && maxHeight >= PaintedWindowMinHeight
            StickerCard(modifier.padding(horizontal = if (isWide) 24.dp else 0.dp).widthIn(max = parts.maxWidth)) {
                if (isShort && parts.isScrollable) {
                    ScrollingDialogContent(title, parts, content)
                } else {
                    PinnedDialogContent(
                        title = title,
                        parts = parts,
                        icon = if (isShort) null else parts.icon?.let { icon -> dialogPicture(icon, isPainted) },
                        content = content,
                    )
                }
            }
        }
    }
}

// Short windows: title, body and buttons scroll together, and the icon stays out.
@Composable
private fun ColumnScope.ScrollingDialogContent(
    title: String,
    parts: DialogParts,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DialogHeading(title, parts.kicker, Modifier.align(Alignment.CenterHorizontally))
        DialogBody(parts, Modifier, content)
        parts.buttons?.invoke()
    }
}

// The usual layout: icon and title on top, the body scrolling between them and the pinned buttons.
@Composable
private fun ColumnScope.PinnedDialogContent(
    title: String,
    parts: DialogParts,
    icon: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    icon?.let { Box(Modifier.align(Alignment.CenterHorizontally)) { it() } }
    DialogHeading(title, parts.kicker, Modifier.align(Alignment.CenterHorizontally))
    val scroll = if (parts.isScrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier
    DialogBody(parts = parts, modifier = Modifier.weight(1f, fill = false).then(scroll), content = content)
    parts.buttons?.invoke()
}

// The title, with the optional dialect kicker above it in the aside color.
@Composable
private fun DialogHeading(title: String, kicker: String?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        kicker?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = LocalDoodlePalette.current.aside,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun DialogBody(parts: DialogParts, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = parts.alignment,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/**
 * A quiet outlined way back beside the filled main action. [isDestructive] paints the main action in the error colors
 * when it ends or leaves something.
 */
@Composable
internal fun DialogButtons(confirm: DialogAction, dismiss: DialogAction, isDestructive: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = dismiss.onClick,
            enabled = dismiss.isEnabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(dismiss.tagModifier),
            border = inkBorder(),
        ) {
            Text(dismiss.text, textAlign = TextAlign.Center)
        }
        Button(
            onClick = confirm.onClick,
            enabled = confirm.isEnabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(confirm.tagModifier),
            colors =
                if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
        ) {
            Text(confirm.text, textAlign = TextAlign.Center)
        }
    }
}

/** The single full-width action of a dialog that only informs, such as Close or OK. */
@Composable
internal fun DialogCloseButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 48.dp)) {
        Text(text, textAlign = TextAlign.Center)
    }
}

/** A stacked list of full-width actions, the first one filled, for dialogs with three ways forward. */
@Composable
internal fun DialogButtonColumn(vararg actions: DialogAction) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { index, action ->
            val modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).then(action.tagModifier)
            if (index == 0) {
                Button(onClick = action.onClick, modifier = modifier) {
                    Text(action.text, textAlign = TextAlign.Center)
                }
            } else {
                OutlinedButton(onClick = action.onClick, modifier = modifier, border = inkBorder()) {
                    Text(action.text, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** The round sticker icon on top of a dialog; mustard unless the dialog warns. */
@Composable
internal fun DialogIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) = HeroIcon(icon = icon, container = container, content = content, modifier = modifier)

/** One button of a dialog; [tag] names it for tests. */
internal class DialogAction(
    val text: String,
    val onClick: () -> Unit,
    val tag: String? = null,
    val isEnabled: Boolean = true,
) {
    val tagModifier: Modifier
        get() = tag?.let { Modifier.testTag(it) } ?: Modifier
}

// Dialogs that ask for it hang the icon in a painted house window when there is room; others keep the plain sticker.
private fun dialogPicture(icon: @Composable () -> Unit, isPainted: Boolean): @Composable () -> Unit =
    if (isPainted) {
        { PaintedWindow(icon = icon) }
    } else {
        icon
    }
