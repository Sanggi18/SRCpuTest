// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.engine

import com.srcputest.workload.PermutationSolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLongArray
import kotlin.concurrent.thread

data class TestState(
    val running: Boolean = false,
    val gipsText: String = "0,000",
    val elapsedMs: Long = 0L,
    val timeInterval: Int = 10,
    val korakMs: Long = 54L,
    val series: IntArray = IntArray(1000),
    val columns: Int = 0,
    val maxGipsText: String? = null,
    val avgGipsText: String? = null,
    val minGipsText: String? = null,
    val verdict: String? = null,
    val throttledStartColumn: Int = -1,
    val throttledEndColumn: Int = -1,
    val throttledLevel: Int = 0
)

class TestEngine {
    private val numbers = intArrayOf(2, 3, 4, 5, 6, 7, 8)
    private val target = 12345
    private val timeIntervals = intArrayOf(10, 20, 30, 60, 120, 300, 600, 1800, 3600)

    private val _state = MutableStateFlow(TestState())
    val state: StateFlow<TestState> = _state.asStateFlow()

    private val running = AtomicBoolean(false)
    private var workers: List<Thread> = emptyList()
    private var counters = AtomicLongArray(0)

    private var testStartMs = 0L
    private var windowStartMs = 0L
    private var columnStartMs = 0L
    private var windowEvals = 0L
    private var graphAccum = 0L
    private var currentMips = 0L
    private var mipsMax = 0L
    private var passCount = 0
    private var korak = 54L
    private var timeInterval = 10
    private var testMinutes = 5
    private var threadCount = 20

    private val data = LongArray(1024)
    private val smoothed = LongArray(1000)
    private val normalized = IntArray(1000)
    private var columnCount = 0

    fun startTest(threadCount: Int, testMinutes: Int) {
        if (running.get()) return
        this.threadCount = threadCount.coerceIn(1, 100)
        this.testMinutes = testMinutes.coerceIn(5, 480)
        running.set(true)
        counters = AtomicLongArray(this.threadCount)
        windowEvals = 0L
        graphAccum = 0L
        currentMips = 0L
        mipsMax = 0L
        passCount = 0
        korak = 54L
        timeInterval = 10
        columnCount = 0
        data.fill(0L)
        smoothed.fill(0L)
        normalized.fill(0)
        testStartMs = System.currentTimeMillis()
        windowStartMs = testStartMs
        columnStartMs = testStartMs
        val pairs = buildPairs(numbers)
        val createdWorkers = mutableListOf<Thread>()
        var pairIndex = 0
        for (t in 0 until this.threadCount) {
            val solver = PermutationSolver(
                numbers = numbers,
                target = target,
                startPair = pairs[pairIndex],
                running = running,
                onLeaf = { counters.incrementAndGet(t) }
            )
            pairIndex++
            if (pairIndex > pairs.size - 1) pairIndex = 0
            val worker = thread(start = false, priority = 9) { solver.run() }
            createdWorkers.add(worker)
            worker.start()
        }
        workers = createdWorkers
        thread(start = true, priority = 10) { samplerLoop() }
        _state.value = TestState(running = true)
    }

    fun stopTest() {
        if (!running.getAndSet(false)) return
        for (worker in workers) {
            try {
                worker.join(2000)
            } catch (_: InterruptedException) {
            }
        }
        val elapsed = System.currentTimeMillis() - testStartMs
        normalize()
        val verdict = computeVerdict(elapsed)
        var maxText: String? = null
        var avgText: String? = null
        var minText: String? = null
        if (columnCount > 50) {
            maxText = formatGips(mipsMax)
            var sum = 0L
            var min = Int.MAX_VALUE
            val end = (columnCount - 28).coerceAtLeast(1)
            for (j in 0 until end) {
                sum += normalized[j]
                if (normalized[j] < min) min = normalized[j]
            }
            val avgC = (sum / end).toInt()
            avgText = formatGips(avgC * mipsMax / 500)
            minText = formatGips(min * mipsMax / 500)
        }
        _state.value = _state.value.copy(
            running = false,
            elapsedMs = elapsed,
            korakMs = korak,
            series = normalized.copyOf(),
            columns = columnCount,
            maxGipsText = maxText,
            avgGipsText = avgText,
            minGipsText = minText,
            verdict = verdict.text,
            throttledStartColumn = verdict.start,
            throttledEndColumn = verdict.end,
            throttledLevel = verdict.level
        )
    }

    private fun samplerLoop() {
        while (running.get()) {
            val now = System.currentTimeMillis()
            var drained = 0L
            for (t in 0 until threadCount) {
                drained += counters.getAndSet(t, 0L)
            }
            windowEvals += drained
            graphAccum += drained
            var elapsed = now - windowStartMs
            while (elapsed > 1000) {
                val rate = (windowEvals * 1000 + elapsed / 2) / elapsed
                windowEvals -= rate
                currentMips = rate / 160
                passCount++
                if (passCount > 3 && currentMips > mipsMax) {
                    mipsMax = currentMips
                }
                windowStartMs += 1000
                elapsed = now - windowStartMs
            }
            while (now - columnStartMs >= korak) {
                val colElapsed = now - columnStartMs
                val colValue = (graphAccum * korak + colElapsed / 2) / colElapsed
                graphAccum -= colValue
                data[columnCount] = colValue
                columnCount++
                if (columnCount > 1023) {
                    downsample()
                } else {
                    columnStartMs += korak
                }
            }
            if (now - testStartMs >= testMinutes * 60_000L || now - testStartMs >= 3_600_000L) {
                stopTest()
                return
            }
            normalize()
            if (running.get()) {
                _state.value = _state.value.copy(
                    running = true,
                    gipsText = formatGips(currentMips),
                    elapsedMs = now - testStartMs,
                    timeInterval = timeInterval,
                    korakMs = korak,
                    series = normalized.copyOf(),
                    columns = columnCount
                )
            }
            try {
                Thread.sleep(50)
            } catch (_: InterruptedException) {
            }
        }
    }

    private fun downsample() {
        data[16] = (data[16] * 4 + 1) / 3
        data[17] = (data[17] * 4 + 1) / 3
        data[18] = (data[18] * 4 + 1) / 3
        data[19] = (data[19] * 4 + 1) / 3
        for (i in 0 until 251) {
            data[i * 3 + 20] = data[i * 4 + 20] + (data[i * 4 + 21] + 1) / 3
            data[i * 3 + 21] = (data[i * 4 + 21] * 2 + 1) / 3 + (data[i * 4 + 22] * 2 + 1) / 3
            data[i * 3 + 22] = (data[i * 4 + 22] + 1) / 3 + data[i * 4 + 23]
        }
        for (i in 773 until 1014) {
            data[i] = 0L
        }
        columnCount = 773
        columnStartMs += korak
        korak = (korak * 4 + 1) / 3
        if (korak / timeInterval > 10) {
            timeInterval = timeIntervals.firstOrNull { it > timeInterval } ?: 3600
        }
    }

    private fun normalize() {
        val visible = (columnCount - 25).coerceIn(0, 1000)
        if (visible == 0) {
            normalized.fill(0)
            return
        }
        for (j in 0 until visible) {
            var sum = 0L
            for (k in -3..3) {
                sum += data[j + 20 + k]
            }
            smoothed[j] = sum
        }
        val limit = (columnCount / 100 + 4).coerceAtMost(visible)
        val top = LongArray(limit)
        var filled = 0
        for (j in 0 until visible) {
            val v = smoothed[j]
            if (filled < limit) {
                top[filled] = v
                filled++
            } else {
                for (k in 0 until filled) {
                    if (top[k] < v) {
                        top[k] = v
                        break
                    }
                }
            }
        }
        var jjl = top[0]
        var maxPl = top[0]
        for (k in 1 until filled) {
            if (top[k] < maxPl) maxPl = top[k]
            if (top[k] > jjl) jjl = top[k]
        }
        if (maxPl < jjl * 100 / 110) {
            maxPl = jjl * 100 / 110
        }
        for (j in 0 until visible) {
            var c = if (maxPl != 0L) (smoothed[j] * 500 / maxPl).toInt() else 0
            if (c > 500) c = 500
            normalized[j] = c
        }
        for (j in visible until 1000) {
            normalized[j] = 0
        }
    }

    private data class VerdictResult(
        val text: String,
        val start: Int = -1,
        val end: Int = -1,
        val level: Int = 0
    )

    private fun computeVerdict(elapsedMs: Long): VerdictResult {
        if (elapsedMs < 5 * 60_000L) {
            return VerdictResult("At least 5 min is necessary for CPU throttling analysis")
        }
        val win60 = (60_000 / korak + 1).toInt()
        val win5 = (5_000 / korak + 1).toInt()
        val limit = (columnCount - 25 - 1).coerceAtLeast(1)
        var tMin = 499
        var tMinStart = 0
        var tMinEnd = 0
        var i = 0
        while (i < limit - win60) {
            var sum = 0
            for (j in i until i + win60) {
                sum += normalized[j]
            }
            val avg = sum / win60
            if (avg < tMin) {
                tMin = avg
                tMinStart = i
                tMinEnd = i + win60
            }
            i++
        }
        var tMax2 = 1
        i = 0
        while (i < limit - win5) {
            var sum = 0
            for (j in i until i + win5) {
                sum += normalized[j]
            }
            val avg = sum / win5
            if (avg > tMax2) {
                tMax2 = avg
            }
            i++
        }
        val pct = tMin * 100 / tMax2
        return if (pct > 95) {
            VerdictResult("No CPU thermal throttling detected")
        } else {
            VerdictResult(
                text = "CPU throttled to $pct% of its max performance",
                start = tMinStart,
                end = tMinEnd,
                level = tMin
            )
        }
    }

    private fun buildPairs(numbers: IntArray): List<Pair<Int, Int>> {
        val a = numbers.copyOf()
        var duplicates = 0
        var i = 0
        while (i < a.size) {
            var j = i + 1
            while (j < a.size - duplicates) {
                if (a[i] == a[j]) {
                    val m = a[j]
                    var z = j
                    while (z < a.size - 1) {
                        a[z] = a[z + 1]
                        z++
                    }
                    a[a.size - 1] = m
                    duplicates++
                } else {
                    j++
                }
            }
            i++
        }
        val pairs = mutableListOf<Pair<Int, Int>>()
        val unique = a.size - duplicates
        for (x in 0 until unique) {
            for (y in 0 until unique) {
                if (x != y) pairs.add(Pair(x, y))
            }
        }
        var z = -1000000
        for (idx in unique until a.size) {
            if (z != a[idx]) {
                z = a[idx]
                var j = 0
                while (a[j] != a[idx]) j++
                pairs.add(Pair(j, idx))
            }
        }
        return pairs
    }

    companion object {
        fun formatGips(mips: Long): String {
            return "${mips / 1000},${(mips % 1000).toString().padStart(3, '0')}"
        }
    }
}
