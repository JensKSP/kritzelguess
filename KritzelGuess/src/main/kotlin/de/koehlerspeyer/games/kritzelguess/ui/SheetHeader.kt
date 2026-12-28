/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.Himmelblau
import de.koehlerspeyer.games.kritzelguess.ui.theme.Ink
import de.koehlerspeyer.games.kritzelguess.ui.theme.Senf

private const val HIDDEN_PROMPT_WIDTH = .85f
private const val QUESTION_TILT_DEGREES = -6f
private const val SCRIBBLE_MARGIN = .06f
private const val SCRIBBLE_STEP = .45f
private val WordMinSize = 18.sp

/** What to draw, or null as [text] while it is still a secret. */
internal data class SheetWord(val text: String?, val tag: String, val maxLines: Int = 1)

/**
 * The first row above every sheet of paper: the way [back], what to draw with something [below] it, and a loudspeaker
 * that reads it. The journey also shows its shape [beside] the way back.
 */
@Composable
internal fun SheetHeader(
    word: SheetWord,
    back: @Composable () -> Unit,
    beside: @Composable () -> Unit = {},
    below: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        back()
        beside()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            WordToDraw(word)
            below()
        }
        WordSpeaker(word)
    }
}

/** One step back, always in the same corner. */
@Composable
internal fun SheetBackButton(description: String, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp).testTag(tag)) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, description)
    }
}

/** What to draw. A long word shrinks before it is cut off. */
@Composable
internal fun WordToDraw(word: SheetWord, modifier: Modifier = Modifier) {
    if (word.text == null) {
        HiddenPrompt(word.tag)
        return
    }
    val style = MaterialTheme.typography.headlineLarge.syllableBreaks()
    Text(
        text = word.text,
        modifier = modifier.semantics { heading() }.testTag(word.tag),
        style = style,
        maxLines = word.maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = WordMinSize, maxFontSize = style.fontSize),
    )
}

/** Reads the word again. */
@Composable
internal fun WordSpeaker(word: SheetWord) {
    val voice = LocalPromptVoice.current
    if (word.text != null && voice.isAvailable) {
        SpeakerButton(isSpeaking = voice.isSpeaking, onClick = { voice.repeat(word.text) })
    }
}

// The covered prompt: a scribbled-over ink bar with a question-mark sticker, so it reads as
// "secret word" at a glance. Screen readers still hear the explanation.
@Composable
private fun HiddenPrompt(tag: String) {
    val description = stringResource(R.string.prompt_hidden)
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.padding(top = 4.dp)
            .widthIn(max = 260.dp)
            .fillMaxWidth(HIDDEN_PROMPT_WIDTH)
            .height(40.dp)
            .clip(shape)
            .background(Ink)
            .clearAndSetSemantics {
                contentDescription = description
                testTag = tag
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            // Pencil scribbles across the bar, like a word crossed out on paper.
            val scribble =
                Path().apply {
                    moveTo(x = size.width * SCRIBBLE_MARGIN, y = size.height * .7f)
                    var x = size.width * SCRIBBLE_MARGIN
                    var isUp = true
                    while (x < size.width * (1 - SCRIBBLE_MARGIN)) {
                        x += size.height * SCRIBBLE_STEP
                        lineTo(x = x, y = size.height * if (isUp) .3f else .7f)
                        isUp = !isUp
                    }
                }
            drawPath(
                scribble,
                Himmelblau,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Surface(
            modifier = Modifier.rotate(QUESTION_TILT_DEGREES),
            shape = CircleShape,
            color = Senf,
            contentColor = Ink,
            border = BorderStroke(2.dp, Ink),
        ) {
            Text(
                text = "?",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
