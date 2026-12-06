/*
 * Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize

/** Keeps a visual overlay in hit testing while sharing every event with the drawing canvas below it. */
internal fun Modifier.passThroughPointerInput(): Modifier = this then PassThroughPointerElement

private data object PassThroughPointerElement : ModifierNodeElement<PassThroughPointerNode>() {
    override fun create() = PassThroughPointerNode()

    override fun update(node: PassThroughPointerNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "passThroughPointerInput"
    }
}

private class PassThroughPointerNode : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit

    override fun onCancelPointerInput() = Unit

    override fun sharePointerInputWithSiblings() = true
}
