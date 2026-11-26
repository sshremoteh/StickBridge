package com.stickbridge.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.domain.model.ConversionQuality
import com.stickbridge.domain.model.ThemeMode
import com.stickbridge.presentation.viewmodel.SettingsViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cacheSize by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    var tokenInput by remember(settings.telegramBotToken) { mutableStateOf(settings.telegramBotToken) }
    var publisherInput by remember(settings.defaultPublisher) { mutableStateOf(settings.defaultPublisher) }
    var showLicenses by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Telegram Integration", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "StickBridge connects directly to api.telegram.org without any backend. " +
                                "Create a free bot in @BotFather (/newbot) and paste its token here (stored locally only).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = {
                                tokenInput = it
                                viewModel.setBotToken(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Bot Token") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Theme", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }

                        Text("Language", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "System", "en" to "English", "ru" to "Русский").forEach { (code, label) ->
                                FilterChip(
                                    selected = settings.language == code,
                                    onClick = { viewModel.setLanguage(code) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Conversion & Packs", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = publisherInput,
                            onValueChange = {
                                publisherInput = it
                                viewModel.setDefaultPublisher(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Default Publisher") },
                            singleLine = true
                        )

                        Text("Conversion Quality", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConversionQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = settings.conversionQuality == q,
                                    onClick = { viewModel.setConversionQuality(q) },
                                    label = { Text(q.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }

                        Text("Parallel Operations: ${settings.maxParallelOperations}", style = MaterialTheme.typography.bodyLarge)
                        Slider(
                            value = settings.maxParallelOperations.toFloat(),
                            onValueChange = { viewModel.setMaxParallel(it.roundToInt()) },
                            valueRange = 1f..6f,
                            steps = 4
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Keep original Telegram files", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.keepOriginalFiles,
                                onCheckedChange = viewModel::setKeepOriginals
                            )
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Storage & About", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = viewModel::clearCache,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear Cache (${cacheSize / 1024} KB)")
                            }
                            OutlinedButton(
                                onClick = viewModel::clearHistory,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear History")
                            }
                        }
                        Text(
                            "StickBridge v1.0.0 — 100% on-device sticker converter",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Open-Source Licenses",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { showLicenses = true }
                        )
                    }
                }
            }
        }
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Open-Source Licenses") },
            text = {
                Text(
                    "• libwebp (BSD-3-Clause)\n" +
                        "• rlottie (MIT / Samsung)\n" +
                        "• libvpx (BSD-3-Clause)\n" +
                        "• zlib (zlib License)\n" +
                        "• Jetpack Compose, Room, Hilt, WorkManager (Apache-2.0)\n" +
                        "• Ktor & Kotlinx Serialization (Apache-2.0)\n" +
                        "• Coil (Apache-2.0)"
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("Close") }
            }
        )
    }
}
