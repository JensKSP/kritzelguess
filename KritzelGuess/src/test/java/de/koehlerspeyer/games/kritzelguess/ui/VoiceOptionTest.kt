/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The prompt is read only by voices installed on the device, in the language of the words on screen. */
class VoiceOptionTest {
    @Test
    fun onlyInstalledVoicesRead() {
        val voices =
            listOf(
                voice(name = "de-de-x-deb-network", tag = "de-DE", quality = 500).copy(isNetworkRequired = true),
                voice(name = "de-de-x-nfh-local", tag = "de-DE").copy(isInstalled = false),
            )
        assertNull(choose(voices, language = "de"))
        val local = voice(name = "de-de-x-deb-local", tag = "de-DE")
        assertEquals(local.name, choose(voices + local, language = "de"))
    }

    @Test
    fun onlyTheLanguageOnScreenReads() {
        val voices = listOf(voice(name = "en-us-x-sfg-local", tag = "en-US"), voice(name = "yue-hk", tag = "yue-HK"))
        assertNull(choose(voices, language = "de"))
        // Cantonese is another language than the Mandarin of the simplified Chinese words.
        assertNull(choose(voices, language = "zh-Hans"))
        val mandarin = voice(name = "cmn-cn-x-ccc-local", tag = "zh-CN")
        assertEquals(mandarin.name, choose(voices + mandarin, language = "zh-Hans"))
    }

    @Test
    fun legacyLanguageCodesMatch() {
        assertEquals("id-id", choose(listOf(voice(name = "id-id", tag = "in-ID")), language = "id"))
        assertEquals("fil-ph", choose(listOf(voice(name = "fil-ph", tag = "tl-PH")), language = "fil"))
        assertEquals("cmn-tw", choose(listOf(voice(name = "cmn-tw", tag = "cmn-TW")), language = "zh-Hans"))
        // Some engines name languages and regions in three letters, which only the old constructor accepts.
        @Suppress("DEPRECATION") val british = voice(name = "eng-gbr", tag = "en").copy(locale = Locale("eng", "GBR"))
        assertEquals(british.name, choose(listOf(british), language = "en", device = listOf("en-GB")))
    }

    @Test
    fun appOrDeviceRegionComesFirst() {
        val portuguese =
            listOf(voice(name = "pt-pt", tag = "pt-PT", quality = 500), voice(name = "pt-br", tag = "pt-BR"))
        assertEquals("pt-br", choose(portuguese, language = "pt-BR"))
        val english =
            listOf(
                voice(name = "en-us", tag = "en-US"),
                voice(name = "en-gb", tag = "en-GB"),
                voice(name = "en-au", tag = "en-AU"),
            )
        assertEquals("en-us", choose(english, language = "en"))
        assertEquals("en-gb", choose(english, language = "en", device = listOf("de-DE", "en-GB")))
        // A device language other than the one on screen says nothing about the region.
        assertEquals("en-us", choose(english, language = "en", device = listOf("de-AT")))
        val chinese =
            listOf(voice(name = "cmn-tw", tag = "zh-TW", quality = 500), voice(name = "cmn-cn", tag = "zh-CN"))
        assertEquals("cmn-cn", choose(chinese, language = "zh-Hans"))
    }

    @Test
    fun engineQualityThenSpeedDecide() {
        val voices =
            listOf(
                voice(name = "de-slow", tag = "de-DE", quality = 400, latency = 400),
                voice(name = "de-fast", tag = "de-DE", quality = 400, latency = 200),
                voice(name = "de-best", tag = "de-DE", quality = 500, latency = 500),
            )
        assertEquals("de-best", choose(voices, language = "de"))
        assertEquals("de-fast", choose(voices.filter { it.name != "de-best" }, language = "de"))
        assertEquals("de-slow", choose(voices, language = "de", engineDefault = "de-slow"))
        // The engine's own choice still yields to the region the app asks for.
        val portuguese = listOf(voice(name = "pt-pt", tag = "pt-PT"), voice(name = "pt-br", tag = "pt-BR"))
        assertEquals("pt-br", choose(portuguese, language = "pt-BR", engineDefault = "pt-pt"))
    }

    private fun choose(
        voices: List<VoiceOption>,
        language: String,
        engineDefault: String? = null,
        device: List<String> = emptyList(),
    ): String? =
        chooseOfflineVoice(
                voices = voices,
                language = Locale.forLanguageTag(language),
                deviceLocales = device.map(Locale::forLanguageTag),
                engineDefault = engineDefault,
            )
            ?.name

    private fun voice(name: String, tag: String, quality: Int = 400, latency: Int = 300) =
        VoiceOption(
            name = name,
            locale = Locale.forLanguageTag(tag),
            quality = quality,
            latency = latency,
            isNetworkRequired = false,
            isInstalled = true,
        )
}
