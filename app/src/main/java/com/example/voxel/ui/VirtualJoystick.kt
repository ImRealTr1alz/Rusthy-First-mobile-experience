package com.example.voxel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianHudBorder
import com.example.ui.theme.ObsidianHudGlass
import kotlin.math.hypot

@Composable
fun VirtualJoystick(
    size: Dp = 128.dp,
    onMove: (x: Float, z: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier = modifier
            .size(size)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val maxRadius = (this.size.width / 2f) * 0.70f

                    fun updateFromPos(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0f) {
                            delta * (maxRadius / dist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        val nx = (clamped.x / maxRadius).coerceIn(-1f, 1f)
                        val nz = (-clamped.y / maxRadius).coerceIn(-1f, 1f)
                        onMove(nx, nz)
                    }

                    updateFromPos(down.position)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            knobOffset = Offset.Zero
                            onMove(0f, 0f)
                            break
                        }
                        updateFromPos(change.position)
                        change.consume()
                    }
                }
            }
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val outerRadius = this.size.minDimension / 2f - 4.dp.toPx()
        val knobRadius = outerRadius * 0.36f

        // Base ring
        drawCircle(
            color = ObsidianHudGlass,
            radius = outerRadius,
            center = center
        )
        drawCircle(
            color = ObsidianHudBorder,
            radius = outerRadius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Subtle directional tick marks
        val tickDist = outerRadius * 0.72f
        val tickColor = Color.White.copy(alpha = 0.18f)
        drawCircle(tickColor, radius = 2.5.dp.toPx(), center = center + Offset(0f, -tickDist))
        drawCircle(tickColor, radius = 2.5.dp.toPx(), center = center + Offset(0f, tickDist))
        drawCircle(tickColor, radius = 2.5.dp.toPx(), center = center + Offset(-tickDist, 0f))
        drawCircle(tickColor, radius = 2.5.dp.toPx(), center = center + Offset(tickDist, 0f))

        // Active Thumb Knob
        val knobPos = center + knobOffset
        drawCircle(
            color = EmeraldPrimary.copy(alpha = if (knobOffset == Offset.Zero) 0.35f else 0.75f),
            radius = knobRadius,
            center = knobPos
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = knobRadius,
            center = knobPos,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}
