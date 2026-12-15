/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.multiplayer.PlayerSymbol
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

// Each seat keeps a light fill so the ink initial reads the same in both themes.
private val SeatColors = listOf(Color(0xFF9CCBF5), Senf, Color(0xFFA8E0B5), Color(0xFFFFB3AC))

/** A round sticker in the seat colour with the player's Bavarian symbol and initial, and an optional status badge. */
@Composable
internal fun PlayerAvatar(
    name: String,
    seat: Int,
    symbol: PlayerSymbol,
    status: SeatStatus?,
    size: Dp = 44.dp,
) {
    Box(Modifier.size(size)) {
        Surface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = SeatColors[seat.mod(SeatColors.size)],
            contentColor = Ink,
            border = inkBorder(),
        ) {
            PlayerSymbolArt(symbol = symbol, initial = initial(name), size = size)
        }
        status?.let { StatusBadge(it, Modifier.align(Alignment.BottomEnd), size * BADGE_FRACTION) }
    }
}

@Composable
private fun StatusBadge(status: SeatStatus, modifier: Modifier, size: Dp) {
    val (container, content) = statusColors(status)
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = inkBorder(1.5.dp),
    ) {
        Icon(status.icon, contentDescription = null, modifier = Modifier.padding(size * BADGE_ICON_PADDING))
    }
}

/** Badge colours: green for success, red for trouble, blue while drawing and quiet grey otherwise. */
@Composable
internal fun statusColors(status: SeatStatus): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (status) {
        SeatStatus.READY,
        SeatStatus.RECOGNIZED -> SuccessGreen to Color.White
        SeatStatus.INCOMPATIBLE,
        SeatStatus.OFFLINE,
        SeatStatus.NO_RESULT,
        SeatStatus.OUT,
        SeatStatus.WRITING -> scheme.error to scheme.onError
        SeatStatus.DRAWING -> scheme.primary to scheme.onPrimary
        SeatStatus.HOST -> Senf to Ink
        SeatStatus.WAITING,
        SeatStatus.TIMED_OUT,
        SeatStatus.LEFT -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
}

private fun initial(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    return String(Character.toChars(trimmed.codePointAt(0))).uppercase()
}

/** A compact avatar with the name underneath, read out as "name: status". */
@Composable
internal fun PlayerBadge(
    name: String,
    seat: Int,
    symbol: PlayerSymbol,
    status: SeatStatus,
    modifier: Modifier = Modifier,
) {
    val description = "$name: ${stringResource(status.label)}"
    Column(
        modifier.widthIn(max = 72.dp).clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PlayerAvatar(name = name, seat = seat, symbol = symbol, status = status, size = 36.dp)
        Text(text = name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A sticker card with ink outline and comic shadow, matching the home and About screens. */
@Composable
internal fun StickerCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier.comicShadow(shape, LocalDoodlePalette.current.shadow),
        shape = shape,
        color = color,
        border = inkBorder(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** A small heading with a leading icon. [isOneLine] shrinks long text at the default font size; larger text wraps. */
@Composable
internal fun SectionTitle(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    isOneLine: Boolean = false,
) {
    val style = MaterialTheme.typography.titleMedium
    val isShrinking = isOneLine && LocalDensity.current.fontScale <= 1f
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = text,
            style = style,
            maxLines = if (isShrinking) 1 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
            autoSize =
                TextAutoSize.StepBased(minFontSize = TITLE_MIN_SIZE, maxFontSize = style.fontSize).takeIf {
                    isShrinking
                },
            modifier =
                Modifier.weight(1f).padding(start = 8.dp, end = if (isOneLine) 8.dp else 0.dp).semantics { heading() },
        )
        trailing?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
    }
}

/** A rounded label with an icon for short states such as "Searching…" or "Waiting for players". */
@Composable
internal fun StatusPill(
    icon: ImageVector?,
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    isBusy: Boolean = false,
) {
    Surface(modifier = modifier.heightIn(min = 36.dp), shape = CircleShape, color = color) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isBusy) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Back arrow that leaves multiplayer, the screen title with a short [hint] below it, and the [help] button. */
@Composable
internal fun MultiplayerTopBar(
    title: String,
    onLeave: () -> Unit,
    help: @Composable () -> Unit,
    hint: @Composable () -> Unit,
) {
    val style = MaterialTheme.typography.headlineSmall
    // The title shares its line with both buttons, so the hint below has the width to stay on one line.
    Row(Modifier.fillMaxWidth()) {
        IconButton(onClick = onLeave, modifier = Modifier.size(48.dp).testTag("multiplayer_leave")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.mp_leave))
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = style,
                    // Larger system text may wrap; at the default size a long title shrinks to save the lobby a line.
                    maxLines = if (LocalDensity.current.fontScale > 1f) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = TITLE_MIN_SIZE, maxFontSize = style.fontSize),
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                help()
            }
            hint()
        }
    }
}

/** A seconds counter inside a shrinking ring, used for the countdown and the reconnect grace. */
@Composable
internal fun CountdownRing(seconds: Int, fraction: Float, modifier: Modifier = Modifier, size: Dp = 96.dp) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { fraction.coerceIn(minimumValue = 0f, maximumValue = 1f) },
            modifier = Modifier.size(size),
            strokeWidth = size / RING_STROKE_DIVISOR,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            seconds.toString(),
            style =
                if (size >= 96.dp) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Icon in a round sticker above a dialog or a full-screen message. */
@Composable
internal fun HeroIcon(icon: ImageVector, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(64.dp),
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = inkBorder(),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(14.dp))
    }
}

internal val SuccessGreen = Color(0xFF2E7D32)
private val TITLE_MIN_SIZE = 12.sp
private const val BADGE_FRACTION = 0.42f
private const val BADGE_ICON_PADDING = 0.14f
private const val RING_STROKE_DIVISOR = 12
