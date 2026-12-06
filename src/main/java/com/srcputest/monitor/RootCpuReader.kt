// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.monitor

import android.os.Build
import java.util.concurrent.TimeUnit

data class RootCpuSnapshot(
    val frequencies: IntArray,
    val temperatures: IntArray
)

object RootCpuReader {
    fun requestRootAccess(): Boolean {
        val output = runSu("id", timeoutMs = 5_000L) ?: return false
        return output.contains("uid=0")
    }

    fun readAll(coreCount: Int, zoneMap: IntArray): RootCpuSnapshot? {
        val uniqueZones = zoneMap.take(coreCount).distinct()
        val zoneList = uniqueZones.joinToString(" ")
        val cmd = buildString {
            append("i=0; while [ \$i -lt $coreCount ]; do ")
            append("p=/sys/devices/system/cpu/cpu\$i/cpufreq/scaling_cur_freq; ")
            append("echo \"F:\$i:\$(cat \"\$p\" 2>/dev/null)\"; ")
            append("i=\$((i+1)); done; ")
            if (zoneList.isNotEmpty()) {
                append("for z in $zoneList; do ")
                append("echo \"T:\$z:\$(cat /sys/class/thermal/thermal_zone\$z/temp 2>/dev/null)\"; ")
                append("done")
            }
        }
        val output = runSu(cmd, timeoutMs = 1_500L) ?: return null
        val freqs = IntArray(coreCount)
        val zoneTemps = HashMap<Int, Int>(uniqueZones.size)

        output.lineSequence().forEach { line ->
            when {
                line.startsWith("F:") -> {
                    val parts = line.split(':', limit = 3)
                    if (parts.size == 3) {
                        val core = parts[1].toIntOrNull()
                        if (core != null && core in 0 until coreCount) {
                            freqs[core] = parseFreqMhz(parts[2])
                        }
                    }
                }
                line.startsWith("T:") -> {
                    val parts = line.split(':', limit = 3)
                    if (parts.size == 3) {
                        val zone = parts[1].toIntOrNull()
                        val temp = parseTempC(parts[2])
                        if (zone != null && temp != null) {
                            zoneTemps[zone] = temp
                        }
                    }
                }
            }
        }

        val temps = IntArray(coreCount) { i -> zoneTemps[zoneMap[i]] ?: 0 }
        return RootCpuSnapshot(freqs, temps)
    }

    fun parseFreqMhz(raw: String?): Int {
        if (raw.isNullOrBlank() || raw.contains("Turned off", ignoreCase = true)) return 0
        val trimmed = raw.trim()
        val cut = when {
            trimmed.length > 6 -> trimmed.substring(0, 4)
            trimmed.length > 2 -> trimmed.substring(0, 3)
            else -> trimmed
        }
        return cut.toIntOrNull() ?: 0
    }

    fun parseTempC(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        var text = raw.trim()
        if (text.length > 8) text = text.substring(0, 6)
        var z = text.toIntOrNull() ?: return null
        while (z > 99) z /= 10
        return z
    }

    private fun runSu(command: String, timeoutMs: Long): String? {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            } else {
                process.waitFor()
                true
            }
            if (!finished) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) process.destroyForcibly()
                else process.destroy()
                return null
            }
            if (process.exitValue() != 0) return null
            process.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            process?.destroy()
        }
    }
}
