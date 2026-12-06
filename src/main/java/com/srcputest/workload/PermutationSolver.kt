// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.workload

import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToLong

class PermutationSolver(
    numbers: IntArray,
    private val target: Int,
    startPair: Pair<Int, Int>,
    private val running: AtomicBoolean,
    private val onLeaf: () -> Unit
) {
    private val a = IntArray(10)
    private val b = IntArray(19)
    private val c = DoubleArray(19)
    private val bb = numbers.size
    private var best = -1000000
    private var valid = true

    init {
        for (i in 0 until 10) {
            a[i] = if (i < numbers.size) numbers[i] else 0
        }
        b[0] = startPair.first
        b[1] = startPair.second
    }

    fun run() {
        Process.setThreadPriority(10)
        best = -1000000
        while (running.get()) {
            permute(2, 0, 2)
            best = 0
        }
    }

    private fun permute(i: Int, i2: Int, i3: Int) {
        if (!running.get()) return
        if (i != bb) {
            for (n in 0 until bb) {
                var usable = true
                for (k in 0 until i + i2) {
                    if (n == b[k]) {
                        usable = false
                        break
                    }
                }
                if (usable) {
                    b[i3] = n
                    permute(i + 1, i2, i3 + 1)
                }
            }
            if (i - 1 > i2) {
                for (op in -4 until 0) {
                    b[i3] = op
                    permute(i, i2 + 1, i3 + 1)
                }
            }
            return
        }
        if (i2 != bb - 1) {
            for (op in -4 until 0) {
                b[i3] = op
                permute(i, i2 + 1, i3 + 1)
            }
            return
        }
        var sp = 0
        valid = true
        for (t in 0 until bb * 2 - 1) {
            val token = b[t]
            if (token >= 0) {
                c[sp] = a[token].toDouble()
                sp++
            } else {
                when (token) {
                    -1 -> {
                        c[sp - 2] = c[sp - 2] + c[sp - 1]
                        sp--
                    }
                    -2 -> {
                        c[sp - 2] = c[sp - 2] - c[sp - 1]
                        sp--
                    }
                    -3 -> {
                        c[sp - 2] = c[sp - 2] * c[sp - 1]
                        sp--
                    }
                    -4 -> {
                        if (c[sp - 1] == 0.0) {
                            valid = false
                            sp--
                        } else {
                            c[sp - 2] = c[sp - 2] / c[sp - 1]
                            sp--
                        }
                    }
                }
            }
        }
        onLeaf()
        c[0] = (c[0] * 1.0E7).roundToLong() / 1.0E7
        if (valid && c[0] == c[0].toInt().toDouble() && abs(c[0] - target) < abs(best - target)) {
            best = c[0].toInt()
        }
    }
}
