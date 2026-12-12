package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.audio.AudioPlayerState
import com.example.domain.model.GenerationRecord
import com.example.ui.components.InteractiveWaveformSeekBar
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StatusDemoAmber
import com.example.ui.theme.StatusDemoContainer

@Composable
fun AudioPlayerScreen(
    record: GenerationRecord?,
    playerState: AudioPlayerState,
    onBack: () -> Unit,
    onPlayRecord: (GenerationRecord) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onExport: (GenerationRecord) -> Unit,
    onShare: (GenerationRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(record?.id) {
        if (record != null && playerState.currentTrackId != record.id) {
            onPlayRecord(record)
        }
    }

    val duration = playerState.durationMs.takeIf { it > 0L } ?: (record?.durationMs ?: 1L)
    val position = playerState.currentPositionMs.coerceIn(0L, duration)
    val progress = (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val peaks = playerState.waveformPeaks.ifEmpty { record?.waveformPeaks ?: emptyList() }
    val isMock = record?.isMock ?: playerState.isMock

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("audio_player_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Studio Audio Player",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            if (isMock) {
                Surface(
                    color = StatusDemoContainer,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, StatusDemoAmber.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "DEMO AUDIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusDemoAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Track Artwork / Acoustic Ring
        Surface(
            color = ObsidianSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, if (isMock) StatusDemoAmber.copy(alpha = 0.4f) else CyanPrimary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(if (isMock) StatusDemoContainer else CyanContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = if (isMock) StatusDemoAmber else CyanPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = record?.title ?: playerState.title.ifBlank { "No Track Loaded" },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = record?.let {
                        "${it.voiceName} • ${it.language.displayName} • ${it.modelId.uppercase()} • ${it.format.extension.uppercase()}"
                    } ?: playerState.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (isMock) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Offline Demo Mode preview chime — not real AI speech.",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusDemoAmber,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Interactive Waveform Seekbar + Timecodes
        Surface(
            color = ObsidianSurface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, ObsidianOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                InteractiveWaveformSeekBar(
                    peaks = peaks,
                    progressFraction = progress,
                    isPlaying = playerState.isPlaying,
                    isMock = isMock,
                    onSeekFraction = { frac ->
                        onSeekToMs((duration * frac).toLong())
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(position),
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPrimary
                    )
                    Text(
                        text = formatDurationMs(duration),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onSeekToMs((position - 5000L).coerceAtLeast(0L)) },
                modifier = Modifier
                    .size(56.dp)
                    .testTag("player_rewind_button")
            ) {
                Icon(Icons.Filled.Replay5, contentDescription = "Rewind 5 seconds", modifier = Modifier.size(30.dp))
            }

            Spacer(Modifier.width(20.dp))

            Surface(
                onClick = {
                    if (playerState.currentTrackId == null && record != null) {
                        onPlayRecord(record)
                    } else {
                        onTogglePlayPause()
                    }
                },
                color = CyanPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .size(72.dp)
                    .testTag("player_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(Modifier.width(20.dp))

            IconButton(
                onClick = { onSeekToMs((position + 10000L).coerceAtMost(duration)) },
                modifier = Modifier
                    .size(56.dp)
                    .testTag("player_forward_button")
            ) {
                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", modifier = Modifier.size(30.dp))
            }
        }

        // Playback Speed Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                FilterChip(
                    selected = kotlin.math.abs(playerState.playbackSpeed - spd) < 0.05f,
                    onClick = { onSpeedChange(spd) },
                    label = { Text("${spd}x") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = CyanPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        // Script Text & Export Actions
        if (record != null) {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Transcript", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = record.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onExport(record) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("player_export_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Save ${record.format.extension.uppercase()}")
                }
                OutlinedButton(
                    onClick = { onShare(record) },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("player_share_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}
