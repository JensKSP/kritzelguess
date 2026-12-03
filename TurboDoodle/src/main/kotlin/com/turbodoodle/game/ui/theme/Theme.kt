/*
 * Copyright (c) 2026 Jens Köhler <jens+turbodoodle@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package com.turbodoodle.game.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Shared with the vector mark and Android launch theme.
internal val InkNavy = Color(0xFF17213C)
internal val AccentLime = Color(0xFFD8F568)

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF254EDB),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE2E9FF),
        onPrimaryContainer = Color(0xFF152C78),
        secondary = Color(0xFF50651E),
        onSecondary = Color.White,
        secondaryContainer = AccentLime,
        onSecondaryContainer = Color(0xFF26350B),
        tertiary = Color(0xFF8A4B18),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFDFB9),
        onTertiaryContainer = Color(0xFF432303),
        background = Color(0xFFF7F8F2),
        onBackground = InkNavy,
        surface = Color(0xFFFCFDF9),
        onSurface = InkNavy,
        surfaceVariant = Color(0xFFE6E9F0),
        onSurfaceVariant = Color(0xFF525C72),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF0F2F7),
        surfaceContainer = Color(0xFFEBEEF5),
        surfaceContainerHigh = Color(0xFFE2E7F1),
        surfaceContainerHighest = Color(0xFFD9DFEC),
        surfaceTint = Color(0xFF254EDB),
        outline = Color(0xFF737E96),
        outlineVariant = Color(0xFFD0D7E5),
        inverseSurface = InkNavy,
        inverseOnSurface = Color(0xFFF3F5FC),
        inversePrimary = Color(0xFFB7C7FF),
        error = Color(0xFFB3263C),
        onError = Color.White,
        errorContainer = Color(0xFFFFDADF),
        onErrorContainer = Color(0xFF68001B),
        scrim = Color(0xFF101729),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFB7C7FF),
        onPrimary = Color(0xFF132B78),
        primaryContainer = Color(0xFF263E8D),
        onPrimaryContainer = Color(0xFFE2E9FF),
        secondary = AccentLime,
        onSecondary = Color(0xFF26350B),
        secondaryContainer = Color(0xFF354712),
        onSecondaryContainer = Color(0xFFE1F6AB),
        tertiary = Color(0xFFF8BE82),
        onTertiary = Color(0xFF492700),
        tertiaryContainer = Color(0xFF653D13),
        onTertiaryContainer = Color(0xFFFFDFB9),
        background = Color(0xFF101625),
        onBackground = Color(0xFFF0F2FA),
        surface = Color(0xFF141C2E),
        onSurface = Color(0xFFF0F2FA),
        surfaceVariant = Color(0xFF303A50),
        onSurfaceVariant = Color(0xFFBCC5D8),
        surfaceContainerLowest = Color(0xFF0B1020),
        surfaceContainerLow = Color(0xFF182135),
        surfaceContainer = Color(0xFF1E2940),
        surfaceContainerHigh = Color(0xFF27334C),
        surfaceContainerHighest = Color(0xFF323E58),
        surfaceTint = Color(0xFFB7C7FF),
        outline = Color(0xFF8895AF),
        outlineVariant = Color(0xFF404D68),
        inverseSurface = Color(0xFFE2E7F1),
        inverseOnSurface = InkNavy,
        inversePrimary = Color(0xFF254EDB),
        error = Color(0xFFFFB2BE),
        onError = Color(0xFF660019),
        errorContainer = Color(0xFF842039),
        onErrorContainer = Color(0xFFFFDADF),
        scrim = Color(0xFF060B17),
    )

private val DoodleShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

@Composable
internal fun TurboDoodleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DoodleTypography,
        shapes = DoodleShapes,
        content = content,
    )
}
