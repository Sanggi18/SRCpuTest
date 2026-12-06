// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class Settings(
    val rootEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val threadCount: Int = 20,
    val testMinutes: Int = 5,
    val cpuMonitor: Boolean = true,
    val showFrequency: Boolean = true,
    val showTemperature: Boolean = true,
    val monitorUpdateMs: Int = 1000,
    val monitorMemoryEntries: Int = 100
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun load(): Settings {
        val mode = try {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
        return Settings(
            rootEnabled = prefs.getBoolean("root_enabled", false),
            themeMode = mode,
            threadCount = prefs.getInt("thread_count", 20).coerceIn(1, 100),
            testMinutes = prefs.getInt("test_minutes", 5).coerceIn(5, 480),
            cpuMonitor = prefs.getBoolean("cpu_monitor", true),
            showFrequency = prefs.getBoolean("show_frequency", true),
            showTemperature = prefs.getBoolean("show_temperature", true),
            monitorUpdateMs = prefs.getInt("monitor_update_ms", 1000),
            monitorMemoryEntries = prefs.getInt("monitor_memory_entries", 100).coerceIn(50, 200)
        )
    }

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean("root_enabled", next.rootEnabled)
            .putString("theme_mode", next.themeMode.name)
            .putInt("thread_count", next.threadCount)
            .putInt("test_minutes", next.testMinutes)
            .putBoolean("cpu_monitor", next.cpuMonitor)
            .putBoolean("show_frequency", next.showFrequency)
            .putBoolean("show_temperature", next.showTemperature)
            .putInt("monitor_update_ms", next.monitorUpdateMs)
            .putInt("monitor_memory_entries", next.monitorMemoryEntries)
            .apply()
        _settings.value = next
    }
}
