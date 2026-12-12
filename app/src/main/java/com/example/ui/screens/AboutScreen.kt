package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("about_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("About TOHID VOICE AI", style = MaterialTheme.typography.headlineMedium)
            }
        }

        item {
            Surface(
                color = ObsidianSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_launcher_icon_clean),
                        contentDescription = "TOHID VOICE AI icon",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("TOHID VOICE AI", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Version 1.0 • Open-Source Neural Voice Client",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanPrimary
                        )
                        Text(
                            text = "Bengali (বাংলা) & English Studio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            InfoCard(
                title = "Architecture & Hardware Honesty",
                body = "Neural flow-matching models like IndicF5 and F5-TTS require significant GPU/RAM compute and cannot run at real-time quality natively on an ordinary Android phone. TOHID VOICE AI pairs a lightweight native Android client with a pluggable Python FastAPI inference server over HTTPS, plus an offline synthetic Demo Mode for UI testing."
            )
        }

        item {
            InfoCard(
                title = "Bengali Engine: AI4Bharat IndicF5",
                body = "• Repository: ai4bharat/IndicF5 (GitHub & Hugging Face)\n" +
                    "• License: MIT License (gated Hugging Face model card requires accepting terms + HF login)\n" +
                    "• Supported Languages: Bengali + 10 other Indian languages\n" +
                    "• Capabilities: Zero-shot multi-speaker synthesis conditioned on reference audio & transcript"
            )
        }

        item {
            InfoCard(
                title = "English Engine: SWivid F5-TTS",
                body = "• Repository: SWivid/F5-TTS (GitHub & Hugging Face)\n" +
                    "• Code License: MIT License\n" +
                    "• Pretrained Weights License: CC-BY-NC-4.0 (Non-Commercial ONLY because of Emilia training data)\n" +
                    "• Commercial Note: For commercial deployments, train from scratch using the MIT codebase on permissive audio or swap in an Apache 2.0 adapter such as Kokoro."
            )
        }

        item {
            InfoCard(
                title = "Privacy & Ethical Voice Cloning",
                body = "Only clone voices you own or have explicit speaker consent for. Reference recordings are transmitted solely to your configured HTTPS FastAPI server when you submit a clone request, and can be deleted anytime from the Voice Library or Settings."
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(
        color = ObsidianSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = CyanPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
