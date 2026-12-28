/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.ui.geometry.Offset

/** How the robot stands at one moment, in the units of its head. By itself it waits with one hand raised. */
internal data class RobotPose(
    val hand: Offset = RaisedHand,
    /** How far the other hand is up, from 0 to 1. */
    val otherHand: Float = 0f,
    /** Where the hat is, seen from the head, and how far it tilts around the hand that holds it. */
    val hat: Offset = Offset.Zero,
    val hatTilt: Float = 0f,
    /** How high it jumps. */
    val hop: Float = 0f,
    /** How far it leans, in degrees. */
    val lean: Float = 0f,
    /** Its width while it spins around. It is negative as long as the other side is in front. */
    val width: Float = 1f,
)

/** Where the raised hand is, and where it takes the hat. */
internal val RaisedHand = Offset(x = 44f, y = 29f)
internal val Brim = Offset(x = 39.5f, y = 22.5f)
