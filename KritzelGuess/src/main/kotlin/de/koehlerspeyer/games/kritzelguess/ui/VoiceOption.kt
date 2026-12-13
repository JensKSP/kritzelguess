/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import java.util.Locale
import java.util.MissingResourceException

/** What choosing a voice needs to know of an engine's voice; Android's own voice type has no plain constructor. */
internal data class VoiceOption(
    val name: String,
    val locale: Locale,
    val quality: Int,
    val latency: Int,
    val isNetworkRequired: Boolean,
    val isInstalled: Boolean,
)

// Where a language has voices for several regions and neither the app nor the device names one.
private val HOME_REGIONS =
    mapOf(
        "eng" to "USA",
        "deu" to "DEU",
        "spa" to "ESP",
        "fra" to "FRA",
        "jpn" to "JPN",
        "zho" to "CHN",
        "kor" to "KOR",
        "fil" to "PHL",
        "swe" to "SWE",
        "por" to "BRA",
        "ind" to "IDN",
    )

/**
 * Picks the voice that reads prompts in [language], the language of the words on screen. Only voices installed on the
 * device take part, so a word never leaves it. A voice for the region the app language names comes first, then one for
 * a region of the same language among [deviceLocales], then the usual region of that language. Among equals the
 * engine's default voice wins, then the best quality, then the shortest delay.
 */
internal fun chooseOfflineVoice(
    voices: Collection<VoiceOption>,
    language: Locale,
    deviceLocales: List<Locale>,
    engineDefault: String? = null,
): VoiceOption? {
    val wanted = languageKey(language)
    val regions = buildList {
        add(regionKey(language))
        deviceLocales.filter { languageKey(it) == wanted }.mapTo(this, ::regionKey)
        add(HOME_REGIONS[wanted].orEmpty())
    }
        .filter { it.isNotEmpty() }
        .distinct()
    fun regionRank(voice: VoiceOption) = regions.indexOf(regionKey(voice.locale)).takeIf { it >= 0 } ?: regions.size
    return voices
        .filter { !it.isNetworkRequired && it.isInstalled && languageKey(it.locale) == wanted }
        .minWithOrNull(
            compareBy<VoiceOption>(
                { regionRank(it) },
                { it.name != engineDefault },
                { -it.quality },
                { it.latency },
                { it.name },
            ),
        )
}

/**
 * Engines name languages in two or three letters and some in older codes, such as "in" for Indonesian, "tl" for
 * Filipino or "cmn" for Mandarin. All of them compare here as one three-letter key.
 */
internal fun languageKey(locale: Locale): String {
    val code =
        try {
            locale.isO3Language
        } catch (_: MissingResourceException) {
            locale.language
        }
    return when (val key = code.lowercase(Locale.ROOT)) {
        "tgl" -> "fil"
        "cmn" -> "zho"
        else -> key
    }
}

private fun regionKey(locale: Locale): String =
    try {
            locale.isO3Country
        } catch (_: MissingResourceException) {
            locale.country
        }
        .uppercase(Locale.ROOT)
