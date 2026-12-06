// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.monitor

import com.srcputest.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

data class CoreSample(
    val frequencyMhz: Int,
    val temperatureC: Int
)

data class MonitorState(
    val coreCount: Int = 0,
    val latest: List<CoreSample> = emptyList(),
    val maxFrequencyMhz: Int = 100,
    val maxTemperatureC: Int = 50,
    val frequencySeries: List<IntArray> = emptyList(),
    val temperatureSeries: List<IntArray> = emptyList(),
    val writeIndex: Int = 0,
    val filledCount: Int = 0,
    val historySize: Int = 100
)

class CpuMonitor(
    private val settingsProvider: () -> Settings
) {
    private val coreCount = detectCoreCount()
    val historySize = settingsProvider().monitorMemoryEntries.coerceIn(50, 200)
    private val zoneMap = autoDiscoverThermalMap(coreCount)

    private val _state = MutableStateFlow(MonitorState(historySize = historySize))
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    private val running = AtomicBoolean(false)
    private var monitorThread: Thread? = null

    private val freqRing = Array(coreCount) { IntArray(historySize) }
    private val tempRing = Array(coreCount) { IntArray(historySize) }
    private val freqSmooth = Array(coreCount) { IntArray(historySize) }
    private val tempSmooth = Array(coreCount) { IntArray(historySize) }

    private var writeIndex = 0
    private var filledCount = 0
    private var maxFrequencyMhz = 100
    private var maxTemperatureC = 50

    fun start() {
        if (running.getAndSet(true)) return
        monitorThread = thread(start = true, priority = 10) { monitorLoop() }
    }

    fun stop() {
        running.set(false)
        try {
            monitorThread?.join(2000)
        } catch (_: InterruptedException) {
        }
        monitorThread = null
    }

    private fun monitorLoop() {
        val freqRaw = IntArray(coreCount)
        val tempRaw = IntArray(coreCount)

        while (running.get()) {
            val tickStart = System.currentTimeMillis()
            val s = settingsProvider()
            val rootSnapshot = if (s.rootEnabled) {
                RootCpuReader.readAll(coreCount, zoneMap)
            } else {
                null
            }

            if (rootSnapshot != null) {
                for (i in 0 until coreCount) {
                    freqRaw[i] = rootSnapshot.frequencies[i]
                    if (freqRaw[i] > maxFrequencyMhz) maxFrequencyMhz = freqRaw[i]
                    tempRaw[i] = rootSnapshot.temperatures[i]
                    if (tempRaw[i] > maxTemperatureC) maxTemperatureC = tempRaw[i]
                }
            } else {
                for (i in 0 until coreCount) {
                    freqRaw[i] = readFrequencySysfs(i)
                    if (freqRaw[i] > maxFrequencyMhz) maxFrequencyMhz = freqRaw[i]
                    val temp = readTemperatureSysfs(zoneMap[i])
                    if (temp != null) {
                        tempRaw[i] = temp
                        if (temp > maxTemperatureC) maxTemperatureC = temp
                    }
                }
            }

            writeIndex = (writeIndex + 1) % historySize
            if (filledCount < historySize) filledCount++
            for (i in 0 until coreCount) {
                freqRing[i][writeIndex] = freqRaw[i]
                tempRing[i][writeIndex] = tempRaw[i]
            }

            smoothAll()

            val latest = (0 until coreCount).map { i ->
                CoreSample(freqRaw[i], tempRaw[i])
            }

            _state.value = MonitorState(
                coreCount = coreCount,
                latest = latest,
                maxFrequencyMhz = maxFrequencyMhz,
                maxTemperatureC = maxTemperatureC,
                frequencySeries = (0 until coreCount).map { freqSmooth[it].copyOf() },
                temperatureSeries = (0 until coreCount).map { tempSmooth[it].copyOf() },
                writeIndex = writeIndex,
                filledCount = filledCount,
                historySize = historySize
            )

            val workTime = System.currentTimeMillis() - tickStart
            if (workTime < s.monitorUpdateMs) {
                try {
                    Thread.sleep(s.monitorUpdateMs - workTime)
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    private fun smoothAll() {
        if (filledCount == 0) return
        val start = (writeIndex - filledCount + 1 + historySize) % historySize
        for (i in 0 until coreCount) {
            for (pos in 0 until filledCount) {
                val idx = (start + pos) % historySize
                val lo = maxOf(0, pos - 3)
                val hi = minOf(filledCount - 1, pos + 3)
                val window = hi - lo + 1
                var fSum = 0
                var tSum = 0
                for (p in lo..hi) {
                    val sIdx = (start + p) % historySize
                    fSum += freqRing[i][sIdx]
                    tSum += tempRing[i][sIdx]
                }
                freqSmooth[i][idx] = fSum / window
                tempSmooth[i][idx] = tSum / window
            }
        }
    }

    private fun readFrequencySysfs(core: Int): Int {
        val line = try {
            File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq").bufferedReader().use { it.readLine() }
        } catch (_: Exception) {
            null
        }
        return RootCpuReader.parseFreqMhz(line)
    }

    private fun readTemperatureSysfs(zone: Int): Int? {
        val line = try {
            File("/sys/class/thermal/thermal_zone$zone/temp").bufferedReader().use { it.readLine() }
        } catch (_: Exception) {
            null
        }
        return RootCpuReader.parseTempC(line)
    }

    private fun autoDiscoverThermalMap(cores: Int): IntArray {
        val cpuZones = ArrayList<Int>()
        val fallbackZones = ArrayList<Int>()
        for (zone in 0 until 64) {
            val tempReadable = try {
                File("/sys/class/thermal/thermal_zone$zone/temp").canRead()
            } catch (_: Exception) {
                false
            }
            if (!tempReadable) continue
            val type = try {
                File("/sys/class/thermal/thermal_zone$zone/type").readText().trim().lowercase()
            } catch (_: Exception) {
                ""
            }
            if (type.contains("cpu") || type.contains("cpuss") || type.contains("soc") || type.contains("tsens") || type.contains("apc")) {
                cpuZones.add(zone)
            } else {
                fallbackZones.add(zone)
            }
        }
        val chosen = if (cpuZones.isNotEmpty()) cpuZones else fallbackZones
        return IntArray(cores) { i ->
            when {
                chosen.isEmpty() -> i
                i < chosen.size -> chosen[i]
                else -> chosen.last()
            }
        }
    }

    private fun detectCoreCount(): Int {
        var fromSysfs = 1
        try {
            val files = File("/sys/devices/system/cpu/").listFiles()
            fromSysfs = files?.count { it.name.matches(Regex("cpu[0-9]+")) } ?: 1
        } catch (_: Exception) {
        }
        var fromStat = 1
        try {
            val lines = File("/proc/stat").readLines()
            fromStat = lines.count { it.matches(Regex("cpu[0-9]+\\s.*")) }
        } catch (_: Exception) {
        }
        val fromRuntime = Runtime.getRuntime().availableProcessors()
        return minOf(32, maxOf(fromSysfs, fromStat, fromRuntime))
    }
}
