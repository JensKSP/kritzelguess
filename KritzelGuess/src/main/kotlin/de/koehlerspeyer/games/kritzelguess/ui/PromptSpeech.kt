/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import android.content.Context
import android.content.res.Resources
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

// Slower than the engine's normal pace, so a small child hears every sound of the word.
private const val SPEECH_RATE = .8f
private const val REPEAT_PAUSE_MS = 1_000L

internal enum class VoiceStatus {
    /** The engine is still starting; a word asked for until then is read once it is ready. */
    STARTING,
    READY,

    /** No speech engine runs, or it has no voice for this language installed on the device. */
    MISSING,
}

/**
 * Reads a prompt word aloud. All calls are made on main, and Compose follows [status] and [isSpeaking]. Its owner, a
 * composition, ends it with [close].
 */
internal interface PromptSpeaker {
    val status: VoiceStatus
    val isSpeaking: Boolean

    /** The speech engine's package, once it runs, for its voice downloads. */
    val enginePackage: String?

    /** Chooses the voice for [tag], the language of the words on screen. */
    fun selectLanguage(tag: String)

    /** Looks for voices again, as after the player installed one in the engine's settings. */
    fun refreshVoices()

    /** Reads [word] [times] times with a short pause in between, instead of anything read before. */
    fun speak(word: String, times: Int)

    fun stop()

    fun close()
}

/** The app's speech engine; instrumented tests replace it with a fake. */
internal object PromptSpeech {
    var create: (Context) -> PromptSpeaker = ::TextToSpeechSpeaker
}

/**
 * The device's speech engine with a voice that is installed on the device: a voice that needs the network is never
 * chosen. Speech is a game sound, so the device volume controls it and the music setting does not. [connect] starts an
 * engine; tests pass one that fails.
 */
internal class TextToSpeechSpeaker(
    context: Context,
    private val connect: (Context, TextToSpeech.OnInitListener) -> TextToSpeech = ::TextToSpeech,
) : PromptSpeaker {
    private val context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    override var status by mutableStateOf(VoiceStatus.STARTING)
        private set

    override var isSpeaking by mutableStateOf(false)
        private set

    private var isReady = false
    private var isClosed = false

    private var language: Locale? = null
    private var pending: Pair<String, Int>? = null
    // Each request numbers its utterances, so the end of a replaced request does not end the newer one.
    private var request = 0
    // The engine reports from its own thread.
    private val progress =
        object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit

            override fun onDone(utteranceId: String) = ended(utteranceId)

            @Deprecated("Superseded by onError(String, Int)", ReplaceWith("onError(utteranceId, errorCode)"))
            override fun onError(utteranceId: String) = ended(utteranceId)

            override fun onError(utteranceId: String, errorCode: Int) = ended(utteranceId)

            override fun onStop(utteranceId: String, interrupted: Boolean) = ended(utteranceId)
        }

    // Each engine started counts, so a late start report from a replaced engine changes nothing.
    private var engines = 0
    private var engine: TextToSpeech
    // The default engine in Android's settings when this one started, to notice the player choosing another.
    private var defaultEngine: String? = null

    init {
        engine = start()
    }

    override val enginePackage: String?
        get() = if (isReady && !isClosed) runCatching { engine.defaultEngine }.getOrNull() else null

    private fun start(): TextToSpeech {
        val number = ++engines
        return connect(context) { result -> main.post { if (number == engines) started(result) } }
    }

    private fun started(result: Int) {
        if (isClosed) return
        defaultEngine = runCatching { engine.defaultEngine }.getOrNull()
        if (result != TextToSpeech.SUCCESS) {
            status = VoiceStatus.MISSING
            return
        }
        isReady = true
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        engine.setSpeechRate(SPEECH_RATE)
        engine.setOnUtteranceProgressListener(progress)
        chooseVoice()
        pending?.let { (word, times) -> speak(word, times) }
        pending = null
    }

    override fun selectLanguage(tag: String) {
        val locale = Locale.forLanguageTag(tag)
        if (locale == language) return
        language = locale
        if (isReady) chooseVoice()
    }

    override fun refreshVoices() {
        val isEngineChanged = isReady && runCatching { engine.defaultEngine }.getOrNull() != defaultEngine
        when {
            isClosed -> Unit
            // A speech engine installed or chosen in the meantime only reads after a new start.
            isEngineChanged || !isReady && status == VoiceStatus.MISSING -> restart()
            isReady -> chooseVoice()
        }
    }

    private fun restart() {
        stop()
        isReady = false
        status = VoiceStatus.STARTING
        runCatching { engine.shutdown() }
        engine = start()
    }

    private fun chooseVoice() {
        val locale = language ?: return
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val system = Resources.getSystem().configuration.locales
        val choice =
            chooseOfflineVoice(
                voices = voices.map(Voice::toOption),
                language = locale,
                deviceLocales = (0 until system.size()).map(system::get),
                engineDefault = runCatching { engine.defaultVoice?.name }.getOrNull(),
            )
        val voice = choice?.let { chosen -> voices.first { it.name == chosen.name } }
        status =
            if (voice != null && engine.setVoice(voice) == TextToSpeech.SUCCESS) {
                VoiceStatus.READY
            } else {
                VoiceStatus.MISSING
            }
    }

    override fun speak(word: String, times: Int) {
        when {
            isClosed || times < 1 -> Unit
            !isReady -> if (status == VoiceStatus.STARTING) pending = word to times
            status == VoiceStatus.READY -> queue(word, times)
        }
    }

    private fun queue(word: String, times: Int) {
        request++
        val isQueued =
            (0 until times).all { index ->
                val isPauseQueued =
                    index == 0 ||
                        engine.playSilentUtterance(REPEAT_PAUSE_MS, TextToSpeech.QUEUE_ADD, "$request:pause$index") ==
                            TextToSpeech.SUCCESS
                val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val id = if (index == times - 1) "$request:last" else "$request:$index"
                isPauseQueued && engine.speak(word, mode, null, id) == TextToSpeech.SUCCESS
            }
        isSpeaking = isQueued
        if (!isQueued) engine.stop()
    }

    override fun stop() {
        pending = null
        request++
        isSpeaking = false
        if (isReady && !isClosed) engine.stop()
    }

    override fun close() {
        stop()
        isClosed = true
        main.removeCallbacksAndMessages(null)
        runCatching { engine.shutdown() }
    }

    private fun ended(utteranceId: String) {
        main.post {
            if (!isClosed && utteranceId == "$request:last") isSpeaking = false
        }
    }
}

private fun Voice.toOption(): VoiceOption =
    VoiceOption(
        name = name,
        locale = locale,
        quality = quality,
        latency = latency,
        isNetworkRequired = isNetworkConnectionRequired,
        isInstalled = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features.orEmpty(),
    )
