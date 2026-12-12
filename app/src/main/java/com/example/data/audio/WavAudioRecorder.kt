package com.example.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sqrt

data class RecorderState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitude: Float = 0f,
    val recordedFile: File? = null,
    val errorMessage: String? = null
)

/**
 * Records clean 16 kHz Mono 16-bit PCM WAV files directly compatible with
 * AI4Bharat IndicF5 and F5-TTS voice cloning reference inputs.
 */
class WavAudioRecorder {
    private val sampleRate = 16000
    private val maxDurationMs = 20_000L // Ideal F5-TTS / IndicF5 reference clip cap
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private var outputFile: File? = null
    private var pcmAccumulator: ByteArrayOutputStream? = null

    private val _state = MutableStateFlow(RecorderState())
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(targetWavFile: File) {
        if (_state.value.isRecording) return

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            _state.update { it.copy(errorMessage = "Audio recording hardware unavailable on this device.") }
            return
        }

        val bufferSize = (minBuf * 2).coerceAtLeast(4096)
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            _state.update { it.copy(errorMessage = "Could not initialize microphone recorder.") }
            return
        }

        targetWavFile.parentFile?.mkdirs()
        outputFile = targetWavFile
        val acc = ByteArrayOutputStream()
        pcmAccumulator = acc
        audioRecord = recorder

        recorder.startRecording()
        val startTime = System.currentTimeMillis()
        _state.value = RecorderState(isRecording = true, elapsedMs = 0L, amplitude = 0f)

        recordingJob = scope.launch {
            val shortBuf = ShortArray(bufferSize / 2)
            while (isActive && _state.value.isRecording) {
                val readCount = recorder.read(shortBuf, 0, shortBuf.size)
                if (readCount > 0) {
                    var sumSquares = 0.0
                    val bytes = ByteArray(readCount * 2)
                    for (i in 0 until readCount) {
                        val s = shortBuf[i].toInt()
                        sumSquares += (s * s).toDouble()
                        bytes[i * 2] = (s and 0xFF).toByte()
                        bytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                    }
                    acc.write(bytes)
                    val rms = sqrt(sumSquares / readCount).toFloat() / Short.MAX_VALUE.toFloat()
                    val normalizedAmp = (rms * 4.5f).coerceIn(0f, 1f)
                    val elapsed = System.currentTimeMillis() - startTime
                    _state.update { it.copy(elapsedMs = elapsed, amplitude = normalizedAmp) }
                    if (elapsed >= maxDurationMs) {
                        stopRecordingInternal()
                        break
                    }
                }
            }
        }
    }

    fun stopRecording() {
        if (!_state.value.isRecording) return
        scope.launch {
            stopRecordingInternal()
        }
    }

    private suspend fun stopRecordingInternal() {
        _state.update { it.copy(isRecording = false, amplitude = 0f) }
        recordingJob?.cancel()
        recordingJob = null

        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        val pcmBytes = pcmAccumulator?.toByteArray() ?: ByteArray(0)
        pcmAccumulator = null
        val file = outputFile

        if (file != null && pcmBytes.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val header = MockAudioGenerator.buildWavHeader(
                    pcmDataSize = pcmBytes.size,
                    sampleRate = sampleRate,
                    channels = 1,
                    bitsPerSample = 16
                )
                FileOutputStream(file).use { fos ->
                    fos.write(header)
                    fos.write(pcmBytes)
                }
            }
            _state.update { it.copy(recordedFile = file, errorMessage = null) }
        } else {
            _state.update { it.copy(errorMessage = "Recording was empty. Please speak clearly into the mic.") }
        }
    }

    fun clearRecording() {
        _state.value = RecorderState()
    }
}
