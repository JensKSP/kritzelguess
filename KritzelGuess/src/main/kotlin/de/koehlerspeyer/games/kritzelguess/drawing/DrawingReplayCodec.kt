/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.drawing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs

internal object DrawingReplayCodec {
    private const val MAGIC = 0x4b475231
    private const val MIN_BRUSH_WIDTH = 0.1f
    private const val VARINT_CONTINUE = 128
    private const val VARINT_DATA_MASK = 127
    private const val VARINT_STEP_BITS = 7
    private const val VARINT_LAST_SHIFT = 28
    private const val VARINT_LAST_FORBIDDEN_BITS = 0xf8

    fun encode(replay: DrawingReplay): ByteArray {
        validateHeader(replay)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(MAGIC)
            output.writeBoolean(replay.isIncomplete)
            output.writeInt(replay.durationMs.toInt())
            output.writeFloat(replay.bounds.left)
            output.writeFloat(replay.bounds.top)
            output.writeFloat(replay.bounds.right)
            output.writeFloat(replay.bounds.bottom)
            output.writeFloat(replay.brushWidth)
            output.writeInt(replay.events.size)
            var previousTime = 0L
            replay.events.forEach { event ->
                require(event.timeMs in previousTime..replay.durationMs)
                output.writeByte(event.type.ordinal)
                writeUnsigned(output, (event.timeMs - previousTime).toInt())
                when (event.type) {
                    DrawingReplayEventType.BEGIN -> writeBeginPoint(output, event)
                    DrawingReplayEventType.POINT -> writePoint(output, event)
                    DrawingReplayEventType.UNDO -> writeUnsigned(output, event.strokeId)
                    DrawingReplayEventType.END,
                    DrawingReplayEventType.CLEAR,
                    DrawingReplayEventType.LOCK -> Unit
                }
                previousTime = event.timeMs
                require(bytes.size() <= DrawingReplayLimits.MAX_BYTES)
            }
        }
        // The receive-side state validation is also applied to local snapshots before transmission.
        return bytes.toByteArray().also { decode(it) }
    }

    fun decode(bytes: ByteArray): DrawingReplay {
        require(bytes.size <= DrawingReplayLimits.MAX_BYTES)
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            require(input.readInt() == MAGIC)
            val isIncomplete = input.readBoolean()
            val duration = input.readInt().toLong()
            val bounds =
                DrawingBounds(
                    left = input.readFloat(),
                    top = input.readFloat(),
                    right = input.readFloat(),
                    bottom = input.readFloat(),
                )
            val width = input.readFloat()
            val count = input.readInt()
            require(count in 0..DrawingReplayLimits.MAX_EVENTS && count <= input.available() / 2)
            val header =
                DrawingReplay(
                    bounds = bounds,
                    brushWidth = width,
                    durationMs = duration,
                    events = emptyList(),
                    isIncomplete = isIncomplete,
                )
            validateHeader(header)
            val events = ArrayList<DrawingReplayEvent>(count)
            val state = DecodeState()
            repeat(count) {
                val type = DrawingReplayEventType.entries.getOrNull(input.readUnsignedByte())
                requireNotNull(type)
                val time = state.time + readUnsigned(input)
                require(time in state.time..duration && !state.isLocked)
                val event = readEvent(input = input, type = type, time = time, state = state)
                state.accept(event)
                events += event
            }
            require(input.available() == 0)
            return header.copy(events = events)
        }
    }

    fun chunks(bytes: ByteArray): List<ByteArray> {
        require(bytes.size <= DrawingReplayLimits.MAX_BYTES)
        return (bytes.indices step DrawingReplayLimits.CHUNK_BYTES).map { start ->
            bytes.copyOfRange(
                fromIndex = start,
                toIndex = minOf(a = start + DrawingReplayLimits.CHUNK_BYTES, b = bytes.size),
            )
        }
    }

    private fun readEvent(
        input: DataInputStream,
        type: DrawingReplayEventType,
        time: Long,
        state: DecodeState,
    ): DrawingReplayEvent {
        val id =
            if (type == DrawingReplayEventType.BEGIN || type == DrawingReplayEventType.UNDO) {
                readUnsigned(input)
            } else if (type == DrawingReplayEventType.POINT || type == DrawingReplayEventType.END) {
                state.active
            } else {
                0
            }
        val hasPoint = type == DrawingReplayEventType.BEGIN || type == DrawingReplayEventType.POINT
        val x = if (hasPoint) input.readFloat() else 0f
        val y = if (hasPoint) input.readFloat() else 0f
        require(x.isFinite() && y.isFinite())
        require(abs(x) <= DrawingReplayLimits.MAX_COORDINATE)
        require(abs(y) <= DrawingReplayLimits.MAX_COORDINATE)
        return DrawingReplayEvent(type = type, timeMs = time, strokeId = id, x = x, y = y)
    }

    private fun validateHeader(replay: DrawingReplay) {
        require(replay.durationMs in 0..DrawingReplayLimits.MAX_DURATION_MS)
        require(replay.events.size <= DrawingReplayLimits.MAX_EVENTS)
        require(replay.brushWidth.isFinite() && replay.brushWidth in MIN_BRUSH_WIDTH..LOGICAL_SIZE)
        val bounds = replay.bounds
        require(
            listOf(bounds.left, bounds.top, bounds.right, bounds.bottom).all {
                it.isFinite() && abs(it) <= DrawingReplayLimits.MAX_COORDINATE
            },
        )
        require(bounds.width > 0 && bounds.height > 0)
    }

    private fun writePoint(output: DataOutputStream, event: DrawingReplayEvent) {
        output.writeFloat(event.x)
        output.writeFloat(event.y)
    }

    private fun writeBeginPoint(output: DataOutputStream, event: DrawingReplayEvent) {
        writeUnsigned(output, event.strokeId)
        writePoint(output, event)
    }

    private fun writeUnsigned(output: DataOutputStream, value: Int) {
        require(value >= 0)
        var remaining = value
        while (remaining >= VARINT_CONTINUE) {
            output.writeByte(remaining and VARINT_DATA_MASK or VARINT_CONTINUE)
            remaining = remaining ushr VARINT_STEP_BITS
        }
        output.writeByte(remaining)
    }

    private fun readUnsigned(input: DataInputStream): Int {
        var result = 0
        for (shift in 0..VARINT_LAST_SHIFT step VARINT_STEP_BITS) {
            val next = input.readUnsignedByte()
            if (shift == VARINT_LAST_SHIFT) require(next and VARINT_LAST_FORBIDDEN_BITS == 0)
            result = result or (next and VARINT_DATA_MASK shl shift)
            if (next and VARINT_CONTINUE == 0) return result
        }
        error("Invalid replay integer")
    }

    private class DecodeState {
        var active = 0
        var time = 0L
        var isLocked = false
        private var points = 0
        private var highestId = 0
        private val completed = mutableListOf<Int>()

        fun accept(event: DrawingReplayEvent) {
            when (event.type) {
                DrawingReplayEventType.BEGIN -> {
                    require(active == 0 && event.strokeId > highestId)
                    active = event.strokeId
                    highestId = active
                    point()
                }
                DrawingReplayEventType.POINT -> {
                    require(active != 0)
                    point()
                }
                DrawingReplayEventType.END -> {
                    require(active != 0)
                    completed += active
                    active = 0
                }
                DrawingReplayEventType.UNDO -> {
                    require(active == 0 && completed.lastOrNull() == event.strokeId)
                    completed.removeAt(completed.lastIndex)
                }
                DrawingReplayEventType.CLEAR -> {
                    require(active == 0)
                    completed.clear()
                }
                DrawingReplayEventType.LOCK -> {
                    active = 0
                    isLocked = true
                }
            }
            time = event.timeMs
        }

        private fun point() {
            points++
            require(points <= DrawingReplayLimits.MAX_POINTS)
        }
    }
}
