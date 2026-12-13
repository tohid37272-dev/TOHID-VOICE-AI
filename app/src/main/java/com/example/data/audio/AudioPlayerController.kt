package com.example.data.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AudioPlayerState(
    val currentTrackId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val filePath: String? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isMock: Boolean = false,
    val waveformPeaks: List<Float> = emptyList(),
    val errorMessage: String? = null
)

class AudioPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    fun playFile(
        trackId: String,
        title: String,
        subtitle: String,
        file: File,
        isMock: Boolean,
        waveformPeaks: List<Float>
    ) {
        if (!file.exists() || file.length() == 0L) {
            _state.update {
                it.copy(errorMessage = "Audio file could not be found on device.")
            }
            return
        }

        // Toggle if already loaded
        if (_state.value.currentTrackId == trackId && mediaPlayer != null) {
            togglePlayPause()
            return
        }

        releasePlayerOnly()

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                java.io.FileInputStream(file).use { fis ->
                    setDataSource(fis.fd)
                }
                prepare()
                val speed = _state.value.playbackSpeed
                if (speed != 1.0f) {
                    playbackParams = PlaybackParams().setSpeed(speed)
                }
                setOnCompletionListener {
                    tickerJob?.cancel()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            currentPositionMs = it.durationMs
                        )
                    }
                }
                setOnErrorListener { _, what, extra ->
                    tickerJob?.cancel()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            errorMessage = "Audio playback error ($what / $extra)."
                        )
                    }
                    true
                }
                start()
            }
            mediaPlayer = player
            _state.update {
                it.copy(
                    currentTrackId = trackId,
                    title = title,
                    subtitle = subtitle,
                    filePath = file.absolutePath,
                    isPlaying = true,
                    currentPositionMs = 0L,
                    durationMs = player.duration.toLong().coerceAtLeast(1L),
                    isMock = isMock,
                    waveformPeaks = waveformPeaks,
                    errorMessage = null
                )
            }
            startTicker()
        }.onFailure { err ->
            releasePlayerOnly()
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Unable to play audio: ${err.localizedMessage ?: "Unsupported format"}"
                )
            }
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        runCatching {
            if (player.isPlaying) {
                player.pause()
                tickerJob?.cancel()
                _state.update {
                    it.copy(
                        isPlaying = false,
                        currentPositionMs = player.currentPosition.toLong()
                    )
                }
            } else {
                if (player.currentPosition >= player.duration - 60) {
                    player.seekTo(0)
                }
                val speed = _state.value.playbackSpeed
                if (speed != 1.0f) {
                    player.playbackParams = PlaybackParams().setSpeed(speed)
                }
                player.start()
                _state.update { it.copy(isPlaying = true, errorMessage = null) }
                startTicker()
            }
        }.onFailure { err ->
            _state.update { it.copy(errorMessage = err.localizedMessage) }
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        runCatching {
            player.seekTo(clamped.toInt())
            _state.update { it.copy(currentPositionMs = clamped) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        val player = mediaPlayer ?: return
        runCatching {
            val wasPlaying = player.isPlaying
            player.playbackParams = PlaybackParams().setSpeed(clamped)
            if (!wasPlaying && player.isPlaying) {
                player.pause()
            }
        }
    }

    fun stop() {
        releasePlayerOnly()
        _state.value = AudioPlayerState(playbackSpeed = _state.value.playbackSpeed)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    _state.update {
                        it.copy(
                            currentPositionMs = player.currentPosition.toLong(),
                            durationMs = player.duration.toLong().coerceAtLeast(1L)
                        )
                    }
                }
                delay(60L)
            }
        }
    }

    private fun releasePlayerOnly() {
        tickerJob?.cancel()
        tickerJob = null
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
