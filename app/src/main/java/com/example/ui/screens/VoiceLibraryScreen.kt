package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.audio.AudioPlayerState
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealSecondary

@Composable
fun VoiceLibraryScreen(
    voices: List<VoiceProfile>,
    playerState: AudioPlayerState,
    onPlaySample: (VoiceProfile) -> Unit,
    onUseVoice: (VoiceProfile) -> Unit,
    onDeleteVoice: (VoiceProfile) -> Unit,
    onOpenClone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filterLang by remember { mutableStateOf<SupportedLanguage?>(null) }
    var onlyPersonal by remember { mutableStateOf(false) }

    val filtered = voices.filter { voice ->
        val matchesLang = filterLang == null || voice.language == filterLang
        val matchesPersonal = !onlyPersonal || voice.isCloned
        matchesLang && matchesPersonal
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("voice_library_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Voice Library",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Studio presets & personal cloned voices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenClone,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_clone_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clone")
                }
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterLang == null && !onlyPersonal,
                    onClick = {
                        filterLang = null
                        onlyPersonal = false
                    },
                    label = { Text("All (${voices.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = CyanPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = filterLang == SupportedLanguage.BENGALI,
                    onClick = { filterLang = if (filterLang == SupportedLanguage.BENGALI) null else SupportedLanguage.BENGALI },
                    label = { Text("বাংলা") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = CyanPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = filterLang == SupportedLanguage.ENGLISH,
                    onClick = { filterLang = if (filterLang == SupportedLanguage.ENGLISH) null else SupportedLanguage.ENGLISH },
                    label = { Text("English") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = CyanPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                FilterChip(
                    selected = onlyPersonal,
                    onClick = { onlyPersonal = !onlyPersonal },
                    label = { Text("Mine") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = CyanPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    color = ObsidianSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = CyanPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No voices match this filter", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Switch language filters or create a personal cloned voice profile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { voice ->
                val isPlayingSample = playerState.currentTrackId == "sample_${voice.id}" && playerState.isPlaying

                Surface(
                    color = ObsidianSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        if (voice.isCloned) TealSecondary.copy(alpha = 0.45f) else ObsidianOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_card_${voice.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (voice.isCloned) TealContainer else CyanContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = if (voice.isCloned) TealSecondary else CyanPrimary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = voice.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (voice.isCloned) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            color = TealContainer,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "CLONED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TealSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${voice.language.displayName} (${voice.language.nativeName}) • ${voice.gender} • ${voice.style}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (voice.isCloned) {
                                IconButton(
                                    onClick = { onDeleteVoice(voice) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_voice_${voice.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete cloned voice",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPlaySample(voice) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("sample_voice_${voice.id}")
                            ) {
                                Icon(
                                    imageVector = if (isPlayingSample) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPlayingSample) "Pause Sample" else "Sample")
                            }
                            Button(
                                onClick = { onUseVoice(voice) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("use_voice_${voice.id}")
                            ) {
                                Text("Use Voice")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}
