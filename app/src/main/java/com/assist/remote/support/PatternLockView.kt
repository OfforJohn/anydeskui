package com.assist.remote.support

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.assist.remote.support.ui.theme.EETeal
import kotlin.math.sqrt

@Composable
fun PatternLockView(
    modifier: Modifier = Modifier,
    onPatternComplete: (List<Int>) -> Unit
) {
    var selectedDots by remember { mutableStateOf(emptyList<Int>()) }
    var currentTouchPoint by remember { mutableStateOf<Offset?>(null) }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            selectedDots = emptyList()
                            currentTouchPoint = offset
                        },
                        onDrag = { change, dragAmount ->
                            currentTouchPoint = change.position
                            val dotIndex = hitTest(change.position, size.width.toFloat(), size.height.toFloat())
                            if (dotIndex != -1 && dotIndex !in selectedDots) {
                                selectedDots = selectedDots + dotIndex
                            }
                        },
                        onDragEnd = {
                            if (selectedDots.size >= 3) {
                                onPatternComplete(selectedDots)
                            }
                            selectedDots = emptyList()
                            currentTouchPoint = null
                        },
                        onDragCancel = {
                            selectedDots = emptyList()
                            currentTouchPoint = null
                        }
                    )
                }
        ) {
            val dotRadius = 12.dp.toPx()
            val canvasWidth = size.width
            val canvasHeight = size.height
            val dotSpacingX = canvasWidth / 4
            val dotSpacingY = canvasHeight / 4

            // Draw lines
            if (selectedDots.isNotEmpty()) {
                for (i in 0 until selectedDots.size - 1) {
                    val startDot = selectedDots[i]
                    val endDot = selectedDots[i + 1]
                    val startPos = getDotPosition(startDot, dotSpacingX, dotSpacingY)
                    val endPos = getDotPosition(endDot, dotSpacingX, dotSpacingY)
                    drawLine(
                        color = EETeal,
                        start = startPos,
                        end = endPos,
                        strokeWidth = 8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                currentTouchPoint?.let { touchPoint ->
                    val lastDot = selectedDots.last()
                    val lastPos = getDotPosition(lastDot, dotSpacingX, dotSpacingY)
                    drawLine(
                        color = EETeal.copy(alpha = 0.5f),
                        start = lastPos,
                        end = touchPoint,
                        strokeWidth = 8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Draw dots
            for (i in 0 until 9) {
                val pos = getDotPosition(i, dotSpacingX, dotSpacingY)
                val isSelected = i in selectedDots
                
                drawCircle(
                    color = if (isSelected) EETeal else Color.LightGray.copy(alpha = 0.5f),
                    radius = dotRadius,
                    center = pos
                )
                
                if (isSelected) {
                    drawCircle(
                        color = EETeal.copy(alpha = 0.2f),
                        radius = dotRadius * 2.5f,
                        center = pos
                    )
                }
            }
        }
    }
}

private fun getDotPosition(index: Int, spacingX: Float, spacingY: Float): Offset {
    val col = index % 3
    val row = index / 3
    return Offset(spacingX * (col + 1), spacingY * (row + 1))
}

private fun hitTest(point: Offset, width: Float, height: Float): Int {
    val spacingX = width / 4
    val spacingY = height / 4
    val threshold = 30.dp.value * 2 // approx hit area

    for (i in 0 until 9) {
        val pos = getDotPosition(i, spacingX, spacingY)
        val dist = sqrt((point.x - pos.x).pow(2) + (point.y - pos.y).pow(2))
        if (dist < threshold) return i
    }
    return -1
}

private fun Float.pow(n: Int): Float {
    var result = 1f
    repeat(n) { result *= this }
    return result
}
