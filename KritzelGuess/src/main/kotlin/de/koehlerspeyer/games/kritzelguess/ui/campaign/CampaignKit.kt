/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.campaign.CampaignEngine
import de.koehlerspeyer.games.kritzelguess.ui.BubbleTail
import de.koehlerspeyer.games.kritzelguess.ui.GuesserAvatar
import de.koehlerspeyer.games.kritzelguess.ui.LocalPromptVoice
import de.koehlerspeyer.games.kritzelguess.ui.ShrinkingHeading
import de.koehlerspeyer.games.kritzelguess.ui.SpeakerButton
import de.koehlerspeyer.games.kritzelguess.ui.SpeechBubbleShape
import de.koehlerspeyer.games.kritzelguess.ui.comicShadow
import de.koehlerspeyer.games.kritzelguess.ui.inkBorder
import de.koehlerspeyer.games.kritzelguess.ui.syllableBreaks
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette
import de.koehlerspeyer.games.kritzelguess.ui.theme.Paper

/** The narrowest gap between two things on a screen. A comic shadow fits into it. */
internal val JourneyGap = 8.dp

private val AvatarSize = 44.dp

/** How faint the picture in a button is while the button does nothing. */
internal const val DISABLED_ALPHA = .4f

private const val LARGE_TEXT = 1.2f

/** Breaks a phrase between its words. Only large text may have to break a long word, at a syllable. */
@Composable
internal fun TextStyle.phraseBreaks(): TextStyle =
    if (LocalDensity.current.fontScale > LARGE_TEXT) syllableBreaks() else copy(lineBreak = LineBreak.Heading)

/** How the robot's speech bubble looks. */
internal data class BubbleLook(val container: Color, val style: TextStyle, val maxLines: Int = Int.MAX_VALUE)

/** What the robot says, with a loudspeaker that reads [spoken] again for children who cannot read. */
@Composable
internal fun RobotSays(
    text: String,
    modifier: Modifier = Modifier,
    spoken: String = text,
    look: BubbleLook =
        BubbleLook(
            container = MaterialTheme.colorScheme.surfaceContainerLow,
            style = MaterialTheme.typography.titleMedium,
        ),
) {
    val voice = LocalPromptVoice.current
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
        if (voice.isAvailable) {
            SpeakerButton(
                isSpeaking = voice.isSpeaking,
                onClick = { voice.repeat(spoken) },
                modifier = Modifier.padding(start = 4.dp),
                description = stringResource(R.string.campaign_hear_again),
            )
        }
    }
}

/** One step back, always in the same corner. */
@Composable
internal fun JourneyBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier.size(48.dp).testTag("journey_back")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
    }
}

/** The way back and the title of the map and the passport. [actions] sit at the other end. */
@Composable
internal fun JourneyHeader(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        JourneyBackButton(onBack)
        ShrinkingHeading(title, MaterialTheme.typography.headlineMedium, Modifier.weight(1f))
        actions()
    }
}

/** Marks a stop whose picture is not finished yet. */
@Composable
internal fun ComingLaterLabel(modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.campaign_coming_later),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A button of the journey. Its picture says the same as its words. */
internal data class JourneyAction(
    val icon: ImageVector,
    val label: String,
    val tag: String,
    val isEnabled: Boolean = true,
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
        contentPadding = ButtonPadding,
        border = if (action.isEnabled) inkBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        ActionContent(action)
    }
}

private val ButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)

@Composable
private fun ActionContent(action: JourneyAction) {
    Icon(action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
    Text(
        text = action.label,
        modifier = Modifier.padding(start = 8.dp),
        style = MaterialTheme.typography.labelLarge.phraseBreaks(),
        textAlign = TextAlign.Center,
    )
}

/**
 * The shape of something to draw on a piece of paper. The paper stays light in both themes, so the shape always stands
 * out.
 */
@Composable
internal fun ShapeTile(promptId: String, size: Dp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(size),
        shape = MaterialTheme.shapes.small,
        color = Paper,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        PromptShape(promptId, Modifier.padding(4.dp))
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

private val SmallestPicture = 180.dp

/**
 * A picture in the height that [above] and [below] leave free. Large text can leave too little. Then the picture keeps
 * a useful size and the whole column scrolls.
 */
@Composable
internal fun PictureColumn(
    above: @Composable () -> Unit,
    below: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val viewport = constraints.maxHeight
        Layout(
            contents = listOf(above, picture, below),
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) { (tops, pictures, bottoms), constraints ->
            val gap = JourneyGap.roundToPx()
            val top = tops.map { it.measure(constraints.copy(minHeight = 0)) }
            val bottom = bottoms.map { it.measure(constraints.copy(minHeight = 0)) }
            val taken = (top + bottom).sumOf { it.height + gap }
            val size =
                Constraints.fixed(
                    width = constraints.maxWidth,
                    height = maxOf(a = viewport - taken, b = SmallestPicture.roundToPx()),
                )
            val all = top + pictures.single().measure(size) + bottom
            layout(width = constraints.maxWidth, height = taken + size.maxHeight) {
                var y = 0
                all.forEach { part ->
                    part.placeRelative(x = 0, y = y)
                    y += part.height + gap
                }
            }
        }
    }
}
