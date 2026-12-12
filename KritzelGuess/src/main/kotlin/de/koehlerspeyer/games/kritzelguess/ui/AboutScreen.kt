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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koehlerspeyer.games.kritzelguess.BuildConfig
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.ui.theme.LocalDoodlePalette

private val ABOUT_COLUMN_MAX_WIDTH = 560.dp
private val ABOUT_WIDE_MAX_WIDTH = 1200.dp

@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    var isCreditsOpen by rememberSaveable { mutableStateOf(false) }
    val details: @Composable () -> Unit = { AboutDetails(onCredits = { isCreditsOpen = true }) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The page fits one screen; long legal texts open in their own dialogs. Landscape tablets show the
        // app mark beside the details, and the columns scroll only as a fallback.
        if (maxWidth >= 840.dp && maxWidth > maxHeight) {
            WideAbout(onBack, details)
        } else {
            TallAbout(onBack = onBack, isLarge = maxWidth >= 600.dp, isFestive = maxHeight >= 800.dp, details = details)
        }
    }
    if (isCreditsOpen) CreditsDialog { isCreditsOpen = false }
}

@Composable
private fun TallAbout(onBack: () -> Unit, isLarge: Boolean, isFestive: Boolean, details: @Composable () -> Unit) {
    FillingScrollColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Box(Modifier.widthIn(max = ABOUT_COLUMN_MAX_WIDTH).fillMaxWidth()) { PageBackButton(onBack) }
        Spacer(Modifier.weight(1f))
        Column(
            Modifier.widthIn(max = ABOUT_COLUMN_MAX_WIDTH).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isLarge) 24.dp else 16.dp),
        ) {
            if (isLarge) {
                AboutHero(isFestive, Modifier.fillMaxWidth())
            } else {
                CompactAboutHero()
            }
            details()
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun WideAbout(onBack: () -> Unit, details: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = ABOUT_WIDE_MAX_WIDTH).fillMaxWidth()) { PageBackButton(onBack) }
        Row(
            Modifier.widthIn(max = ABOUT_WIDE_MAX_WIDTH).fillMaxWidth().weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(48.dp),
        ) {
            AboutHero(isFestive = true, modifier = Modifier.weight(1f))
            FillingScrollColumn(
                Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp, end = 8.dp),
            ) {
                Box(Modifier.widthIn(max = ABOUT_COLUMN_MAX_WIDTH)) { details() }
            }
        }
    }
}

/** The way back to Home at the top of a page such as About or the profile. */
@Composable
internal fun PageBackButton(onBack: () -> Unit) {
    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("page_back")) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.back))
    }
}

@Composable
private fun AboutHero(isFestive: Boolean, modifier: Modifier = Modifier) {
    // The home screen's tilted app mark and marker-underlined name, centered above the details.
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (isFestive) Bunting(Modifier.widthIn(max = 440.dp))
        DoodleMark(Modifier.padding(top = 4.dp, bottom = 8.dp).size(128.dp))
        AboutTitle(centered = true)
    }
}

@Composable
private fun CompactAboutHero() {
    // Phones keep the mark beside the name, leaving the height for the details and links.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        DoodleMark(Modifier.padding(start = 4.dp).size(84.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { AboutTitle(centered = false) }
    }
}

@Composable
private fun AboutTitle(centered: Boolean) {
    Text(
        stringResource(R.string.about),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
    Text(
        text = stringResource(R.string.app_name),
        modifier = Modifier.markerUnderline(MaterialTheme.colorScheme.secondaryContainer),
        style = if (centered) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
    )
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        border = inkBorder(1.5.dp),
    ) {
        Text(
            stringResource(R.string.version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp).testTag("app_version"),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun AboutDetails(onCredits: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AboutCard()
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrivacyPolicyButton(Modifier.fillMaxWidth())
            AboutLinkButton(
                icon = Icons.Rounded.Extension,
                label = stringResource(R.string.oss_title),
                onClick = onCredits,
                modifier = Modifier.fillMaxWidth().testTag("credits_button"),
            )
            OpenSourceLicenses(Modifier.fillMaxWidth())
        }
        Text(
            text = stringResource(R.string.copyright),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AboutCard() {
    // A sticker card like the home menu: Bavarian band on top, one icon per line.
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = Modifier.fillMaxWidth().comicShadow(shape, LocalDoodlePalette.current.shadow, 6.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = inkBorder(),
    ) {
        Column {
            RautenBand()
            Column(
                Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AboutLine(icon = Icons.Rounded.Person, text = stringResource(R.string.author), tag = "app_author")
                // The address stays on one line and shrinks on narrow phones instead of breaking.
                AboutLine(
                    icon = Icons.Rounded.AlternateEmail,
                    text = stringResource(R.string.author_email),
                    tag = "app_author_email",
                    isOneLine = true,
                )
                AboutLine(
                    icon = Icons.Rounded.AutoAwesome,
                    text = stringResource(R.string.about_made_with),
                    tag = "app_made_with",
                )
                AboutLine(
                    icon = Icons.Rounded.Code,
                    text =
                        stringResource(
                            R.string.build_source,
                            stringResource(R.string.build_git_branch),
                            stringResource(R.string.build_git_tag),
                            stringResource(R.string.build_git_hash),
                        ),
                    tag = "build_source",
                )
            }
        }
    }
}

@Composable
private fun AboutLine(icon: ImageVector, text: String, tag: String, isOneLine: Boolean = false) {
    val style = MaterialTheme.typography.bodyLarge
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            modifier = Modifier.testTag(tag),
            style = style,
            maxLines = if (isOneLine) 1 else Int.MAX_VALUE,
            autoSize =
                if (isOneLine) TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize) else null,
        )
    }
}

/** An outlined sticker button with a leading icon, used for the pages and dialogs reachable from About. */
@Composable
internal fun AboutLinkButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.medium,
        border = inkBorder(),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 10.dp, bottom = 10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), textAlign = TextAlign.Start)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
}
