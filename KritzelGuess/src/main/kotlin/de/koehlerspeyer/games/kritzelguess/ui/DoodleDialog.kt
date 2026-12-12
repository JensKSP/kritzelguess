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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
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
 * a short Bavarian aside above the title, such as "Pfiat di already?" before leaving.
 */
internal data class DialogParts(
    val icon: (@Composable () -> Unit)? = null,
    val buttons: (@Composable () -> Unit)? = null,
    val dismissal: Dismissal = Dismissal.Anywhere,
    val maxWidth: Dp = DialogWidth,
    val isScrollable: Boolean = true,
    val alignment: Alignment.Horizontal = Alignment.Start,
    val kicker: String? = null,
)

private val DialogWidth = 420.dp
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
        StickerCard(modifier.padding(horizontal = if (isWide) 24.dp else 0.dp).widthIn(max = parts.maxWidth)) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                parts.icon?.let { DialogPicture(it) }
                parts.kicker?.let { kicker ->
                    Text(
                        text = kicker,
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
            Column(
                modifier =
                    Modifier.weight(1f, fill = false)
                        .fillMaxWidth()
                        .then(if (parts.isScrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                horizontalAlignment = parts.alignment,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
            parts.buttons?.invoke()
        }
    }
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

// Tall windows hang the icon in a painted house window; short ones keep the plain sticker.
@Composable
private fun DialogPicture(icon: @Composable () -> Unit) {
    val minHeight = with(LocalDensity.current) { PaintedWindowMinHeight.roundToPx() }
    if (LocalWindowInfo.current.containerSize.height >= minHeight) {
        PaintedWindow(icon = icon)
    } else {
        icon()
    }
}
