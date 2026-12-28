/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.game.campaign

import androidx.lifecycle.ViewModelStore
import de.koehlerspeyer.games.kritzelguess.data.LabelCatalog
import de.koehlerspeyer.games.kritzelguess.drawing.Stroke
import de.koehlerspeyer.games.kritzelguess.drawing.StrokePoint
import de.koehlerspeyer.games.kritzelguess.game.GameConfig
import de.koehlerspeyer.games.kritzelguess.game.MonotonicClock
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisRequest
import de.koehlerspeyer.games.kritzelguess.ml.AnalysisResult
import de.koehlerspeyer.games.kritzelguess.ml.ClassifierInfo
import de.koehlerspeyer.games.kritzelguess.ml.DrawingDifficulty
import de.koehlerspeyer.games.kritzelguess.ml.EngineStatus
import de.koehlerspeyer.games.kritzelguess.ml.Prediction
import de.koehlerspeyer.games.kritzelguess.ml.Recognizer
import de.koehlerspeyer.games.kritzelguess.ml.WritingDetection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

// What the game proposes on the farm. Each of these has a clock.
internal val PUMPKIN = CampaignRoute.farm.places[0]
internal val PIG = CampaignRoute.farm.places[1]
internal val OWL = CampaignRoute.farm.places[2]
internal val COW = CampaignRoute.farm.places[3]
internal val WHEELBARROW = CampaignRoute.farm.places[5]

/** The easy and the difficult drawing at the place of the pumpkin. */
internal val CARROT = PUMPKIN.atLevel(DrawingDifficulty.EASY)
internal val RABBIT = PUMPKIN.atLevel(DrawingDifficulty.HARD)

/** Another stop, with the same rules. */
internal val FOREST = checkNotNull(CampaignRoute.stop("forest"))
internal val SNAIL = FOREST.places[1]
internal val FOX = FOREST.places[2]

/** The farm with every picture but the wheelbarrow. */
internal val ALMOST_DONE = filled(*CampaignRoute.farm.places.dropLast(1).toTypedArray())
internal val FARM_SCENE = CampaignScreen.Scene("farm")
internal val FOREST_SCENE = CampaignScreen.Scene("forest")

internal fun line(x: Float = 100f, points: Int = 2): Stroke =
    Stroke(List(points) { StrokePoint(x = x + it, y = 200f, timestampMs = 0) }, width = 24f)

internal fun placed(place: CampaignPlace, outcome: PlacementOutcome = PlacementOutcome.Guessed): PlacedDrawing =
    PlacedDrawing(
        promptId = place.promptId,
        strokes = listOf(line()),
        outcome = outcome,
        stars = if (outcome == PlacementOutcome.Guessed) place.level.stars else 0,
    )

internal fun filled(vararg places: CampaignPlace): CampaignProgress =
    places.fold(CampaignProgress()) { progress, place -> progress.withPlaced(place, placed(place)) }

internal fun engineReady(isDemo: Boolean = false): EngineStatus =
    EngineStatus.Ready(ClassifierInfo(LabelCatalog.parse("rabbit\npig\ncat"), isDemo))

/** Answers every drawing with [guesses], or keeps the question open while [isAnswering] is false. */
internal class FakeRecognizer : Recognizer {
    override val status = MutableStateFlow(engineReady())
    var guesses = emptyList<String>()
    var isAnswering = true
    val requests = mutableListOf<AnalysisRequest>()
    private var open: (() -> Unit)? = null

    override val isBusy
        get() = open != null

    override fun submit(request: AnalysisRequest, onResult: (AnalysisRequest, AnalysisResult) -> Unit): Boolean {
        if (isBusy || status.value !is EngineStatus.Ready) return false
        requests += request
        open = { onResult(request, result(guesses)) }
        if (isAnswering) answer()
        return true
    }

    fun answer() {
        val answer = open
        open = null
        answer?.invoke()
    }
}

internal fun result(
    guesses: List<String>,
    writing: WritingDetection = WritingDetection.Unavailable,
): AnalysisResult = AnalysisResult(guesses.mapIndexed { index, id -> Prediction(id, .5f / (index + 1)) }, writing)

/** A disk that can fail, or hold back every write until [release] is called. */
internal class FakeStore(var saved: CampaignProgress? = null) : CampaignStore {
    val writes = mutableListOf<CampaignProgress>()
    var isReadable = true
    var isWritable = true
    var isSlow = false
    private val waiting = ArrayDeque<CompletableDeferred<Unit>>()

    fun release() = waiting.removeFirst().complete(Unit)

    private suspend fun turn() {
        if (isSlow) CompletableDeferred<Unit>().also(waiting::add).await()
    }

    override suspend fun load(): CampaignLoad =
        if (isReadable) CampaignLoad.Loaded(saved ?: CampaignProgress()) else CampaignLoad.Failed

    override suspend fun update(change: (CampaignProgress) -> CampaignProgress): CampaignProgress? {
        turn()
        val before = saved ?: CampaignProgress()
        val after = change(before).takeIf { isWritable }
        if (after != null && after != before) {
            writes += after
            saved = after
        }
        return after
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class CampaignHarness(private val scope: TestScope, val store: FakeStore) {
    val recognizer = FakeRecognizer()
    private val owner = ViewModelStore()
    var engineRequests = 0
        private set

    /** What the journey has told the rest of the game, the latest last. */
    val news = mutableListOf<JourneyNews>()

    val journey =
        CampaignViewModel(
                recognizer = recognizer,
                requireEngine = { engineRequests++ },
                store = store,
                clock = MonotonicClock { scope.testScheduler.currentTime },
                config = GameConfig(sampleIntervalMs = 100),
                onNews = { news += it },
            )
            .also { owner.put("journey", it) }

    val state
        get() = journey.state.value

    val attempt
        get() = checkNotNull(state.attempt)

    fun openFarm() = open(CampaignRoute.farm)

    fun open(stop: CampaignStop) {
        journey.setResumed(true)
        journey.open()
        journey.openStop(stop.id)
    }

    /** One short line that starts and ends now. */
    fun drawLine(x: Float = 100f) {
        journey.begin(x, 200f)
        journey.point(x = x + 50, y = 250f)
        journey.finish()
    }

    /** Lets the ticker reach [ms] from now and run what is due there. */
    fun pass(ms: Long) {
        scope.advanceTimeBy(ms)
        scope.runCurrent()
    }

    /** Runs whatever is scheduled. Returns only if nothing repeats forever. */
    fun idle() = scope.advanceUntilIdle()

    fun close() {
        owner.clear()
        scope.runCurrent()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun journeyTest(store: FakeStore = FakeStore(), test: suspend CampaignHarness.() -> Unit) = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
    val harness = CampaignHarness(this, store)
    try {
        harness.test()
    } finally {
        harness.close()
        Dispatchers.resetMain()
    }
}
