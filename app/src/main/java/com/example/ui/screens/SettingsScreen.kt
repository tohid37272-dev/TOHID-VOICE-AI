package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFormat
import com.example.domain.model.BackendHealth
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.ThemeMode
import com.example.ui.components.BackendStatusPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface

@Composable
fun SettingsScreen(
    settings: AppSettings,
    backendHealth: BackendHealth,
    storageUsedBytes: Long,
    onBack: () -> Unit,
    onSaveServerConfig: (String, String?, (Result<Unit>) -> Unit) -> Unit,
    onClearApiToken: () -> Unit,
    onDemoModeToggle: (Boolean) -> Unit,
    onLanguageSelect: (SupportedLanguage) -> Unit,
    onThemeSelect: (ThemeMode) -> Unit,
    onFormatSelect: (AudioFormat) -> Unit,
    onAutoSaveToggle: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit,
    onClearHistory: () -> Unit,
    onDeleteClonedVoices: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var serverUrlInput by remember(settings.serverUrl) { mutableStateOf(settings.serverUrl) }
    var apiTokenInput by remember { mutableStateOf("") }
    var serverSaveMsg by remember { mutableStateOf<String?>(null) }
    var serverSaveIsError by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                BackendStatusPill(health = backendHealth, onClick = onRefreshStatus)
            }
        }

        // Backend Mode & Connection
        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Inference Server & Mode", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Demo Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Uses local synthetic chime audio so you can test the UI without a GPU server.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.demoModeEnabled,
                            onCheckedChange = onDemoModeToggle,
                            colors = SwitchDefaults.colors(checkedThumbColor = CyanPrimary),
                            modifier = Modifier.testTag("settings_demo_switch")
                        )
                    }

                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = { serverUrlInput = it },
                        label = { Text("FastAPI Server URL (HTTPS)") },
                        placeholder = { Text("https://tts.yourdomain.com or http://10.0.2.2:8000") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_server_url_input")
                    )

                    OutlinedTextField(
                        value = apiTokenInput,
                        onValueChange = { apiTokenInput = it },
                        label = {
                            Text(
                                if (settings.hasApiToken) "Bearer API Token (Encrypted & Saved — enter new to replace)"
                                else "Optional Bearer API Token"
                            )
                        },
                        placeholder = { Text("Stored encrypted via Android Keystore") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_api_token_input")
                    )

                    if (serverSaveMsg != null) {
                        Text(
                            text = serverSaveMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (serverSaveIsError) MaterialTheme.colorScheme.error else CyanPrimary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val tokenArg = if (apiTokenInput.isBlank()) null else apiTokenInput
                                onSaveServerConfig(serverUrlInput, tokenArg) { result ->
                                    result.onSuccess {
                                        apiTokenInput = ""
                                        serverSaveIsError = false
                                        serverSaveMsg = "Server configuration saved securely."
                                    }.onFailure { err ->
                                        serverSaveIsError = true
                                        serverSaveMsg = err.localizedMessage ?: "Invalid URL."
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("settings_save_server_button")
                        ) {
                            Text("Save & Test")
                        }
                        if (settings.hasApiToken) {
                            OutlinedButton(
                                onClick = onClearApiToken,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Clear Token")
                            }
                        }
                    }
                }
            }
        }

        // Language, Format & Theme
        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Preferences", style = MaterialTheme.typography.titleMedium)

                    Text("Default Language", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SupportedLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.preferredLanguage == lang,
                                onClick = { onLanguageSelect(lang) },
                                label = { Text("${lang.displayName} (${lang.nativeName})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = CyanPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeSelect(mode) },
                                label = { Text(mode.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = CyanPrimary
                                )
                            )
                        }
                    }

                    Text("Default Export Format", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = settings.defaultFormat == fmt,
                                onClick = { onFormatSelect(fmt) },
                                label = { Text(fmt.extension.uppercase()) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = CyanPrimary
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-save generations to History", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.autoSaveHistory,
                            onCheckedChange = onAutoSaveToggle
                        )
                    }
                }
            }
        }

        // Model Status Card
        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Model Status & Licenses", style = MaterialTheme.typography.titleMedium)
                    backendHealth.activeModels.forEach { model ->
                        Column {
                            Text(
                                text = "${model.displayName} — ${if (model.isAvailableOnServer) "Available" else "Standby"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (model.isAvailableOnServer) CyanPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${model.licenseName} • ${model.licenseNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Privacy & Storage
        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Privacy & Storage", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Local audio storage used: ${"%.2f".format(storageUsedBytes / (1024f * 1024f))} MB. " +
                            "Remote inference uses HTTPS and your optional Bearer token encrypted in Android Keystore. " +
                            "No personal voice recordings are sent unless you explicitly upload them with consent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onClearHistory,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Clear History")
                        }
                        OutlinedButton(
                            onClick = onDeleteClonedVoices,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Delete Voice Refs")
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenAbout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("About TOHID VOICE AI & Model Licenses")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
