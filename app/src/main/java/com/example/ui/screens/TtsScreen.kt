package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealSecondary
import com.example.ui.viewmodel.TtsUiState

private data class QuickScriptPreset(
    val label: String,
    val script: String
)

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
    onApplySampleText: (String) -> Unit,
    onGenerate: () -> Unit,
    onPlayGenerated: (GenerationRecord) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onExportRecord: (GenerationRecord) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val languageVoices = remember(voices, uiState.language) {
        voices.filter { it.language == uiState.language }.ifEmpty { voices }
    }
    val selectedVoice = languageVoices.firstOrNull { it.id == uiState.selectedVoiceId }
        ?: languageVoices.firstOrNull()
    val activeModel = backendHealth.activeModels.firstOrNull {
        it.modelId.equals(uiState.selectedModelId, ignoreCase = true)
    } ?: backendHealth.activeModels.firstOrNull {
        it.supportedLanguages.contains(uiState.language.code)
    }

    val quickPresets = remember(uiState.language) {
        if (uiState.language == SupportedLanguage.BENGALI) {
            listOf(
                QuickScriptPreset(
                    label = "সালাম",
                    script = "আসসালামু আলাইকুম ওয়া রাহমাতুল্লাহ। তোহিদ ভয়েস এআই স্টুডিওতে আপনাকে স্বাগতম।"
                ),
                QuickScriptPreset(
                    label = "বিসমিল্লাহ",
                    script = "বিসমিল্লাহির রাহমানির রাহিম। ধৈর্য ও কৃতজ্ঞতা মানুষের জীবনকে সুন্দর ও প্রশান্তিময় করে তোলে।"
                ),
                QuickScriptPreset(
                    label = "দোয়া ও শুভেচ্ছা",
                    script = "আল্লাহ তাআলা আমাদের সকল ভালো কাজ সহজ করে দিন এবং সবার জীবনে বরকত দান করুন। আমিন।"
                ),
                QuickScriptPreset(
                    label = "সংবাদ পাঠ",
                    script = "আসসালামু আলাইকুম, আজকের বিশেষ বুলেটিনে আপনাদের স্বাগতম। এখন শুনছেন বাংলা কৃত্রিম কণ্ঠস্বর।"
                )
            )
        } else {
            listOf(
                QuickScriptPreset(
                    label = "Assalamu Alaikum",
                    script = "Assalamu Alaikum! Peace and blessings be upon you. Welcome to Tohid Voice AI Studio."
                ),
                QuickScriptPreset(
                    label = "Bismillah",
                    script = "Bismillahir Rahmanir Rahim. Today we are crafting calm, expressive speech in English."
                ),
                QuickScriptPreset(
                    label = "Reminder",
                    script = "Patience, kindness, and gratitude bring lasting peace to every heart."
                ),
                QuickScriptPreset(
                    label = "Podcast Intro",
                    script = "Welcome back to today's episode, narrated cleanly with open-source voice synthesis."
                )
            )
        }
    }

    val loadingState = uiState.generationState as? OperationResult.Loading
    val isGenerating = loadingState != null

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Text to Speech",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = if (uiState.language == SupportedLanguage.BENGALI) {
                            "Engine: AI4Bharat IndicF5 (বাংলা) • ${languageVoices.size} voices"
                        } else {
                            "Engine: F5-TTS (English) • ${languageVoices.size} voices"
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

        // Voice Carousel Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Voice Profile (${languageVoices.size})",
                    style = MaterialTheme.typography.titleSmall
                )
                selectedVoice?.let {
                    Text(
                        text = "${it.name} • ${it.gender}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPrimary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(languageVoices, key = { it.id }) { voice ->
                    val isSelected = selectedVoice?.id == voice.id
                    VoiceCarouselCard(
                        voice = voice,
                        isSelected = isSelected,
                        onClick = { onSelectVoice(voice) }
                    )
                }
            }
        }

        // Text Script Input + Quick Islamic / Daily Presets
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
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(quickPresets, key = { it.label }) { preset ->
                    SuggestionChip(
                        onClick = { onApplySampleText(preset.script) },
                        label = {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = ObsidianSurfaceHigh,
                            labelColor = CyanPrimary
                        ),
                        border = BorderStroke(1.dp, ObsidianOutline),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        if (uiState.language == SupportedLanguage.BENGALI) {
                            "আসসালামু আলাইকুম — এখানে বাংলা টেক্সট লিখুন…"
                        } else {
                            "Assalamu Alaikum — enter English text to synthesize…"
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

        // Model-Aware Controls (only render controls supported by selected model)
        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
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
                            placeholder = { Text("e.g., Calm documentary narrator") },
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
                if (loadingState != null) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = loadingState.progressMessage,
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

        // Generation Result / Error Card with smooth reveal
        item {
            AnimatedVisibility(
                visible = uiState.generationState is OperationResult.Error || uiState.generationState is OperationResult.Success,
                enter = fadeIn() + expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                when (val result = uiState.generationState) {
                    is OperationResult.Error -> {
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
                    is OperationResult.Success -> {
                        val record = result.data
                        val isCurrentTrack = playerState.currentTrackId == record.id
                        val progress = if (isCurrentTrack && playerState.durationMs > 0) {
                            playerState.currentPositionMs.toFloat() / playerState.durationMs.toFloat()
                        } else 0f

                        Surface(
                            color = ObsidianSurfaceHigh,
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(
                                1.dp,
                                if (record.isMock) StatusDemoAmber.copy(alpha = 0.5f) else CyanPrimary.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize()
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
                    else -> Unit
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun VoiceCarouselCard(
    voice: VoiceProfile,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) CyanContainer else ObsidianSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "voice_card_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) CyanPrimary else ObsidianOutline,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "voice_card_border"
    )

    Surface(
        onClick = onClick,
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(168.dp)
            .minimumInteractiveComponentSize()
            .testTag("voice_chip_${voice.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (voice.isCloned) TealContainer
                            else if (isSelected) CyanPrimary.copy(alpha = 0.22f)
                            else ObsidianSurfaceHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        tint = if (voice.isCloned) TealSecondary else CyanPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Selected voice",
                        tint = CyanPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Surface(
                        color = ObsidianSurfaceHigh,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = voice.gender,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column {
                Text(
                    text = if (voice.isCloned) "${voice.name} (Cloned)" else voice.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) CyanPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = voice.style,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
