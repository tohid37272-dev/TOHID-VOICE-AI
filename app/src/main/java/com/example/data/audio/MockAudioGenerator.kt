package com.example.data.audio

import com.example.domain.model.SupportedLanguage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates clearly-labeled OFFLINE DEMO preview audio (.wav) so users can test the
 * waveform player, history storage, and export workflow without a live GPU backend.
 *
 * IMPORTANT: This produces synthetic harmonic chime tones ONLY — it never pretends to be
 * neural Bengali or English speech.
 */
class MockAudioGenerator {

    data class GeneratedDemoAudio(
        val file: File,
        val durationMs: Long,
        val waveformPeaks: List<Float>
    )

    fun generateDemoToneWav(
        outputFile: File,
        text: String,
        language: SupportedLanguage,
        speed: Float
    ): GeneratedDemoAudio {
        outputFile.parentFile?.mkdirs()

        val sampleRate = 22050
        val baseDurationSec = (text.length.coerceIn(10, 120) / 30f).coerceIn(1.8f, 4.2f)
        val adjustedDurationSec = (baseDurationSec / speed.coerceIn(0.6f, 1.8f)).coerceIn(1.2f, 5.0f)
        val totalSamples = (sampleRate * adjustedDurationSec).toInt()

        // Distinct pleasant pentatonic studio chime frequencies per language
        val notes = if (language == SupportedLanguage.BENGALI) {
            listOf(293.66, 329.63, 392.00, 440.00, 523.25) // D4 pentatonic
        } else {
            listOf(261.63, 329.63, 392.00, 493.88, 523.25) // C major 7th chime
        }

        val pcmBuffer = ByteArray(totalSamples * 2)
        val byteBuffer = ByteBuffer.wrap(pcmBuffer).order(ByteOrder.LITTLE_ENDIAN)
        val segmentSamples = (totalSamples / notes.size).coerceAtLeast(1)

        for (i in 0 until totalSamples) {
            val noteIndex = (i / segmentSamples).coerceAtMost(notes.lastIndex)
            val localPos = i - (noteIndex * segmentSamples)
            val localSec = localPos.toDouble() / sampleRate
            val freq = notes[noteIndex]

            // Smooth attack and exponential decay envelope per chime pulse
            val attack = (localSec / 0.04).coerceAtMost(1.0)
            val decay = exp(-localSec * 3.2)
            val envelope = attack * decay

            val fundamental = sin(2.0 * PI * freq * localSec)
            val harmonic2 = 0.35 * sin(2.0 * PI * (freq * 2.0) * localSec)
            val harmonic3 = 0.15 * sin(2.0 * PI * (freq * 1.5) * localSec)
            val sampleValue = ((fundamental + harmonic2 + harmonic3) * 0.45 * envelope * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            byteBuffer.putShort(sampleValue)
        }

        val header = buildWavHeader(
            pcmDataSize = pcmBuffer.size,
            sampleRate = sampleRate,
            channels = 1,
            bitsPerSample = 16
        )

        FileOutputStream(outputFile).use { fos ->
            fos.write(header)
            fos.write(pcmBuffer)
        }

        val peaks = WaveformExtractor.extractPeaks(outputFile, barCount = 44)
        val durationMs = (adjustedDurationSec * 1000f).toLong()
        return GeneratedDemoAudio(
            file = outputFile,
            durationMs = durationMs,
            waveformPeaks = peaks
        )
    }

    companion object {
        fun buildWavHeader(
            pcmDataSize: Int,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int
        ): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val totalDataLen = pcmDataSize + 36
            val out = ByteArrayOutputStream(44)
            val bb = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            bb.put("RIFF".toByteArray(Charsets.US_ASCII))
            bb.putInt(totalDataLen)
            bb.put("WAVE".toByteArray(Charsets.US_ASCII))
            bb.put("fmt ".toByteArray(Charsets.US_ASCII))
            bb.putInt(16) // PCM subchunk size
            bb.putShort(1.toShort()) // AudioFormat = 1 (PCM)
            bb.putShort(channels.toShort())
            bb.putInt(sampleRate)
            bb.putInt(byteRate)
            bb.putShort(blockAlign.toShort())
            bb.putShort(bitsPerSample.toShort())
            bb.put("data".toByteArray(Charsets.US_ASCII))
            bb.putInt(pcmDataSize)
            out.write(bb.array())
            return out.toByteArray()
        }
    }
}
