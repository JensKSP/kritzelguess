/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Castle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Filter1
import androidx.compose.material.icons.rounded.Filter2
import androidx.compose.material.icons.rounded.Filter3
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Looks3
import androidx.compose.material.icons.rounded.LooksOne
import androidx.compose.material.icons.rounded.LooksTwo
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.vector.ImageVector
import de.koehlerspeyer.games.kritzelguess.R
import de.koehlerspeyer.games.kritzelguess.game.Badge

/** The motif on the badge's hat pin. */
internal val Badge.icon: ImageVector
    get() =
        when (this) {
            Badge.REGULAR -> Icons.Rounded.Flag
            Badge.LIGHTNING -> Icons.Rounded.Bolt
            Badge.PHOTO_FINISH -> Icons.Rounded.PhotoCamera
            Badge.PERFECTIONIST -> Icons.Rounded.Star
            Badge.ON_A_ROLL -> Icons.Rounded.LocalFireDepartment
            Badge.CHAMPION -> Icons.Rounded.EmojiEvents
            Badge.EASY_EXPERT -> Icons.Rounded.LooksOne
            Badge.MEDIUM_EXPERT -> Icons.Rounded.LooksTwo
            Badge.DIFFICULT_EXPERT -> Icons.Rounded.Looks3
            Badge.COLLECTOR -> Icons.Rounded.CollectionsBookmark
            Badge.MISUNDERSTOOD_ARTIST -> Icons.Rounded.Palette
            Badge.JOURNEY_ONE_STAR -> OneStarIcon
            Badge.JOURNEY_TWO_STARS -> TwoStarsIcon
            Badge.JOURNEY_THREE_STARS -> ThreeStarsIcon
            Badge.JOURNEY_FARM -> Icons.Rounded.Agriculture
            Badge.JOURNEY_VILLAGE -> Icons.Rounded.Cottage
            Badge.JOURNEY_CLOTHES -> Icons.Rounded.Checkroom
            Badge.JOURNEY_FOREST -> Icons.Rounded.Forest
            Badge.JOURNEY_LAKE -> Icons.Rounded.Sailing
            Badge.JOURNEY_CASTLE -> Icons.Rounded.Castle
            Badge.FIRST_DOODLE -> Icons.Rounded.Brush
            Badge.FIRST_WIN -> Icons.Rounded.MilitaryTech
            Badge.FIRST_PERFECT_GAME -> Icons.Rounded.WorkspacePremium
            Badge.SPEED_SWEEP -> Icons.Rounded.Speed
            Badge.FULL_HOUSE -> Icons.Rounded.Groups
            Badge.COMEBACK -> Icons.AutoMirrored.Rounded.TrendingUp
            Badge.ALL_ROUNDER -> Icons.Rounded.AllInclusive
            Badge.SPECIALIST -> Icons.Rounded.TrackChanges
            Badge.NEMESIS_DEFEATED -> Icons.Rounded.Shield
            Badge.EASY_COLLECTION -> Icons.Rounded.Filter1
            Badge.MEDIUM_COLLECTION -> Icons.Rounded.Filter2
            Badge.DIFFICULT_COLLECTION -> Icons.Rounded.Filter3
            Badge.MASTER_COLLECTOR -> Icons.Rounded.AutoAwesome
        }

/** The badge's name. */
internal val Badge.title: Int
    @StringRes
    get() =
        when (this) {
            Badge.REGULAR -> R.string.badge_regular
            Badge.LIGHTNING -> R.string.badge_lightning
            Badge.PHOTO_FINISH -> R.string.badge_photo_finish
            Badge.PERFECTIONIST -> R.string.badge_perfectionist
            Badge.ON_A_ROLL -> R.string.badge_on_a_roll
            Badge.CHAMPION -> R.string.badge_champion
            Badge.EASY_EXPERT -> R.string.badge_easy_expert
            Badge.MEDIUM_EXPERT -> R.string.badge_medium_expert
            Badge.DIFFICULT_EXPERT -> R.string.badge_difficult_expert
            Badge.COLLECTOR -> R.string.badge_collector
            Badge.MISUNDERSTOOD_ARTIST -> R.string.badge_misunderstood_artist
            Badge.JOURNEY_ONE_STAR -> R.string.badge_journey_one_star
            Badge.JOURNEY_TWO_STARS -> R.string.badge_journey_two_stars
            Badge.JOURNEY_THREE_STARS -> R.string.badge_journey_three_stars
            Badge.JOURNEY_FARM -> R.string.campaign_stop_farm
            Badge.JOURNEY_VILLAGE -> R.string.campaign_stop_village
            Badge.JOURNEY_CLOTHES -> R.string.campaign_stop_clothes
            Badge.JOURNEY_FOREST -> R.string.campaign_stop_forest
            Badge.JOURNEY_LAKE -> R.string.campaign_stop_lake
            Badge.JOURNEY_CASTLE -> R.string.campaign_stop_castle
            Badge.FIRST_DOODLE -> R.string.badge_first_doodle
            Badge.FIRST_WIN -> R.string.badge_first_win
            Badge.FIRST_PERFECT_GAME -> R.string.badge_first_perfect_game
            Badge.SPEED_SWEEP -> R.string.badge_speed_sweep
            Badge.FULL_HOUSE -> R.string.badge_full_house
            Badge.COMEBACK -> R.string.badge_comeback
            Badge.ALL_ROUNDER -> R.string.badge_all_rounder
            Badge.SPECIALIST -> R.string.badge_specialist
            Badge.NEMESIS_DEFEATED -> R.string.badge_nemesis_defeated
            Badge.EASY_COLLECTION -> R.string.badge_easy_collection
            Badge.MEDIUM_COLLECTION -> R.string.badge_medium_collection
            Badge.DIFFICULT_COLLECTION -> R.string.badge_difficult_collection
            Badge.MASTER_COLLECTOR -> R.string.badge_master_collector
        }

/**
 * What earns the badge. Levelled badges name what they count, so the progress beside it reads as "Games finished 37 /
 * 50"; one-time badges describe their single feat.
 */
internal val Badge.rule: Int
    @StringRes
    get() =
        when (this) {
            Badge.REGULAR -> R.string.badge_regular_rule
            Badge.LIGHTNING -> R.string.badge_lightning_rule
            Badge.PHOTO_FINISH -> R.string.badge_photo_finish_rule
            Badge.PERFECTIONIST -> R.string.badge_perfectionist_rule
            Badge.ON_A_ROLL -> R.string.badge_on_a_roll_rule
            Badge.CHAMPION -> R.string.badge_champion_rule
            Badge.EASY_EXPERT -> R.string.badge_easy_expert_rule
            Badge.MEDIUM_EXPERT -> R.string.badge_medium_expert_rule
            Badge.DIFFICULT_EXPERT -> R.string.badge_difficult_expert_rule
            Badge.COLLECTOR -> R.string.badge_collector_rule
            Badge.MISUNDERSTOOD_ARTIST -> R.string.badge_misunderstood_artist_rule
            Badge.JOURNEY_ONE_STAR -> R.string.badge_journey_one_star_rule
            Badge.JOURNEY_TWO_STARS -> R.string.badge_journey_two_stars_rule
            Badge.JOURNEY_THREE_STARS -> R.string.badge_journey_three_stars_rule
            Badge.JOURNEY_FARM,
            Badge.JOURNEY_VILLAGE,
            Badge.JOURNEY_CLOTHES,
            Badge.JOURNEY_FOREST,
            Badge.JOURNEY_LAKE,
            Badge.JOURNEY_CASTLE -> R.string.badge_journey_place_rule
            Badge.FIRST_DOODLE -> R.string.badge_first_doodle_rule
            Badge.FIRST_WIN -> R.string.badge_first_win_rule
            Badge.FIRST_PERFECT_GAME -> R.string.badge_first_perfect_game_rule
            Badge.SPEED_SWEEP -> R.string.badge_speed_sweep_rule
            Badge.FULL_HOUSE -> R.string.badge_full_house_rule
            Badge.COMEBACK -> R.string.badge_comeback_rule
            Badge.ALL_ROUNDER -> R.string.badge_all_rounder_rule
            Badge.SPECIALIST -> R.string.badge_specialist_rule
            Badge.NEMESIS_DEFEATED -> R.string.badge_nemesis_defeated_rule
            Badge.EASY_COLLECTION -> R.string.badge_easy_collection_rule
            Badge.MEDIUM_COLLECTION -> R.string.badge_medium_collection_rule
            Badge.DIFFICULT_COLLECTION -> R.string.badge_difficult_collection_rule
            Badge.MASTER_COLLECTOR -> R.string.badge_master_collector_rule
        }
