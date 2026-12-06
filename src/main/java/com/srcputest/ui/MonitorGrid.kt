// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.srcputest.R
import com.srcputest.monitor.MonitorState
import com.srcputest.settings.Settings

@Composable
fun MonitorGrid(
    monitorState: MonitorState,
    settings: Settings,
    modifier: Modifier = Modifier
) {
    if (monitorState.coreCount == 0) return
    val rows = (0 until monitorState.coreCount).chunked(4)
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (row in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (core in row) {
                    CoreCell(
                        core = core,
                        state = monitorState,
                        settings = settings,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.05f)
                    )
                }
                repeat(4 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CoreCell(
    core: Int,
    state: MonitorState,
    settings: Settings,
    modifier: Modifier
) {
    val sample = state.latest.getOrNull(core) ?: return
    val freqText = if (sample.frequencyMhz == 0) {
        stringResource(R.string.offline)
    } else {
        "%.2fG".format(sample.frequencyMhz / 1000f)
    }
    val cellBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val accent = MaterialTheme.colorScheme.primary
    val tempColor = MaterialTheme.colorScheme.tertiary
    val historySize = state.historySize.coerceAtLeast(1)
    val count = state.filledCount.coerceIn(0, historySize)
    val start = (state.writeIndex - count + 1 + historySize) % historySize

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cellBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = freqText,
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (settings.showTemperature) {
                    Text(
                        text = "${sample.temperatureC}°",
                        color = tempColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                if (count < 2 || historySize <= 1) return@Canvas

                val freqSeries = state.frequencySeries.getOrNull(core)
                val tempSeries = state.temperatureSeries.getOrNull(core)

                if (settings.showFrequency && freqSeries != null && freqSeries.size == historySize) {
                    drawSeriesLine(
                        series = freqSeries,
                        start = start,
                        count = count,
                        historySize = historySize,
                        max = state.maxFrequencyMhz,
                        color = accent,
                        fillArea = true
                    )
                }
                if (settings.showTemperature && tempSeries != null && tempSeries.size == historySize) {
                    drawSeriesLine(
                        series = tempSeries,
                        start = start,
                        count = count,
                        historySize = historySize,
                        max = state.maxTemperatureC,
                        color = tempColor,
                        fillArea = false
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSeriesLine(
    series: IntArray,
    start: Int,
    count: Int,
    historySize: Int,
    max: Int,
    color: Color,
    fillArea: Boolean
) {
    if (max <= 0 || historySize <= 1 || count < 2) return
    val linePath = Path()
    val fillPath = if (fillArea) Path() else null
    val stepX = size.width / (historySize - 1).toFloat()

    for (i in 0 until count) {
        val value = series[(start + i) % historySize]
        val px = i * stepX
        val py = (size.height - value * 0.92f * size.height / max).coerceIn(0f, size.height)
        if (i == 0) {
            linePath.moveTo(px, py)
            fillPath?.moveTo(px, size.height)
            fillPath?.lineTo(px, py)
        } else {
            linePath.lineTo(px, py)
            fillPath?.lineTo(px, py)
        }
    }

    if (fillPath != null) {
        fillPath.lineTo((count - 1) * stepX, size.height)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    color.copy(alpha = 0.20f),
                    color.copy(alpha = 0.02f)
                )
            )
        )
    }

    drawPath(
        path = linePath,
        color = color,
        style = Stroke(
            width = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
