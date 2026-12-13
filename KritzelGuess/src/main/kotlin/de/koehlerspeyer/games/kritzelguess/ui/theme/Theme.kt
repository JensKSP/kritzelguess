/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleThemeConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Light: a drawing pad on a Bavarian picnic table. Dark: chalk on the school slate.
internal val LightColors =
    lightColorScheme(
        primary = Color(0xFF0B62AD),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD3E8FB),
        onPrimaryContainer = Color(0xFF06345E),
        secondary = Color(0xFF7A5800),
        onSecondary = Color.White,
        secondaryContainer = Senf,
        onSecondaryContainer = Ink,
        // Loden green of hats and shutters: playing together and the guesser's confidence.
        tertiary = Lodengruen,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFD6E4C9),
        onTertiaryContainer = Color(0xFF1B2814),
        background = Color(0xFFFBF6EA),
        onBackground = Ink,
        surface = Color(0xFFFFFCF5),
        onSurface = Ink,
        surfaceVariant = Color(0xFFEDE5D3),
        onSurfaceVariant = Color(0xFF5A5243),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F0E1),
        surfaceContainer = Color(0xFFF2EAD8),
        surfaceContainerHigh = Color(0xFFECE3CF),
        surfaceContainerHighest = Color(0xFFE5DBC5),
        surfaceTint = Color(0xFF0B62AD),
        outline = Color(0xFF847B69),
        outlineVariant = Color(0xFFD8CEB9),
        inverseSurface = Ink,
        inverseOnSurface = Color(0xFFFBF6EA),
        inversePrimary = Color(0xFF9CCBF5),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        scrim = Color(0xFF0E1525),
    )

internal val DarkColors =
    darkColorScheme(
        primary = Color(0xFF9CCBF5),
        onPrimary = Color(0xFF00345C),
        primaryContainer = Color(0xFF0E4A7E),
        onPrimaryContainer = Color(0xFFD3E8FB),
        secondary = Color(0xFFFFD15C),
        onSecondary = Color(0xFF3A2B00),
        secondaryContainer = Color(0xFF5A4300),
        onSecondaryContainer = Color(0xFFFFE6A3),
        tertiary = Color(0xFFB8CCA6),
        onTertiary = Color(0xFF243019),
        tertiaryContainer = Color(0xFF3A4A31),
        onTertiaryContainer = Color(0xFFD6E4C9),
        background = Color(0xFF0F1726),
        onBackground = Color(0xFFF3EDE0),
        surface = Color(0xFF131C2D),
        onSurface = Color(0xFFF3EDE0),
        surfaceVariant = Color(0xFF2E3A52),
        onSurfaceVariant = Color(0xFFC3C8D4),
        surfaceContainerLowest = Color(0xFF0A111E),
        surfaceContainerLow = Color(0xFF172236),
        surfaceContainer = Color(0xFF1D2A42),
        surfaceContainerHigh = Color(0xFF26344E),
        surfaceContainerHighest = Color(0xFF303F5B),
        surfaceTint = Color(0xFF9CCBF5),
        outline = Color(0xFF8D97AB),
        outlineVariant = Color(0xFF3B4862),
        inverseSurface = Color(0xFFF3EDE0),
        inverseOnSurface = Ink,
        inversePrimary = Color(0xFF0B62AD),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        scrim = Color(0xFF02050B),
    )

private val DoodleShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(26.dp),
    )

private val FocusRing =
    RippleThemeConfiguration(
        RippleThemeConfiguration.Focus.InsetRing(
            outerStrokeInset = 3.dp,
            outerStrokeWidth = 3.dp,
            innerStrokeInset = 6.dp,
            innerStrokeWidth = 1.dp,
        ),
    )

@Composable
internal fun KritzelGuessTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDoodlePalette provides if (darkTheme) DarkDoodlePalette else LightDoodlePalette,
        // Keyboard focus on Chromebooks and PCs draws a ring instead of Material's faint tint.
        LocalRippleThemeConfiguration provides FocusRing,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = DoodleTypography,
            shapes = DoodleShapes,
            content = content,
        )
    }
}
