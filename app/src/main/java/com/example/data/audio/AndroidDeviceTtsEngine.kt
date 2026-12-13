package com.example.data.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.domain.model.SupportedLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Synthesizes real spoken Bengali and English audio to a WAV file using the Android
 * system TextToSpeech engine (free, on-device, zero API key required).
 *
 * Used automatically in Offline / Device Mode so the app speaks real words immediately
 * on any Android phone even before connecting a remote GPU IndicF5 / F5-TTS server.
 */
class AndroidDeviceTtsEngine(private val context: Context) {

    data class SynthesizedSpeech(
        val file: File,
        val durationMs: Long,
        val waveformPeaks: List<Float>
    )

    private val mutex = Mutex()

    suspend fun synthesizeToWav(
        outputFile: File,
        text: String,
        language: SupportedLanguage,
        voiceGender: String,
        speed: Float
    ): Result<SynthesizedSpeech> = mutex.withLock {
        withContext(Dispatchers.Main) {
            var tts: TextToSpeech? = null
            try {
                outputFile.parentFile?.mkdirs()
                val initDeferred = CompletableDeferred<Int>()
                tts = TextToSpeech(context.applicationContext) { status ->
                    if (!initDeferred.isCompleted) {
                        initDeferred.complete(status)
                    }
                }

                val initStatus = withTimeoutOrNull(6_000L) { initDeferred.await() }
                if (initStatus != TextToSpeech.SUCCESS) {
                    return@withContext Result.failure(
                        IllegalStateException("Device TTS engine is not available or failed to initialize.")
                    )
                }

                val localeApplied = selectLocale(tts, language)
                if (!localeApplied) {
                    return@withContext Result.failure(
                        IllegalStateException("${language.displayName} voice data is not installed on this device.")
                    )
                }

                val pitch = when {
                    voiceGender.equals("Female", ignoreCase = true) -> 1.10f
                    voiceGender.equals("Male", ignoreCase = true) -> 0.88f
                    else -> 1.0f
                }
                tts.setPitch(pitch)
                tts.setSpeechRate(speed.coerceIn(0.5f, 2.0f))

                val utteranceId = UUID.randomUUID().toString()
                val doneDeferred = CompletableDeferred<Result<Unit>>()
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId && !doneDeferred.isCompleted) {
                            doneDeferred.complete(Result.success(Unit))
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && !doneDeferred.isCompleted) {
                            doneDeferred.complete(
                                Result.failure(IllegalStateException("Device TTS synthesis failed."))
                            )
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && !doneDeferred.isCompleted) {
                            doneDeferred.complete(
                                Result.failure(IllegalStateException("Device TTS error ($errorCode)."))
                            )
                        }
                    }
                })

                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                }

                val synthCallResult = withContext(Dispatchers.IO) {
                    tts.synthesizeToFile(text, params, outputFile, utteranceId)
                }
                if (synthCallResult != TextToSpeech.SUCCESS) {
                    return@withContext Result.failure(
                        IllegalStateException("Device TTS rejected synthesis request.")
                    )
                }

                val completion = withTimeoutOrNull(25_000L) { doneDeferred.await() }
                    ?: return@withContext Result.failure(
                        IllegalStateException("Device TTS timed out.")
                    )

                if (completion.isFailure || !outputFile.exists() || outputFile.length() <= 44L) {
                    return@withContext Result.failure(
                        completion.exceptionOrNull() ?: IllegalStateException("Synthesized audio file is empty.")
                    )
                }

                val (durationMs, peaks) = withContext(Dispatchers.IO) {
                    val dur = readAudioDurationMs(outputFile).coerceAtLeast(500L)
                    val wave = WaveformExtractor.extractPeaks(outputFile, barCount = 44)
                    dur to wave
                }

                Result.success(
                    SynthesizedSpeech(
                        file = outputFile,
                        durationMs = durationMs,
                        waveformPeaks = peaks
                    )
                )
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                runCatching { tts?.stop() }
                runCatching { tts?.shutdown() }
            }
        }
    }

    private fun selectLocale(tts: TextToSpeech, language: SupportedLanguage): Boolean {
        val candidates = if (language == SupportedLanguage.BENGALI) {
            listOf(Locale("bn", "BD"), Locale("bn", "IN"), Locale("bn"))
        } else {
            listOf(Locale.US, Locale.UK, Locale.ENGLISH)
        }
        for (locale in candidates) {
            val res = tts.isLanguageAvailable(locale)
            if (res >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = locale
                return true
            }
        }
        return false
    }

    private fun readAudioDurationMs(file: File): Long =
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 1500L
            } finally {
                retriever.release()
            }
        }.getOrDefault(1500L)
}
