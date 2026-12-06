// Copyright (C) 2026 Sanggi18
// SPDX-License-Identifier: GPL-3.0-or-later

package com.srcputest.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.srcputest.CpuTestViewModel
import com.srcputest.R
import com.srcputest.monitor.RootCpuReader
import com.srcputest.settings.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ItemPosition { TOP, MIDDLE, BOTTOM, SINGLE }

private fun groupItemShape(
    position: ItemPosition,
    cornerRadius: Dp = 20.dp,
    innerRadius: Dp = 4.dp
): RoundedCornerShape = when (position) {
    ItemPosition.SINGLE -> RoundedCornerShape(cornerRadius)
    ItemPosition.TOP -> RoundedCornerShape(cornerRadius, cornerRadius, innerRadius, innerRadius)
    ItemPosition.MIDDLE -> RoundedCornerShape(innerRadius)
    ItemPosition.BOTTOM -> RoundedCornerShape(innerRadius, innerRadius, cornerRadius, cornerRadius)
}

@Composable
private fun FlatGroupCard(
    shape: RoundedCornerShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: CpuTestViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showThreadsDialog by remember { mutableStateOf(false) }
    var showMinutesDialog by remember { mutableStateOf(false) }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showMemoryDialog by remember { mutableStateOf(false) }

    fun toggleRoot(enabled: Boolean) {
        if (!enabled) {
            viewModel.updateSettings { it.copy(rootEnabled = false) }
            return
        }
        scope.launch {
            val granted = withContext(Dispatchers.IO) { RootCpuReader.requestRootAccess() }
            viewModel.updateSettings { it.copy(rootEnabled = granted) }
            if (!granted) {
                Toast.makeText(context, context.getString(R.string.superuser_denied), Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingSingleCard(
                    title = stringResource(R.string.superuser),
                    subtitle = stringResource(R.string.superuser_subtitle),
                    icon = Icons.Rounded.AdminPanelSettings,
                    highlighted = settings.rootEnabled,
                    onClick = { toggleRoot(!settings.rootEnabled) },
                    trailing = {
                        Switch(
                            checked = settings.rootEnabled,
                            onCheckedChange = ::toggleRoot,
                            modifier = Modifier.scale(0.85f)
                        )
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SelectableGroupRow(
                        position = ItemPosition.TOP,
                        label = stringResource(R.string.follow_system),
                        icon = Icons.Rounded.BrightnessAuto,
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.updateSettings { it.copy(themeMode = ThemeMode.SYSTEM) } }
                    )
                    SelectableGroupRow(
                        position = ItemPosition.MIDDLE,
                        label = stringResource(R.string.light_mode),
                        icon = Icons.Rounded.LightMode,
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.updateSettings { it.copy(themeMode = ThemeMode.LIGHT) } }
                    )
                    SelectableGroupRow(
                        position = ItemPosition.BOTTOM,
                        label = stringResource(R.string.dark_mode),
                        icon = Icons.Rounded.DarkMode,
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { viewModel.updateSettings { it.copy(themeMode = ThemeMode.DARK) } }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    NavigationGroupRow(
                        position = ItemPosition.TOP,
                        title = stringResource(R.string.number_of_threads),
                        icon = Icons.Rounded.Layers,
                        valueText = stringResource(R.string.threads_value, settings.threadCount),
                        onClick = { showThreadsDialog = true }
                    )
                    NavigationGroupRow(
                        position = ItemPosition.BOTTOM,
                        title = stringResource(R.string.auto_end_test),
                        icon = Icons.Rounded.Timer,
                        valueText = stringResource(R.string.minutes_value, settings.testMinutes),
                        onClick = { showMinutesDialog = true }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SwitchGroupRow(
                        position = if (settings.cpuMonitor) ItemPosition.TOP else ItemPosition.SINGLE,
                        title = stringResource(R.string.cpu_monitor),
                        icon = Icons.Rounded.QueryStats,
                        checked = settings.cpuMonitor,
                        onCheckedChange = { checked ->
                            viewModel.updateSettings {
                                if (checked && !it.showFrequency && !it.showTemperature) {
                                    it.copy(cpuMonitor = true, showFrequency = true, showTemperature = true)
                                } else {
                                    it.copy(cpuMonitor = checked)
                                }
                            }
                        }
                    )
                    AnimatedVisibility(visible = settings.cpuMonitor) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            SwitchGroupRow(
                                position = ItemPosition.MIDDLE,
                                title = stringResource(R.string.display_frequency),
                                icon = Icons.Rounded.Speed,
                                checked = settings.showFrequency,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings {
                                        val next = it.copy(showFrequency = checked)
                                        if (!checked && !next.showTemperature) next.copy(cpuMonitor = false)
                                        else next
                                    }
                                }
                            )
                            SwitchGroupRow(
                                position = ItemPosition.BOTTOM,
                                title = stringResource(R.string.display_temperature),
                                icon = Icons.Rounded.Thermostat,
                                checked = settings.showTemperature,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings {
                                        val next = it.copy(showTemperature = checked)
                                        if (!checked && !next.showFrequency) next.copy(cpuMonitor = false)
                                        else next
                                    }
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    NavigationGroupRow(
                        position = ItemPosition.TOP,
                        title = stringResource(R.string.monitor_update_interval),
                        icon = Icons.Rounded.Update,
                        valueText = formatInterval(settings.monitorUpdateMs),
                        onClick = { showIntervalDialog = true }
                    )
                    NavigationGroupRow(
                        position = ItemPosition.BOTTOM,
                        title = stringResource(R.string.monitor_memory),
                        icon = Icons.Rounded.History,
                        valueText = stringResource(R.string.entries_value, settings.monitorMemoryEntries),
                        onClick = { showMemoryDialog = true }
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = stringResource(R.string.footer_copyright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }

    if (showThreadsDialog) {
        NumberInputDialog(
            title = stringResource(R.string.number_of_threads),
            initial = settings.threadCount,
            min = 1,
            max = 100,
            onSave = { value ->
                viewModel.updateSettings { it.copy(threadCount = value) }
                showThreadsDialog = false
            },
            onDismiss = { showThreadsDialog = false }
        )
    }

    if (showMinutesDialog) {
        NumberInputDialog(
            title = stringResource(R.string.auto_end_test),
            initial = settings.testMinutes,
            min = 5,
            max = 480,
            onSave = { value ->
                viewModel.updateSettings { it.copy(testMinutes = value) }
                showMinutesDialog = false
            },
            onDismiss = { showMinutesDialog = false }
        )
    }

    if (showIntervalDialog) {
        OptionChoiceDialog(
            title = stringResource(R.string.monitor_update_interval),
            options = listOf(250, 500, 1000, 2000, 5000, 10000),
            selected = settings.monitorUpdateMs,
            labelOf = ::formatInterval,
            onSelect = { ms ->
                viewModel.updateSettings { it.copy(monitorUpdateMs = ms) }
                showIntervalDialog = false
            },
            onDismiss = { showIntervalDialog = false }
        )
    }

    if (showMemoryDialog) {
        OptionChoiceDialog(
            title = stringResource(R.string.monitor_memory),
            options = listOf(50, 100, 150, 200),
            selected = settings.monitorMemoryEntries,
            labelOf = { "$it entries" },
            onSelect = { entries ->
                viewModel.updateSettings { it.copy(monitorMemoryEntries = entries) }
                showMemoryDialog = false
            },
            onDismiss = { showMemoryDialog = false }
        )
    }
}

@Composable
private fun SettingIconBadge(
    icon: ImageVector,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SelectableGroupRow(
    position: ItemPosition,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer
) {
    FlatGroupCard(
        shape = groupItemShape(position, cornerRadius = cornerRadius),
        containerColor = containerColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                SettingIconBadge(icon = icon, highlighted = selected)
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun SwitchGroupRow(
    position: ItemPosition,
    title: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    FlatGroupCard(
        shape = groupItemShape(position),
        onClick = { if (enabled) onCheckedChange(!checked) },
        enabled = enabled
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIconBadge(icon = icon, highlighted = checked && enabled)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = Modifier.scale(0.85f)
            )
        }
    }
}

@Composable
private fun NavigationGroupRow(
    position: ItemPosition,
    title: String,
    icon: ImageVector,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlatGroupCard(
        shape = groupItemShape(position),
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIconBadge(icon = icon)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingSingleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit
) {
    FlatGroupCard(
        shape = groupItemShape(ItemPosition.SINGLE),
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingIconBadge(icon = icon, highlighted = highlighted)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun NumberInputDialog(
    title: String,
    initial: Int,
    min: Int,
    max: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter { ch -> ch.isDigit() } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("$min – $max") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = (text.toIntOrNull() ?: initial).coerceIn(min, max)
                    onSave(parsed)
                }
            ) {
                Text(stringResource(R.string.save))
            }
        }
    )
}

@Composable
private fun OptionChoiceDialog(
    title: String,
    options: List<Int>,
    selected: Int,
    labelOf: (Int) -> String,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                options.forEachIndexed { index, option ->
                    val pos = when {
                        options.size == 1 -> ItemPosition.SINGLE
                        index == 0 -> ItemPosition.TOP
                        index == options.lastIndex -> ItemPosition.BOTTOM
                        else -> ItemPosition.MIDDLE
                    }
                    val isSelected = option == selected
                    SelectableGroupRow(
                        position = pos,
                        label = labelOf(option),
                        selected = isSelected,
                        onClick = { onSelect(option) },
                        cornerRadius = 16.dp,
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    )
                }
            }
        },
        confirmButton = {}
    )
}

private fun formatInterval(ms: Int): String = if (ms >= 1000) "${ms / 1000} s" else "$ms ms"
