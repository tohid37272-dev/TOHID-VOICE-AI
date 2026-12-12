package com.example.data.audio

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object WaveformExtractor {
    /**
     * Extracts normalized amplitude peaks (0.1f..1.0f) from a 16-bit PCM WAV file.
     * Falls back to a deterministic envelope if the file is compressed (e.g., MP3) or unreadable.
     */
    fun extractPeaks(file: File, barCount: Int = 44): List<Float> {
        if (!file.exists() || file.length() <= 44L) {
            return deterministicFallback(file.name, barCount)
        }
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(12)
                raf.readFully(header)
                val isRiff = String(header, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(header, 8, 4, Charsets.US_ASCII) == "WAVE"
                if (!isRiff) {
                    return@runCatching deterministicFallback(file.name, barCount)
                }

                // Locate "data" chunk
                var dataOffset = 44L
                var dataLength = (file.length() - 44L).coerceAtLeast(0L)
                var pos = 12L
                while (pos + 8 <= file.length()) {
                    raf.seek(pos)
                    val chunkIdBytes = ByteArray(4)
                    raf.readFully(chunkIdBytes)
                    val chunkId = String(chunkIdBytes, Charsets.US_ASCII)
                    val chunkSize = readLittleEndianInt(raf).toLong() and 0xFFFFFFFFL
                    if (chunkId == "data") {
                        dataOffset = pos + 8
                        dataLength = min(chunkSize, file.length() - dataOffset)
                        break
                    }
                    pos += 8 + chunkSize + (chunkSize % 2)
                }

                val totalSamples = (dataLength / 2L).toInt()
                if (totalSamples <= 0) {
                    return@runCatching deterministicFallback(file.name, barCount)
                }

                val samplesPerBar = max(1, totalSamples / barCount)
                val step = max(1, samplesPerBar / 64) // Subsample for fast UI extraction
                val peaks = FloatArray(barCount)
                var globalMax = 1f

                for (bar in 0 until barCount) {
                    val startSample = bar * samplesPerBar
                    val endSample = min(totalSamples, startSample + samplesPerBar)
                    var barPeak = 0f
                    var s = startSample
                    while (s < endSample) {
                        val bytePos = dataOffset + s * 2L
                        if (bytePos + 1 >= file.length()) break
                        raf.seek(bytePos)
                        val low = raf.read()
                        val high = raf.read()
                        val sample = ((high shl 8) or (low and 0xFF)).toShort().toInt()
                        val amp = abs(sample).toFloat()
                        if (amp > barPeak) barPeak = amp
                        s += step
                    }
                    peaks[bar] = barPeak
                    if (barPeak > globalMax) globalMax = barPeak
                }

                peaks.map { (it / globalMax).coerceIn(0.12f, 1.0f) }
            }
        }.getOrElse {
            deterministicFallback(file.name, barCount)
        }
    }

    private fun readLittleEndianInt(raf: RandomAccessFile): Int {
        val b0 = raf.read()
        val b1 = raf.read()
        val b2 = raf.read()
        val b3 = raf.read()
        return (b0 and 0xFF) or
            ((b1 and 0xFF) shl 8) or
            ((b2 and 0xFF) shl 16) or
            ((b3 and 0xFF) shl 24)
    }

    fun deterministicFallback(seed: String, barCount: Int = 44): List<Float> {
        val h = seed.hashCode()
        return List(barCount) { idx ->
            val v = abs(((h * (idx + 7)) xor (idx * 31)) % 100) / 100f
            (0.22f + v * 0.72f).coerceIn(0.15f, 0.96f)
        }
    }
}
