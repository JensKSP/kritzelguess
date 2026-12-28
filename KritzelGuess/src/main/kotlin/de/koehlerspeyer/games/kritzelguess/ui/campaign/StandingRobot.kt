/*
 * Copyright (c) 2026 Jens Köhler <kritzelguess@koehler-speyer.de>
 * SPDX-License-Identifier: MIT
 * See LICENSE in the project root for the full license text.
 */
package de.koehlerspeyer.games.kritzelguess.ui.campaign

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import de.koehlerspeyer.games.kritzelguess.ui.DoodleLayer
import de.koehlerspeyer.games.kritzelguess.ui.DoodlePen
import de.koehlerspeyer.games.kritzelguess.ui.RobotFace
import de.koehlerspeyer.games.kritzelguess.ui.RobotHat
import de.koehlerspeyer.games.kritzelguess.ui.drawLayer
import de.koehlerspeyer.games.kritzelguess.ui.limb
import de.koehlerspeyer.games.kritzelguess.ui.theme.Geranienrot
import de.koehlerspeyer.games.kritzelguess.ui.theme.Holzbraun
import de.koehlerspeyer.games.kritzelguess.ui.theme.Lodengruen

/**
 * The robot in full length, waving, wherever it waits for the player. It takes its [pose] and draws the [extras] around
 * it with every frame, so both can move.
 */
@Composable
internal fun StandingRobot(
    height: Dp,
    modifier: Modifier = Modifier,
    extras: DrawScope.() -> Unit = {},
    pose: () -> RobotPose = { Waiting },
) {
    Canvas(modifier.size(width = height * ROBOT_WIDTH / ROBOT_HEIGHT, height = height)) {
        scale(size.height / ROBOT_HEIGHT, pivot = Offset.Zero) {
            translate(left = ROBOT_WIDTH / 2 - ROBOT_MIDDLE, top = -ROBOT_TOP) {
                drawOval(
                    color = RobotShadow,
                    topLeft = Offset(x = 10f, y = 54.5f),
                    size = Size(width = 28f, height = 5f),
                )
                val now = pose()
                withTransform({
                    translate(top = -now.hop)
                    rotate(degrees = now.lean, pivot = Feet)
                    scale(scaleX = now.width, scaleY = 1f, pivot = Feet)
                }) {
                    drawRobot(now)
                }
                extras()
            }
        }
    }
}

private fun DrawScope.drawRobot(pose: RobotPose) {
    val up = pose.otherHand
    drawArm(
        shoulder = Offset(x = 12f, y = 41f),
        elbow = Offset(x = 5f, y = 42f - 4 * up),
        hand = Offset(x = 4f, y = 49f - 20 * up),
    )
    RobotBody.forEach { drawLayer(it) }
    RobotFace.forEach { drawLayer(it) }
    if (pose.hat.y < 0) Antenna.forEach { drawLayer(it) }
    translate(left = pose.hat.x, top = pose.hat.y) {
        rotate(degrees = pose.hatTilt, pivot = Brim) { RobotHat.forEach { drawLayer(it) } }
    }
    // The higher the hand, the longer the arm. Robots can do that.
    val stretch = (RaisedHand.y - pose.hand.y).coerceAtLeast(0f)
    drawArm(
        shoulder = Offset(x = 36f, y = 41f),
        elbow = Offset(x = 43f + stretch * .3f, y = 38f - stretch * .3f),
        hand = pose.hand,
    )
}

private fun DrawScope.drawArm(shoulder: Offset, elbow: Offset, hand: Offset) {
    val arm =
        Path().apply {
            moveTo(x = shoulder.x, y = shoulder.y)
            quadraticTo(x1 = elbow.x, y1 = elbow.y, x2 = hand.x, y2 = hand.y)
        }
    limb(arm, width = 2.4f, color = Steel).forEach { drawLayer(it) }
}

private val RobotBody by lazy {
    limb("M17,47 V56 M31,47 V56", width = 2.4f, color = Steel) +
        DoodleLayer(
            "M12.5,57.5 q0,-4 5,-4 q4,0 4,4 Z M27,57.5 q0,-4 4.5,-4 q5,0 5,4 Z",
            fill = Holzbraun,
            pen = DoodlePen(1.3f),
        ) +
        DoodleLayer("M14,37 H34 V46 Q34,49 31,49 H17 Q14,49 14,46 Z", fill = Lodengruen, pen = DoodlePen(1.4f)) +
        DoodleLayer("M19,37 V49 M29,37 V49", pen = DoodlePen(2f, Geranienrot))
}

// What the hat hides.
private val Antenna by lazy {
    listOf(
        DoodleLayer("M24,22 V17", pen = DoodlePen(1.6f)),
        DoodleLayer("M21.8,15.4 a2.2,2.2 0 1,0 4.4,0 a2.2,2.2 0 1,0 -4.4,0 Z", fill = Geranienrot, pen = DoodlePen(1f)),
    )
}

private val Feet = Offset(x = 24f, y = 57f)
private val Waiting = RobotPose()
private val Steel = Color(0xFFA9B4C4)
private val RobotShadow = Color(0x668A744A)

// In the units of the robot's head.
private const val ROBOT_WIDTH = 46f
private const val ROBOT_MIDDLE = 24f
private const val ROBOT_TOP = 2f
private const val ROBOT_HEIGHT = 58f
