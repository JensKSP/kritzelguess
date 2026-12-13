/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
 * painted house window when the dialog is tall enough; only dialogs with a plain icon on the white pane set it. Short
 * content under a title that may run long, such as a badge's details, sets [isHeadingScrolling]: then the icon and
 * title scroll with the body, and only the buttons stay pinned.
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
    val isHeadingScrolling: Boolean = false,
)

private val DialogWidth = 420.dp
internal val ShortDialogHeight = 360.dp

// The room between the icon, title, body and buttons.
private val SECTION_GAP = 12.dp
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
    CountOpenDialog()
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
            val picture = dialogPicture(parts, maxHeight)
            StickerCard(modifier.padding(horizontal = if (isWide) 24.dp else 0.dp).widthIn(max = parts.maxWidth)) {
                DialogLayout(
                    isShort = isShort && parts.isScrollable,
                    title = title,
                    parts = parts,
                    icon = picture,
                    content = content,
                )
            }
        }
    }
}

/**
 * Lays out the card for the window height. Usually the icon and title sit on top, the body scrolls between them and the
 * buttons stay pinned. On a short window the icon goes and title, body and buttons scroll together. Both layouts are
 * one tree in which only the modifiers change, so a text field keeps its focus and keyboard when the keyboard itself
 * makes the window short. The scroll moves between the card and the body as the window changes, without leaving either
 * shifted by the other's last position. The scroll positions outlast a switch between layouts and a window in which
 * everything fits, so the reader keeps their place; the short layout and the one that scrolls the heading with the body
 * share theirs, as both scroll the title and body. That layout is a tree of its own, so a button with a keyboard's
 * focus takes it back when the window switches to or from it.
 */
@Composable
internal fun ColumnScope.DialogLayout(
    isShort: Boolean,
    title: String,
    parts: DialogParts,
    icon: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The icon's height where a layout scrolls it above the title, so the reader's place is kept by the title as the
    // icon comes and goes with the window's height.
    var iconHeight by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { SECTION_GAP.roundToPx() }
    val isIconScrolling = parts.isHeadingScrolling && !isShort && icon != null
    val cardScroll = rememberKeptScroll(above = { if (isIconScrolling) iconHeight + gap else 0 })
    val buttonFocus = remember { DialogButtonFocus() }
    val buttons = remember(parts.buttons) { buttonFocus.keeping(parts.buttons) }
    val bodyScroll = rememberKeptScroll()
    if (parts.isHeadingScrolling && !isShort) {
        val measured = icon?.let { draw ->
            @Composable { Box(Modifier.onSizeChanged { iconHeight = it.height }) { draw() } }
        }
        ScrollingHeadingLayout(
            title = title,
            parts = parts.copy(buttons = buttons),
            icon = measured,
            scroll = cardScroll,
            content = content,
        )
        return
    }
    val bodyModifier =
        (if (isShort) Modifier else Modifier.weight(1f, fill = false)).verticalScrollWhile(
            isActive = !isShort && parts.isScrollable,
            state = bodyScroll,
        )
    Column(
        Modifier.weight(1f, fill = false).verticalScrollWhile(isActive = isShort, state = cardScroll),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!isShort) icon?.let { Box(Modifier.align(Alignment.CenterHorizontally)) { it() } }
        DialogHeading(title, parts.kicker, Modifier.align(Alignment.CenterHorizontally))
        DialogBody(parts, bodyModifier, content)
        buttons?.invoke()
    }
}

// Icon, title and body scroll together above the pinned buttons, so a long title never squeezes the body out.
@Composable
private fun ColumnScope.ScrollingHeadingLayout(
    title: String,
    parts: DialogParts,
    icon: (@Composable () -> Unit)?,
    scroll: ScrollState,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(SECTION_GAP),
        ) {
            icon?.let { Box(Modifier.align(Alignment.CenterHorizontally)) { it() } }
            DialogHeading(title, parts.kicker, Modifier.align(Alignment.CenterHorizontally))
            DialogBody(parts, Modifier, content)
        }
        parts.buttons?.invoke()
    }
}

// Scrolls vertically with state while isActive. When a column gives up its scroll in the same frame as a column inside
// it takes one up, or the other way round, Compose leaves the content of the column that gave it up where its scroll
// last placed it, possibly far above the card. The layout in front of the scroll places that content at the top again
// whenever the scroll comes or goes.
private fun Modifier.verticalScrollWhile(isActive: Boolean, state: ScrollState): Modifier =
    layout { measurable, constraints ->
        val content = measurable.measure(constraints)
        layout(width = content.width, height = content.height) { content.place(x = 0, y = 0) }
    }
    .then(if (isActive) Modifier.verticalScroll(state) else Modifier)

// The title, with the optional dialect kicker above it in the aside color.
@Composable
private fun DialogHeading(title: String, kicker: String?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        kicker?.let { aside ->
            Text(
                text = aside,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = LocalDoodlePalette.current.aside,
                textAlign = TextAlign.Center,
            )
        }
        // A word too long for the card, such as a German compound in large text on a narrow phone, shrinks the title
        // rather than break in two, down to the size of small print.
        BoxWithConstraints {
            Text(
                text = title,
                style =
                    wordFittingStyle(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        width = maxWidth,
                        smallest = MaterialTheme.typography.bodySmall.fontSize,
                    ),
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
        }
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
            modifier =
                Modifier.weight(1f).heightIn(min = 48.dp).then(dismiss.tagModifier).keptFocus(rememberButtonFocus(0)),
            border = inkBorder(),
        ) {
            Text(dismiss.text, textAlign = TextAlign.Center)
        }
        Button(
            onClick = confirm.onClick,
            enabled = confirm.isEnabled,
            modifier =
                Modifier.weight(1f).heightIn(min = 48.dp).then(confirm.tagModifier).keptFocus(rememberButtonFocus(1)),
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
    Button(
        onClick = onClick,
        modifier = modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 48.dp).keptFocus(rememberButtonFocus(0)),
    ) {
        Text(text, textAlign = TextAlign.Center)
    }
}

/** A stacked list of full-width actions, the first one filled, for dialogs with three ways forward. */
@Composable
internal fun DialogButtonColumn(vararg actions: DialogAction) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { index, action ->
            val modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(action.tagModifier)
                    .keptFocus(rememberButtonFocus(index))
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

// No icon on a short window. Dialogs that ask for it hang the icon in a painted house window when the dialog area is
// tall enough, so a keyboard or a short window keeps the plain sticker.
private fun dialogPicture(parts: DialogParts, maxHeight: Dp): (@Composable () -> Unit)? {
    val icon = parts.icon
    return when {
        icon == null || maxHeight < ShortDialogHeight -> null
        parts.isPainted && maxHeight >= PaintedWindowMinHeight -> {
            { PaintedWindow(icon = icon) }
        }
        else -> icon
    }
}
