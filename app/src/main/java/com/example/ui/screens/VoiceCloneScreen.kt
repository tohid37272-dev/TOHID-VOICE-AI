package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.audio.RecorderState
import com.example.domain.model.AppSettings
import com.example.domain.model.OperationResult
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile
import com.example.ui.components.AnimatedMicWaveform
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusOfflineRed
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineContainer
import com.example.ui.viewmodel.VoiceCloneUiState

@Composable
fun VoiceCloneScreen(
    uiState: VoiceCloneUiState,
    recorderState: RecorderState,
    settings: AppSettings,
    onVoiceNameChange: (String) -> Unit,
    onSelectLanguage: (SupportedLanguage) -> Unit,
    onGenderChange: (String) -> Unit,
    onTranscriptChange: (String) -> Unit,
    onConsentChange: (Boolean) -> Unit,
    onStartRecord: () -> Unit,
    onStopRecord: () -> Unit,
    onImportAudioUri: (Uri, String) -> Unit,
    onClearFile: () -> Unit,
    onPreviewFile: (java.io.File) -> Unit,
    onSubmitClone: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var micPermissionDenied by remember { mutableStateOf(false) }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            onStartRecord()
        } else {
            micPermissionDenied = true
        }
    }

    // Zero-permission Storage Access Framework picker for audio files
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "reference_audio.wav"
            onImportAudioUri(uri, name)
        }
    }

    val isSubmitting = uiState.cloneState is OperationResult.Loading

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("voice_clone_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Voice Cloning Studio",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Zero-shot voice profile creation via IndicF5 & F5-TTS backend",
                style = MaterialTheme.typography.bodySmall,
                color = CyanPrimary
            )
        }

        // Studio Mic Hero Visual
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_voice_clone_studio),
                    contentDescription = "Studio microphone with acoustic rings",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(ObsidianVoid.copy(alpha = 0.85f), ObsidianVoid.copy(alpha = 0.25f))
                            )
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(modifier = Modifier.fillMaxWidth(0.68f)) {
                        Text(
                            text = "5–15s Clean Sample",
                            style = MaterialTheme.typography.titleMedium,
                            color = CyanPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Record in a quiet room or import WAV/MP3. Exact spoken transcript is required.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        if (settings.demoModeEnabled) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Backend Required for Cloning",
                            style = MaterialTheme.typography.titleSmall,
                            color = CyanPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "You can test mic recording right now, but uploading & creating a cloned voice profile requires connecting a live IndicF5/F5-TTS FastAPI server in Settings. Demo Mode will never fabricate cloned voices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenSettings) {
                            Text("Configure FastAPI Server")
                        }
                    }
                }
            }
        }

        // Capture / Upload Audio Card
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
                        text = "1. Reference Audio (16kHz WAV / MP3)",
                        style = MaterialTheme.typography.titleSmall
                    )

                    AnimatedMicWaveform(
                        amplitude = recorderState.amplitude,
                        isRecording = recorderState.isRecording
                    )

                    if (recorderState.isRecording) {
                        Text(
                            text = "Recording… ${formatDurationMs(recorderState.elapsedMs)} / 0:20",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusOfflineRed
                        )
                    } else if (uiState.selectedFileLabel != null) {
                        Surface(
                            color = StatusOnlineContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AudioFile,
                                    contentDescription = null,
                                    tint = StatusOnline
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiState.selectedFileLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusOnline,
                                    modifier = Modifier.weight(1f)
                                )
                                val refFile = uiState.selectedReferenceFile
                                if (refFile != null) {
                                    IconButton(
                                        onClick = { onPreviewFile(refFile) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Play reference audio",
                                            tint = StatusOnline
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onClearFile,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Clear reference audio",
                                        tint = StatusOnline
                                    )
                                }
                            }
                        }
                    }

                    if (micPermissionDenied) {
                        Text(
                            text = "Microphone permission was denied. You can still upload an existing audio file using Pick Audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (recorderState.isRecording) {
                                    onStopRecord()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onStartRecord()
                                    else recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (recorderState.isRecording) StatusOfflineRed else CyanPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("clone_record_button")
                        ) {
                            Icon(
                                imageVector = if (recorderState.isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (recorderState.isRecording) "Stop" else "Record Mic")
                        }

                        OutlinedButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            enabled = !recorderState.isRecording,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("clone_upload_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Audio")
                        }
                    }
                }
            }
        }

        // Voice Metadata & Transcript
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
                    Text("2. Voice Profile Details", style = MaterialTheme.typography.titleSmall)

                    OutlinedTextField(
                        value = uiState.voiceName,
                        onValueChange = onVoiceNameChange,
                        label = { Text("Voice Name") },
                        placeholder = { Text("e.g., Tohid Studio Voice") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clone_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SupportedLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = uiState.language == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text("${lang.displayName} (${lang.nativeName})") },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Male", "Female", "Neutral").forEach { g ->
                            FilterChip(
                                selected = uiState.gender == g,
                                onClick = { onGenderChange(g) },
                                label = { Text(g) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.referenceTranscript,
                        onValueChange = onTranscriptChange,
                        label = { Text("Spoken Reference Transcript (Required)") },
                        placeholder = {
                            Text(
                                if (uiState.language == SupportedLanguage.BENGALI) {
                                    "ক্লিপে যা বলেছেন তা এখানে লিখুন…"
                                } else {
                                    "Type exact words spoken in the reference audio…"
                                }
                            )
                        },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clone_transcript_input")
                    )
                }
            }
        }

        // Ethical Consent Confirmation
        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(
                        checked = uiState.consentConfirmed,
                        onCheckedChange = onConsentChange,
                        colors = CheckboxDefaults.colors(checkedColor = CyanPrimary),
                        modifier = Modifier.testTag("clone_consent_checkbox")
                    )
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = CyanPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Voice Ownership & Consent",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "I confirm this sample is my own voice or I have explicit permission from the speaker. I can delete this sample and profile anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Submit Button
        item {
            Button(
                onClick = onSubmitClone,
                enabled = !isSubmitting && uiState.consentConfirmed && uiState.selectedReferenceFile != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("clone_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Uploading & Registering Voice…")
                } else {
                    Text("Create Voice Profile on Server")
                }
            }
        }

        when (val result = uiState.cloneState) {
            is OperationResult.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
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
                val created: VoiceProfile = result.data
                item {
                    Surface(
                        color = StatusOnlineContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusOnline)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Server confirmed voice profile '${created.name}' (${created.id}). Available in Voice Library!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusOnline
                            )
                        }
                    }
                }
            }
            else -> Unit
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
