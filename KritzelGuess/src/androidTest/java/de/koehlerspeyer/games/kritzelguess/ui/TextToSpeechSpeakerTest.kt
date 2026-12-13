/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private const val START_TIMEOUT_MS = 10_000L
private const val POLL_MS = 50L

/** The real speaker's engine handling, with engines that report a failed start; nothing is read aloud. */
@RunWith(AndroidJUnit4::class)
class TextToSpeechSpeakerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun aFailedEngineStartsAgain() {
        val starts = AtomicInteger()
        lateinit var speaker: TextToSpeechSpeaker
        instrumentation.runOnMainSync {
            speaker =
                TextToSpeechSpeaker(instrumentation.targetContext) { context, listener ->
                    starts.incrementAndGet()
                    // As on a device without a speech engine, the start fails.
                    TextToSpeech(context) { listener.onInit(TextToSpeech.ERROR) }
                }
            speaker.selectLanguage("en")
        }
        try {
            awaitStatus(speaker, VoiceStatus.MISSING)
            // Back from installing an engine, the speaker starts one again instead of staying without a voice.
            instrumentation.runOnMainSync { speaker.refreshVoices() }
            assertEquals(2, starts.get())
            awaitStatus(speaker, VoiceStatus.MISSING)
        } finally {
            instrumentation.runOnMainSync { speaker.close() }
        }
    }

    private fun awaitStatus(speaker: TextToSpeechSpeaker, expected: VoiceStatus) {
        val deadline = SystemClock.uptimeMillis() + START_TIMEOUT_MS
        var status: VoiceStatus? = null
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation.runOnMainSync { status = speaker.status }
            if (status == expected) return
            SystemClock.sleep(POLL_MS)
        }
        assertEquals(expected, status)
    }
}
