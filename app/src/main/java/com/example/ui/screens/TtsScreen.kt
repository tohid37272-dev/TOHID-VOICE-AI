package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.audio.AudioPlayerState
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFormat
import com.example.domain.model.BackendHealth
import com.example.domain.model.GenerationRecord
import com.example.domain.model.OperationResult
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile
import com.example.ui.components.BackendStatusPill
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.InteractiveWaveformSeekBar
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.StatusDemoAmber
import com.example.ui.viewmodel.TtsUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TtsScreen(
    uiState: TtsUiState,
    settings: AppSettings,
    backendHealth: BackendHealth,
    voices: List<VoiceProfile>,
    playerState: AudioPlayerState,
    onTextChange: (String) -> Unit,
    onSelectLanguage: (SupportedLanguage) -> Unit,
    onSelectVoice: (VoiceProfile) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSelectEmotion: (String?) -> Unit,
    onInstructionsChange: (String) -> Unit,
    onSelectFormat: (AudioFormat) -> Unit,
    onInsertSample: (SupportedLanguage) -> Unit,
    onGenerate: () -> Unit,
    onPlayGenerated: (GenerationRecord) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onExportRecord: (GenerationRecord) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val languageVoices = voices.filter { it.language == uiState.language }
        .ifEmpty { voices }
    val selectedVoice = languageVoices.firstOrNull { it.id == uiState.selectedVoiceId }
        ?: languageVoices.firstOrNull()
    val activeModel = backendHealth.activeModels.firstOrNull {
        it.modelId.equals(uiState.selectedModelId, ignoreCase = true)
    } ?: backendHealth.activeModels.firstOrNull {
        it.supportedLanguages.contains(uiState.language.code)
    }

    val isGenerating = uiState.generationState is OperationResult.Loading

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tts_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Text to Speech",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = if (uiState.language == SupportedLanguage.BENGALI) {
                            "Engine: AI4Bharat IndicF5 (বাংলা)"
                        } else {
                            "Engine: F5-TTS (English)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanPrimary
                    )
                }
                BackendStatusPill(health = backendHealth, onClick = onRefreshStatus)
            }
        }

        if (settings.demoModeEnabled) {
            item { DemoModeBanner(onConfigureServerClick = onOpenSettings) }
        }

        // Language Selector
        item {
            Text(
                text = "Language",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SupportedLanguage.entries.forEach { lang ->
                    val selected = uiState.language == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLanguage(lang) },
                        label = {
                            Text(
                                text = "${lang.displayName} (${lang.nativeName})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = CyanPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("lang_chip_${lang.code}")
                    )
                }
            }
        }

        // Text Script Input
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Script",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (uiState.text.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clickable { onTextChange("") }
                                .padding(6.dp)
                                .testTag("clear_text_button")
                        )
                    }
                    Text(
                        text = "Sample",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanPrimary,
                        modifier = Modifier
                            .clickable { onInsertSample(uiState.language) }
                            .padding(6.dp)
                            .testTag("insert_sample_text_button")
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = uiState.text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        if (uiState.language == SupportedLanguage.BENGALI) {
                            "এখানে বাংলা টেক্সট লিখুন…"
                        } else {
                            "Enter English text to synthesize…"
                        }
                    )
                },
                minLines = 4,
                maxLines = 8,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanPrimary,
                    unfocusedBorderColor = ObsidianOutline,
                    focusedContainerColor = ObsidianSurface,
                    unfocusedContainerColor = ObsidianSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tts_text_input")
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${uiState.text.length} / 1500 chars",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Voice Selector
        item {
            Text(
                text = "Voice Profile",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                languageVoices.forEach { voice ->
                    val isSelected = selectedVoice?.id == voice.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectVoice(voice) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (voice.isCloned) "${voice.name} (Cloned)" else voice.name,
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = CyanPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_chip_${voice.id}")
                    )
                }
            }
        }

        // Model-Aware Controls (only render controls supported by selected model)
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
                    Text(
                        text = "Model Controls (${activeModel?.displayName ?: uiState.selectedModelId})",
                        style = MaterialTheme.typography.titleSmall
                    )

                    if (activeModel?.supportsSpeedControl != false) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Speaking Speed", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "%.2fx".format(uiState.speed),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPrimary
                                )
                            }
                            Slider(
                                value = uiState.speed,
                                onValueChange = onSpeedChange,
                                valueRange = 0.7f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CyanPrimary,
                                    activeTrackColor = CyanPrimary
                                ),
                                modifier = Modifier.testTag("tts_speed_slider")
                            )
                        }
                    }

                    if (activeModel != null && activeModel.supportedEmotions.isNotEmpty()) {
                        Column {
                            Text("Emotion / Style", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeModel.supportedEmotions.forEach { emotion ->
                                    FilterChip(
                                        selected = uiState.selectedEmotion == emotion,
                                        onClick = {
                                            onSelectEmotion(if (uiState.selectedEmotion == emotion) null else emotion)
                                        },
                                        label = { Text(emotion) }
                                    )
                                }
                            }
                        }
                    }

                    if (activeModel?.supportsStyleInstructions == true) {
                        OutlinedTextField(
                            value = uiState.instructions,
                            onValueChange = onInstructionsChange,
                            label = { Text("Speaking Instructions") },
                            placeholder = { Text("e.g., Warm documentary narrator") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Note: ${activeModel?.displayName ?: "Selected model"} controls delivery via reference voice prompt rather than text emotion prompts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Audio Export Format
                    val allowedFormats = activeModel?.supportedFormats ?: listOf("wav")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Format:",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        AudioFormat.entries.forEach { fmt ->
                            val supported = settings.demoModeEnabled && fmt == AudioFormat.WAV ||
                                (!settings.demoModeEnabled && allowedFormats.any { it.equals(fmt.extension, true) })
                            FilterChip(
                                selected = uiState.format == fmt,
                                enabled = supported,
                                onClick = { onSelectFormat(fmt) },
                                label = { Text(fmt.extension.uppercase()) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            }
        }

        // Generate Action Button
        item {
            Button(
                onClick = onGenerate,
                enabled = !isGenerating && uiState.text.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("generate_speech_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = (uiState.generationState as OperationResult.Loading).progressMessage,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (settings.demoModeEnabled) "Generate & Speak Voice" else "Generate AI Speech",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }

        // Generation Result / Error Card
        when (val result = uiState.generationState) {
            is OperationResult.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_error_card")
                    ) {
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            is OperationResult.Success -> {
                val record = result.data
                val isCurrentTrack = playerState.currentTrackId == record.id
                val progress = if (isCurrentTrack && playerState.durationMs > 0) {
                    playerState.currentPositionMs.toFloat() / playerState.durationMs.toFloat()
                } else 0f

                item {
                    Surface(
                        color = ObsidianSurfaceHigh,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(
                            1.dp,
                            if (record.isMock) StatusDemoAmber.copy(alpha = 0.5f) else CyanPrimary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = null,
                                        tint = if (record.isMock) StatusDemoAmber else CyanPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            record.isMock -> "Demo Chime Preview (No TTS Engine)"
                                            record.modelId == "android-device-tts" -> "Device Speech (${record.format.extension.uppercase()}) Ready"
                                            else -> "AI Speech (${record.format.extension.uppercase()}) Ready"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (record.isMock) StatusDemoAmber else CyanPrimary
                                    )
                                }
                                Text(
                                    text = formatDurationMs(record.durationMs),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            InteractiveWaveformSeekBar(
                                peaks = record.waveformPeaks,
                                progressFraction = progress,
                                isPlaying = isCurrentTrack && playerState.isPlaying,
                                isMock = record.isMock,
                                onSeekFraction = onSeekFraction
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onPlayGenerated(record) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("tts_result_play_button")
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentTrack && playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isCurrentTrack && playerState.isPlaying) "Pause" else "Play")
                                }
                                OutlinedButton(
                                    onClick = { onExportRecord(record) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("tts_result_export_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = "Export audio"
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export")
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}
