/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbodoodle.game.R
import com.turbodoodle.game.game.*
import com.turbodoodle.game.ui.theme.AccentLime
import com.turbodoodle.game.ui.theme.InkNavy

@Composable
internal fun PromptFlash(visible: Boolean, target: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.padding(24.dp).passThroughPointerInput(),
        enter = fadeIn() + scaleIn(initialScale = .82f),
        exit = fadeOut() + scaleOut(targetScale = 1.08f),
    ) {
        // The canvas is white in both themes, so the flash is always dark ink. It is opaque
        // because a translucent surface lets its own shadow show through as a grey box.
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = InkNavy,
            shadowElevation = 12.dp,
            modifier = Modifier.widthIn(max = 560.dp).testTag("prompt_flash"),
        ) {
            Column(
                Modifier.padding(horizontal = 40.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.draw_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = AccentLime,
                )
                Text(
                    humanizePrompt(target),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun WrongGuessFlash(
    visible: Boolean,
    label: String?,
    penalty: Int,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier =
            modifier
                .padding(
                    start = 24.dp,
                    top = if (!landscape) 190.dp else 72.dp,
                    end = 24.dp,
                )
                .passThroughPointerInput(),
        enter = fadeIn() + scaleIn(initialScale = .75f),
        exit = fadeOut() + scaleOut(targetScale = 1.15f),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 10.dp,
            modifier = Modifier.widthIn(max = 520.dp).testTag("wrong_guess_overlay"),
        ) {
            Column(
                Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(stringResource(R.string.model_guessed), style = MaterialTheme.typography.titleLarge)
                Text(
                    label.orEmpty(),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 52.sp, lineHeight = 58.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.wrong_guess_points, penalty),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("wrong_guess_points"),
                )
            }
        }
    }
}

private fun humanizePrompt(label: String): String = label.replace('_', ' ').replaceFirstChar { it.titlecase() }
