/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A silent stand-in for the device's speech engine that keeps what it was asked to read. The test runner installs it,
 * so no test talks through the emulator's speakers; [PromptSpeech] still creates one per app composition.
 */
internal class FakePromptSpeaker(status: VoiceStatus = VoiceStatus.READY) : PromptSpeaker {
    override var status by mutableStateOf(status)
    override var isSpeaking by mutableStateOf(false)
    override val enginePackage: String? = null

    /** Each request's word and how often it is read, oldest first. */
    val readings = CopyOnWriteArrayList<Pair<String, Int>>()

    @Volatile
    var language: String? = null
        private set

    @Volatile
    var stops = 0
        private set

    @Volatile
    var isClosed = false
        private set

    override fun selectLanguage(tag: String) {
        language = tag
    }

    override fun refreshVoices() = Unit

    override fun speak(word: String, times: Int) {
        readings += word to times
    }

    override fun stop() {
        stops++
    }

    override fun close() {
        isClosed = true
    }

    companion object {
        /** Every speaker the app created since [install], newest last. */
        val created = CopyOnWriteArrayList<FakePromptSpeaker>()

        val latest: FakePromptSpeaker
            get() = created.last()

        fun install() {
            created.clear()
            PromptSpeech.create = { FakePromptSpeaker().also(created::add) }
        }
    }
}
