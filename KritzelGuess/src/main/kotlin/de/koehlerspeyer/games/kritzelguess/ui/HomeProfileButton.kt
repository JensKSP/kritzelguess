/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.data.PlayerProfile
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot

/**
 * Player 1's symbol and name on Home; tapping them opens the profile page. A red dot on the symbol says that new badges
 * wait for their ceremony.
 */
@Composable
internal fun HomeProfileButton(
    profile: PlayerProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasNewBadges: Boolean = false,
    enabled: Boolean = true,
) {
    val name = profile.displayName()
    val newBadges = stringResource(R.string.profile_new_badges)
    Row(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    enabled = enabled,
                    onClickLabel = stringResource(R.string.profile_open),
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { if (hasNewBadges) stateDescription = newBadges }
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("profile_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            SymbolAvatar(name = name, seat = 0, symbol = profile.symbol, status = null, size = 40.dp)
            if (hasNewBadges) {
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(14.dp)
                        .background(Geranienrot, CircleShape)
                        .border(inkBorder(1.5.dp), CircleShape)
                        .testTag("new_badges_dot"),
                )
            }
        }
        Text(
            text = name,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // The arrow follows the name, so it never reads as part of a button beside the row. The row's click label
        // already says what tapping does.
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
