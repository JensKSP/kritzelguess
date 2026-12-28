/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.ui.BubbleTail
import de.koehlerspeyer.games.kritzelguess.ui.GuesserAvatar
import de.koehlerspeyer.games.kritzelguess.ui.SheetBackButton
import de.koehlerspeyer.games.kritzelguess.ui.ShrinkingHeading
import de.koehlerspeyer.games.kritzelguess.ui.SpeechBubbleShape
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.phraseBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

/** The narrowest gap between two things on a screen. A comic shadow fits into it. */
internal val JourneyGap = 8.dp

private val AvatarSize = 44.dp

/** How faint the picture in a button is while the button does nothing. */
internal const val DISABLED_ALPHA = .4f

/** How the robot's speech bubble looks. */
internal data class BubbleLook(val container: Color, val style: TextStyle, val maxLines: Int = Int.MAX_VALUE)

/** What the robot says. The pictures around it say the same for children who cannot read. */
@Composable
internal fun RobotSays(
    text: String,
    modifier: Modifier = Modifier,
    look: BubbleLook =
        BubbleLook(
            container = MaterialTheme.colorScheme.surfaceContainerLow,
            style = MaterialTheme.typography.titleMedium,
        ),
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GuesserAvatar(size = AvatarSize)
        Surface(
            modifier = Modifier.weight(1f, fill = false),
            shape = SpeechBubbleShape(tail = BubbleTail, corner = 14.dp),
            color = look.container,
            border = inkBorder(1.5.dp),
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(start = BubbleTail + 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                style = look.style,
                maxLines = look.maxLines,
            )
        }
    }
}

/** One step back, always in the same corner. */
@Composable
internal fun JourneyBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    SheetBackButton(
        description = stringResource(R.string.back),
        tag = "journey_back",
        onClick = onBack,
        modifier = modifier,
    )
}

/** The way back and the name of what shows, on the sky of a picture. [actions] sit at the other end. */
@Composable
internal fun JourneyHeader(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(JourneyGap),
    ) {
        // A picture keeps its colours in the dark theme.
        CompositionLocalProvider(LocalContentColor provides Ink) {
            JourneyBackButton(
                onBack,
                Modifier.background(Paper, MaterialTheme.shapes.medium)
                    .border(BorderStroke(2.dp, Ink), MaterialTheme.shapes.medium),
            )
            ShrinkingHeading(title, MaterialTheme.typography.headlineMedium, Modifier.weight(1f))
        }
        actions()
    }
}

/** A button of the journey. Its picture says the same as its words. */
internal data class JourneyAction(
    val icon: ImageVector,
    val label: String,
    val tag: String,
    val isEnabled: Boolean = true,
    /** Says it all without the [label], which stays for screen readers. It gets the height that it may take. */
    val picture: (@Composable RowScope.(height: Dp) -> Unit)? = null,
    val onClick: () -> Unit,
)

/** The screen's main way on. */
@Composable
internal fun JourneyMainButton(action: JourneyAction, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.medium
    Button(
        onClick = action.onClick,
        enabled = action.isEnabled,
        modifier =
            modifier
                .heightIn(min = 56.dp)
                .comicShadow(shape, LocalDoodlePalette.current.shadow, visible = action.isEnabled)
                .testTag(action.tag),
        shape = shape,
        contentPadding = ButtonPadding,
        border = if (action.isEnabled) inkBorder() else null,
    ) {
        ActionContent(action)
    }
}

/** A quieter way on beside the main one. */
@Composable
internal fun JourneySideButton(action: JourneyAction, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = action.onClick,
        enabled = action.isEnabled,
        modifier = modifier.heightIn(min = 56.dp).testTag(action.tag),
        shape = MaterialTheme.shapes.medium,
        // Panels behind it may be tinted.
        colors =
            ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        contentPadding = ButtonPadding,
        border = if (action.isEnabled) inkBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        ActionContent(action)
    }
}

private val ButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)

@Composable
private fun RowScope.ActionContent(action: JourneyAction) {
    if (action.picture != null) {
        ActionPicture(action, height = 44.dp)
        return
    }
    Icon(action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
    Text(
        text = action.label,
        modifier = Modifier.padding(start = 8.dp),
        style = MaterialTheme.typography.labelLarge.phraseBreaks(),
        textAlign = TextAlign.Center,
    )
}

/** A picture that is higher than the window starts at its foot. It does so again when its [height] changes. */
@Composable
internal fun rememberScrollFromBelow(height: Any): ScrollState =
    rememberSaveable(height, saver = ScrollState.Saver) { ScrollState(initial = Int.MAX_VALUE) }

/** The picture of a button without words. */
@Composable
internal fun RowScope.ActionPicture(action: JourneyAction, height: Dp) {
    val label = action.label
    Row(
        Modifier.semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(height * PICTURE_GAP),
    ) {
        action.picture?.invoke(this, height)
    }
}

/** Why no drawing can start, while the pictures stay in view. Nothing shows once the robot is ready. */
@Composable
internal fun EngineNotice(engine: CampaignEngine, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (engine == CampaignEngine.Ready) return
    val isLoading = engine == CampaignEngine.Loading
    Column(
        modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("journey_engine_notice"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        RobotSays(
            stringResource(
                if (isLoading) R.string.campaign_engine_loading else R.string.campaign_engine_unavailable,
            ),
            look =
                BubbleLook(
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    style = MaterialTheme.typography.bodyMedium,
                ),
        )
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        } else {
            JourneySideButton(
                JourneyAction(
                    icon = Icons.Rounded.Refresh,
                    label = stringResource(R.string.retry),
                    tag = "journey_engine_retry",
                    onClick = onRetry,
                ),
                Modifier.fillMaxWidth(),
            )
        }
    }
}

private const val PICTURE_GAP = .1f
