/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect as AndroidRect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.platform.app.InstrumentationRegistry
import de.koehlerspeyer.games.kritzelguess.drawing.DrawingSnapshot
import de.koehlerspeyer.games.kritzelguess.drawing.ViewportTransform
import de.koehlerspeyer.games.kritzelguess.game.GameViewModel
import org.json.JSONArray
import org.json.JSONObject

/** Screen-space placement shared by every live reference trace, including accessibility-only journeys. */
internal class DrawingTraceArea(
    val canvas: Rect,
    val content: Rect,
    val controls: List<Rect>,
    val margin: Float,
    val viewport: ViewportTransform,
) {
    val safe: Rect = content.inflate(-margin)

    /** Fit all ink uniformly; clipping strokes or moving individual points would change the reference. */
    fun fit(source: DrawingSnapshot): DrawingSnapshot {
        val points = source.strokes.flatMap { it.points }
        require(points.isNotEmpty()) { "Empty reference trace" }
        val radius = source.strokes.maxOf { it.width } * viewport.scale / 2
        val destination = safe.inflate(-radius)
        require(destination.width > 0 && destination.height > 0) { "No unobstructed drawing space: $this" }
        val left = points.minOf { it.x }
        val top = points.minOf { it.y }
        val width = points.maxOf { it.x } - left
        val height = points.maxOf { it.y } - top
        val scale =
            minOf(
                    a = if (width > 0) destination.width / width else Float.POSITIVE_INFINITY,
                    b = if (height > 0) destination.height / height else Float.POSITIVE_INFINITY,
                )
                .let { if (it.isFinite()) it else 1f }
        val x = destination.center.x - width * scale / 2
        val y = destination.center.y - height * scale / 2
        return source
            .copy(
                strokes =
                    source.strokes.map { stroke ->
                        stroke.copy(
                            points =
                                stroke.points.map { point ->
                                    point.copy(
                                        x = viewport.toLogicalX(x + (point.x - left) * scale - canvas.left),
                                        y = viewport.toLogicalY(y + (point.y - top) * scale - canvas.top),
                                    )
                                },
                        )
                    },
            )
            .also { verify(it) }
    }

    fun inkBounds(drawing: DrawingSnapshot): Rect {
        val ink =
            drawing.strokes.flatMap { stroke ->
                val radius = stroke.width * viewport.scale / 2
                stroke.points.map { point ->
                    val x = canvas.left + point.x * viewport.scale + viewport.offsetX
                    val y = canvas.top + point.y * viewport.scale + viewport.offsetY
                    Rect(left = x - radius, top = y - radius, right = x + radius, bottom = y + radius)
                }
            }
        return Rect(
            left = ink.minOf { it.left },
            top = ink.minOf { it.top },
            right = ink.maxOf { it.right },
            bottom = ink.maxOf { it.bottom },
        )
    }

    fun verify(drawing: DrawingSnapshot) {
        val ink = inkBounds(drawing)
        // Allow subpixel roundoff from the inverse viewport transform, never a clipped stroke.
        check(safe.inflate(.01f).contains(ink.topLeft) && safe.inflate(.01f).contains(ink.bottomRight)) {
            "Reference ink $ink exceeds the inset drawing area $safe"
        }
        check(controls.none { it.overlaps(ink) }) { "Reference ink intersects a game control" }
    }

    fun report(drawing: DrawingSnapshot): JSONObject =
        JSONObject()
            .put("canvas", rectangle(canvas))
            .put("content", rectangle(content))
            .put("safe", rectangle(safe))
            .put("ink", if (drawing.isEmpty) JSONArray() else rectangle(inkBounds(drawing)))
            .put("marginPx", margin)
            .put(
                "world",
                JSONArray(
                    listOf(
                        viewport.bounds.left,
                        viewport.bounds.top,
                        viewport.bounds.right,
                        viewport.bounds.bottom,
                    ),
                ),
            )
            .put("controls", JSONArray(controls.map { rectangle(it) }))

    companion object {
        private const val WAIT_MS = 15_000L
        private const val POLL_MS = 50L
        private const val SETTLE_MS = 150L
        private const val MIN_MARGIN_DP = 24f
        private val tags =
            setOf(
                "drawing_canvas",
                "prompt_flash",
                "start_round",
                "wrong_guess_overlay",
            )

        fun read(game: GameViewModel): DrawingTraceArea = read(game.tracedPaper())

        fun read(paper: TracedPaper): DrawingTraceArea {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val service = automation.serviceInfo
            val previousFlags = service.flags
            service.flags =
                previousFlags or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            automation.serviceInfo = service
            return try {
                measure(paper)
            } finally {
                service.flags = previousFlags
                automation.serviceInfo = service
            }
        }

        private fun measure(paper: TracedPaper): DrawingTraceArea {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val deadline = SystemClock.elapsedRealtime() + WAIT_MS
            var settledAt = 0L
            var lastNodes: Map<String, Rect> = emptyMap()
            while (SystemClock.elapsedRealtime() < deadline) {
                val nodes = mutableMapOf<String, Rect>()
                instrumentation.uiAutomation.rootInActiveWindow?.let { root ->
                    if (root.packageName == "com.android.systemui") {
                        // Android's first fullscreen visit has a Got it hint; dismiss it like a player before tracing.
                        root
                            .findAccessibilityNodeInfosByViewId("com.android.systemui:id/ok")
                            .firstOrNull()
                            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    } else {
                        collect(root, tags + paper.panels.tags, nodes)
                    }
                }
                lastNodes = nodes
                if (isReady(paper.panels, nodes)) {
                    if (settledAt == 0L) settledAt = SystemClock.elapsedRealtime()
                    if (SystemClock.elapsedRealtime() - settledAt >= SETTLE_MS) return create(paper, nodes)
                } else {
                    settledAt = 0L
                }
                SystemClock.sleep(POLL_MS)
            }
            error("Cannot measure the drawing canvas and controls after the prompt disappears: $lastNodes")
        }

        private fun isReady(panels: PaperPanels, nodes: Map<String, Rect>): Boolean {
            if ("prompt_flash" in nodes || "start_round" in nodes) return false
            val isPortrait = panels.header in nodes && panels.tools in nodes
            return "drawing_canvas" in nodes && (panels.side in nodes || isPortrait)
        }

        private fun create(paper: TracedPaper, nodes: Map<String, Rect>): DrawingTraceArea {
            val canvas = nodes.getValue("drawing_canvas")
            val side = nodes[paper.panels.side]
            val header = nodes[paper.panels.header]
            val tools = nodes[paper.panels.tools]
            val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            val free = canvas.beside(side)
            val content =
                Rect(
                    left = free.left,
                    top =
                        maxOf(
                            a = header?.bottom ?: canvas.top,
                            b = nodes["wrong_guess_overlay"]?.bottom ?: canvas.top,
                        ),
                    right = free.right,
                    bottom = minOf(a = canvas.bottom, b = tools?.top ?: canvas.bottom),
                )
            val margin = MIN_MARGIN_DP * density
            check(content.width > 2 * margin && content.height > 2 * margin) {
                "No unobstructed drawing area between the game panels: $nodes"
            }
            return DrawingTraceArea(
                canvas = canvas,
                content = content,
                controls = listOfNotNull(side, header, tools),
                margin = margin,
                viewport =
                    ViewportTransform(
                        screenWidth = canvas.width,
                        screenHeight = canvas.height,
                        bounds = paper.document.bounds(),
                    ),
            )
        }

        private fun collect(node: AccessibilityNodeInfo, wanted: Set<String>, output: MutableMap<String, Rect>) {
            val tag = node.viewIdResourceName?.substringAfterLast('/')
            if (node.isVisibleToUser && tag in wanted) {
                val bounds = AndroidRect()
                node.getBoundsInScreen(bounds)
                output[checkNotNull(tag)] =
                    Rect(
                        left = bounds.left.toFloat(),
                        top = bounds.top.toFloat(),
                        right = bounds.right.toFloat(),
                        bottom = bounds.bottom.toFloat(),
                    )
            }
            repeat(node.childCount) { index -> node.getChild(index)?.let { collect(it, wanted, output) } }
        }

        private fun rectangle(rect: Rect): JSONArray = JSONArray(listOf(rect.left, rect.top, rect.right, rect.bottom))
    }
}

/** The part of this canvas beside the [panel], which stands on the left in layouts from right to left. */
internal fun Rect.beside(panel: Rect?): Rect =
    when {
        panel == null -> this
        panel.left - left < right - panel.right -> copy(left = maxOf(a = left, b = panel.right))
        else -> copy(right = minOf(a = right, b = panel.left))
    }

/** Compose rules must advance the prompt animation before the accessibility-only measurement starts. */
internal fun ComposeTestRule.awaitDrawingPrompt() {
    waitUntil(15_000) { onAllNodesWithTag("prompt_flash").fetchSemanticsNodes().isEmpty() }
    waitForIdle()
}
