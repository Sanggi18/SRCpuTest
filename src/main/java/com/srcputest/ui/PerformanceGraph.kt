// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.srcputest.engine.TestState

@Composable
fun PerformanceGraph(state: TestState, modifier: Modifier = Modifier) {
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val accent = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier.clip(RoundedCornerShape(16.dp))
    ) {
        val px = size.width / 1000f
        val py = size.height / 500f
        drawRect(color = bg)

        val columns = state.columns
        if (columns >= 25) {
            val visible = minOf(columns - 25, 1000)
            if (visible >= 2) {
                val linePath = Path()
                val fillPath = Path()
                for (z in 0 until visible) {
                    val x = z * px
                    val y = ((500 - state.series[z]) * py).coerceIn(0f, size.height)
                    if (z == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                val endX = (visible - 1) * px
                fillPath.lineTo(endX, size.height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.28f),
                            accent.copy(alpha = 0.02f)
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    color = accent,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
            if (state.throttledStartColumn >= 0) {
                val bandTop = (500 - state.throttledLevel) * py - 3.5f * py
                drawRect(
                    color = accent.copy(alpha = 0.65f),
                    topLeft = Offset(state.throttledStartColumn * px, bandTop),
                    size = Size(
                        (state.throttledEndColumn - state.throttledStartColumn) * px,
                        7f * py
                    )
                )
            }
        }

        for (v in listOf(100, 200, 300, 400)) {
            val y = (500 - v) * py
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        val stepColumns = ((state.timeInterval * 1000L) / state.korakMs.coerceAtLeast(1L)).toInt().coerceAtLeast(1)
        var x = stepColumns
        while (x < 1000) {
            drawLine(
                gridColor,
                Offset(x * px, 0f),
                Offset(x * px, size.height),
                strokeWidth = 1f
            )
            x += stepColumns
        }
    }
}
