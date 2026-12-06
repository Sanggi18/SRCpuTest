// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.srcputest.engine.TestEngine
import com.srcputest.engine.TestState
import com.srcputest.monitor.CpuMonitor
import com.srcputest.monitor.MonitorState
import com.srcputest.settings.Settings
import com.srcputest.settings.SettingsStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

class CpuTestViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = SettingsStore(application.applicationContext)
    val settings: StateFlow<Settings> = settingsStore.settings

    private val engine = TestEngine()
    val testState: StateFlow<TestState> = engine.state

    private val _monitorState = MutableStateFlow(MonitorState())
    val monitorState: StateFlow<MonitorState> = _monitorState.asStateFlow()

    private var monitor: CpuMonitor? = null
    private var monitorJob: Job? = null
    private var appInForeground = false

    init {
        viewModelScope.launch {
            settingsStore.settings
                .distinctUntilChangedBy { Pair(it.cpuMonitor, it.monitorMemoryEntries) }
                .collect { s ->
                    if (!s.cpuMonitor) {
                        releaseMonitor()
                    } else if (appInForeground) {
                        ensureMonitorRunning()
                    }
                }
        }
    }

    fun startTest() {
        val s = settingsStore.settings.value
        engine.startTest(s.threadCount, s.testMinutes)
    }

    fun stopTest() {
        engine.stopTest()
    }

    fun onAppForeground() {
        appInForeground = true
        if (settingsStore.settings.value.cpuMonitor) {
            ensureMonitorRunning()
        }
    }

    fun onAppBackground() {
        appInForeground = false
        monitor?.stop()
    }

    private fun ensureMonitorRunning() {
        val targetSize = settingsStore.settings.value.monitorMemoryEntries.coerceIn(50, 200)
        val existing = monitor
        if (existing != null && existing.historySize == targetSize) {
            existing.start()
            return
        }
        releaseMonitor()
        val created = CpuMonitor { settingsStore.settings.value }
        monitor = created
        monitorJob = viewModelScope.launch {
            created.state.collect { _monitorState.value = it }
        }
        created.start()
    }

    private fun releaseMonitor() {
        monitorJob?.cancel()
        monitorJob = null
        monitor?.stop()
        monitor = null
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        settingsStore.update(transform)
    }

    override fun onCleared() {
        releaseMonitor()
        engine.stopTest()
        super.onCleared()
    }
}
