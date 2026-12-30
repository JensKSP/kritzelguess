/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty

/**
 * A gap in a stop's picture. The [id] names the spot in the picture and is saved, so it stays the same when the order,
 * the language or even the objects to draw change.
 *
 * The player chooses what to draw: each place has three [choices] that fit there, from easy to difficult, and shows the
 * one of its [level].
 */
internal data class CampaignPlace(
    val id: String,
    val choices: List<CampaignChoice>,
    val level: DrawingDifficulty = DrawingDifficulty.MEDIUM,
    /** What released versions asked for here instead. A drawing saved there keeps its word and its level. */
    val former: List<CampaignChoice> = emptyList(),
    /** The last revision of the route that asked for the [former] drawings. */
    val formerUntil: Int = 0,
    /** The [former] drawing that goes on here, or null for one of the [choices]. */
    val kept: CampaignChoice? = null,
) {
    private val choice
        get() = kept ?: choices.first { it.level == level }

    val promptId
        get() = choice.promptId

    val pool
        get() = choice.pool

    /** A hidden extra has one drawing only, so there is nothing to choose and there are no stars to earn. */
    val isExtra
        get() = choices.size == 1
}

/** A level of the journey with everybody who lives there. */
internal data class CampaignStop(
    val id: String,
    val places: List<CampaignPlace>,
    /** An extra for whoever finds it in the picture. The stop is finished without it. */
    val hidden: CampaignPlace? = null,
    val surprise: CampaignSurprise? = null,
) {
    /** Wherever the player can draw here. */
    val everyPlace
        get() = places + listOfNotNull(hidden)
}

/**
 * The path of the picture journey, in the order the stops open. Nothing is drawn twice on the whole journey, and the
 * painted scenery shows nothing that the player can draw there. Only a village has more houses than one.
 */
internal object CampaignRoute {
    /** Increases whenever a stop or place changes, so older saved journeys can be recognized. */
    const val REVISION = 11

    val farm =
        CampaignStop(
            id = "farm",
            places =
                listOf(
                    place(id = "farm_vegetable_bed", easy("carrot"), medium("pumpkin"), easy("rabbit")),
                    place(id = "farm_sty", easy("bucket"), easy("pig"), medium("goat")),
                    place(id = "farm_barn_roof", easy("cat"), medium("owl"), hard("eagle")),
                    place(id = "farm_pasture", medium("sheep"), medium("cow"), medium("horse")),
                    place(id = "farm_coop", easy("worm"), medium("chicken"), hard("turkey")),
                    place(id = "farm_track", easy("wheel"), medium("wheelbarrow"), medium("tractor")),
                ),
            hidden = hidden(id = "farm_barn_door", easy("ladder")),
            surprise = CampaignSurprise(placeId = "farm_pasture", promptId = "cow"),
        )

    private val village =
        CampaignStop(
            id = "village",
            places =
                listOf(
                    place(id = "village_red_stall", easy("pretzel"), medium("gingerbread_man"), easy("layer_cake")),
                    place(id = "village_blue_stall", easy("lollipop"), medium("gingerbread_heart"), hard("teddy_bear")),
                    place(id = "village_square", easy("car"), medium("maypole"), medium("carousel")),
                    place(id = "village_bench", medium("bell"), medium("trumpet"), medium("accordion")),
                    place(id = "village_hill", easy("house"), medium("windmill"), hard("church")),
                    place(id = "village_nest", easy("easter_egg"), hard("pigeon"), hard("stork")),
                ),
            hidden = hidden(id = "village_window", easy("clock")),
            surprise = CampaignSurprise(placeId = "village_bench", promptId = "trumpet"),
        )

    private val clothes =
        CampaignStop(
            id = "clothes",
            places =
                listOf(
                    place(id = "clothes_shelf", easy("hat"), medium("handbag"), hard("sombrero")),
                    place(id = "clothes_line", easy("sock"), medium("sweater"), medium("jacket")),
                    place(id = "clothes_stand", easy("t_shirt"), medium("dress"), hard("bathrobe")),
                    place(id = "clothes_wardrobe", easy("shorts"), easy("apron"), medium("lederhosen")),
                    place(id = "clothes_rug", medium("boot"), medium("flip_flops"), medium("roller_skates"))
                        .formerly(until = 10, easy = medium("flip_flops"), medium = medium("boot")),
                    place(id = "clothes_table", easy("bowtie"), medium("iron"), hard("sewing_machine")),
                ),
            hidden = hidden(id = "clothes_drawer", easy("button")),
            surprise = CampaignSurprise(placeId = "clothes_stand", promptId = "dress"),
        )

    private val forest =
        CampaignStop(
            id = "forest",
            places =
                listOf(
                    place(id = "forest_moss", easy("mushroom"), medium("ant"), easy("hedgehog")),
                    place(id = "forest_log", easy("caterpillar"), easy("snail"), hard("ladybug")),
                    place(id = "forest_den", easy("bone"), medium("fox"), hard("badger")),
                    place(id = "forest_thicket", easy("leaf"), medium("acorn"), medium("deer")),
                    place(id = "forest_clearing", hard("butterfly"), easy("bee"), medium("dragonfly"))
                        .formerly(until = 10, easy = easy("bee"), medium = hard("butterfly")),
                    place(id = "forest_trees", easy("spider"), medium("birdhouse"), hard("spider_web")),
                ),
            hidden = hidden(id = "forest_knot", easy("heart")),
            surprise = CampaignSurprise(placeId = "forest_den", promptId = "fox"),
        )

    private val lake =
        CampaignStop(
            id = "lake",
            places =
                listOf(
                    place(id = "lake_ice_stand", easy("popsicle"), easy("ice_cream_cone"), medium("pineapple")),
                    place(id = "lake_sky", easy("sun"), easy("kite"), medium("helicopter")),
                    place(id = "lake_reeds", easy("fish"), medium("duck"), hard("swan")),
                    place(id = "lake_beach", easy("starfish"), medium("crab"), hard("palm_tree")),
                    place(id = "lake_water", hard("sailboat"), medium("shark"), medium("dolphin"))
                        .formerly(until = 9, easy = medium("canoe"), hard = hard("sailboat")),
                    place(id = "lake_rock", hard("turtle"), easy("snake"), medium("flamingo"))
                        .formerly(until = 10, easy = easy("snake"), medium = hard("turtle")),
                ),
            hidden = hidden(id = "lake_buoy", hard("anchor")),
            surprise = CampaignSurprise(placeId = "lake_ice_stand", promptId = "ice_cream_cone"),
        )

    private val castle =
        CampaignStop(
            id = "castle",
            places =
                listOf(
                    place(id = "castle_cushion", easy("diamond_gem"), easy("crown"), medium("hourglass")),
                    place(id = "castle_gate", easy("key"), medium("sword"), hard("bow_and_arrow")),
                    place(id = "castle_keep", easy("flag"), easy("bat"), medium("witch")),
                    place(id = "castle_guard", easy("snowman"), hard("penguin"), medium("knight")),
                    place(id = "castle_hill", easy("flower"), easy("angel"), medium("unicorn")),
                    place(id = "castle_yard", easy("horseshoe"), hard("rocking_horse"), hard("carriage")),
                ),
            hidden = hidden(id = "castle_window", easy("candle")),
            surprise = CampaignSurprise(placeId = "castle_cushion", promptId = "crown"),
        )

    val stops = listOf(farm, village, clothes, forest, lake, castle)

    fun stop(id: String) = stops.find { it.id == id }

    fun place(id: String) = stops.flatMap { it.everyPlace }.find { it.id == id }

    fun stopOf(place: CampaignPlace) = stops.stopOf(place)
}

// A place stays the same, whatever the player chooses to draw there.
internal fun List<CampaignStop>.stopOf(place: CampaignPlace) = first { stop ->
    stop.everyPlace.any { it.id == place.id }
}

/** A word from one of the pools of the quick game. */
private data class Prompt(val pool: DrawingDifficulty, val id: String)

private fun easy(promptId: String) = Prompt(DrawingDifficulty.EASY, promptId)

private fun medium(promptId: String) = Prompt(DrawingDifficulty.MEDIUM, promptId)

private fun hard(promptId: String) = Prompt(DrawingDifficulty.HARD, promptId)

// The words from easy to difficult. How hard one is to draw can differ from how well known it is, which its pool says.
private fun place(id: String, vararg words: Prompt) =
    CampaignPlace(
        id = id,
        choices =
            DrawingDifficulty.entries.zip(words) { level, word ->
                CampaignChoice(level = level, pool = word.pool, promptId = word.id)
            },
    )

private fun CampaignPlace.formerly(
    until: Int,
    easy: Prompt? = null,
    medium: Prompt? = null,
    hard: Prompt? = null,
) =
    copy(
        formerUntil = until,
        former =
            DrawingDifficulty.entries.zip(listOf(easy, medium, hard)).mapNotNull { (level, word) ->
                word?.let { CampaignChoice(level = level, pool = it.pool, promptId = it.id) }
            },
    )

// Nobody has to hurry with what they have found.
private fun hidden(id: String, word: Prompt) =
    CampaignPlace(
        id = id,
        choices = listOf(CampaignChoice(level = DrawingDifficulty.EASY, pool = word.pool, promptId = word.id)),
        level = DrawingDifficulty.EASY,
    )
