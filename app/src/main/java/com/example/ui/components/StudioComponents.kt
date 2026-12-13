package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.audio.AudioPlayerState
import com.example.domain.model.BackendConnectionState
import com.example.domain.model.BackendHealth
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.CyanPrimaryMuted
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.StatusDemoAmber
import com.example.ui.theme.StatusDemoContainer
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusOfflineRed
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineContainer

@Composable
fun BackendStatusPill(
    health: BackendHealth,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon, label) = when (health.state) {
        BackendConnectionState.ONLINE -> Quad(
            StatusOnlineContainer,
            StatusOnline,
            Icons.Filled.CloudDone,
            "ONLINE • ${(health.deviceType ?: "GPU").uppercase()}"
        )
        BackendConnectionState.DEMO_MODE -> Quad(
            StatusDemoContainer,
            StatusDemoAmber,
            Icons.Filled.Science,
            "DEMO MODE"
        )
        BackendConnectionState.CHECKING -> Quad(
            ObsidianSurfaceHigh,
            CyanPrimary,
            Icons.Filled.Sync,
            "CHECKING…"
        )
        BackendConnectionState.OFFLINE -> Quad(
            StatusErrorContainer,
            StatusOfflineRed,
            Icons.Filled.CloudOff,
            "OFFLINE"
        )
    }

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("backend_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun DemoModeBanner(
    onConfigureServerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StatusDemoContainer.copy(alpha = 0.85f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, StatusDemoAmber.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onConfigureServerClick)
            .testTag("demo_mode_banner")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Science,
                contentDescription = "Offline Demo Mode",
                tint = StatusDemoAmber,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Offline Device Mode Active",
                    style = MaterialTheme.typography.labelLarge,
                    color = StatusDemoAmber
                )
                Text(
                    text = "Uses your phone's built-in Bengali/English TTS voice (or chime fallback). Tap to connect your IndicF5 / F5-TTS GPU server for neural AI & voice cloning.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun InteractiveWaveformSeekBar(
    peaks: List<Float>,
    progressFraction: Float,
    isPlaying: Boolean,
    isMock: Boolean,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safePeaks = if (peaks.isEmpty()) List(40) { 0.35f } else peaks
    val clampedProgress = progressFraction.coerceIn(0f, 1f)
    val activeColor by animateColorAsState(
        targetValue = if (isMock) StatusDemoAmber else CyanPrimary,
        label = "waveActiveColor"
    )
    val inactiveColor = ObsidianOutline.copy(alpha = 0.8f)

    val pulseTransition = rememberInfiniteTransition(label = "wavePulse")
    val pulseOffset by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseVal"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .pointerInput(safePeaks) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekFraction(fraction)
                }
            }
            .testTag("waveform_seekbar")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val count = safePeaks.size
            val totalWidth = size.width
            val totalHeight = size.height
            val slotWidth = totalWidth / count.toFloat()
            val barWidth = (slotWidth * 0.58f).coerceAtLeast(3.dp.toPx())
            val centerY = totalHeight / 2f

            for (i in 0 until count) {
                val barFraction = (i + 0.5f) / count.toFloat()
                val isPlayed = barFraction <= clampedProgress
                val rawPeak = safePeaks[i].coerceIn(0.1f, 1f)
                val animatedPeak = if (isPlaying && isPlayed) (rawPeak * pulseOffset).coerceAtMost(1f) else rawPeak
                val barHeight = (totalHeight * 0.85f * animatedPeak).coerceAtLeast(6.dp.toPx())
                val x = i * slotWidth + (slotWidth - barWidth) / 2f
                val y = centerY - barHeight / 2f

                drawRoundRect(
                    color = if (isPlayed) activeColor else inactiveColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

@Composable
fun AnimatedMicWaveform(
    amplitude: Float,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "micWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "micPhase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        val barCount = 32
        val slotWidth = size.width / barCount
        val barWidth = (slotWidth * 0.55f).coerceAtLeast(3.dp.toPx())
        val midY = size.height / 2f
        val effectiveAmp = if (isRecording) amplitude.coerceIn(0.12f, 1f) else 0.08f

        for (i in 0 until barCount) {
            val wave = kotlin.math.abs(kotlin.math.sin(phase + i * 0.45f))
            val h = (size.height * 0.88f * effectiveAmp * (0.35f + 0.65f * wave)).coerceAtLeast(5.dp.toPx())
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(CyanPrimary, CyanPrimaryMuted)
                ),
                topLeft = Offset(x, midY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    playerState: AudioPlayerState,
    onTogglePlay: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (playerState.currentTrackId == null) return

    val progress = if (playerState.durationMs > 0) {
        (playerState.currentPositionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (playerState.isMock) StatusDemoAmber.copy(alpha = 0.45f)
            else CyanPrimary.copy(alpha = 0.35f)
        ),
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable(onClick = onOpenPlayer)
            .testTag("mini_player_bar")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (playerState.isMock) StatusDemoContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Audio track",
                        tint = if (playerState.isMock) StatusDemoAmber else CyanPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = playerState.title.ifBlank { "Untitled Audio" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (playerState.isMock) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "DEMO",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusDemoAmber
                            )
                        }
                    }
                    Text(
                        text = "${formatDurationMs(playerState.currentPositionMs)} / ${formatDurationMs(playerState.durationMs)} • ${playerState.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_toggle")
                ) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = CyanPrimary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(ObsidianOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(if (playerState.isMock) StatusDemoAmber else CyanPrimary)
                )
            }
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
