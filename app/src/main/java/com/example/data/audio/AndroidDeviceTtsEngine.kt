package com.example.data.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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
 * Selects matching system Voice profiles + distinct pitch/cadence tuning per preset
 * so each voice in the Voice Library sounds audibly distinct even offline.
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
        voiceId: String,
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

                val localeApplied = selectLocaleAndVoice(tts, language, voiceId, voiceGender)
                if (!localeApplied) {
                    return@withContext Result.failure(
                        IllegalStateException("${language.displayName} voice data is not installed on this device.")
                    )
                }

                val (pitchTuning, rateTuning) = characterTuningForVoice(voiceId, voiceGender)
                tts.setPitch(pitchTuning)
                tts.setSpeechRate((speed * rateTuning).coerceIn(0.55f, 1.95f))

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

    private fun selectLocaleAndVoice(
        tts: TextToSpeech,
        language: SupportedLanguage,
        voiceId: String,
        voiceGender: String
    ): Boolean {
        val candidates = if (language == SupportedLanguage.BENGALI) {
            listOf(
                Locale.Builder().setLanguage("bn").setRegion("BD").build(),
                Locale.Builder().setLanguage("bn").setRegion("IN").build(),
                Locale.Builder().setLanguage("bn").build()
            )
        } else {
            listOf(Locale.US, Locale.UK, Locale.ENGLISH)
        }

        var matchedLocale: Locale? = null
        for (locale in candidates) {
            if (tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = locale
                matchedLocale = locale
                break
            }
        }
        if (matchedLocale == null) return false

        // Pick a matching offline system Voice if available for distinct timbre
        runCatching {
            val allVoices: Set<Voice> = tts.voices ?: return@runCatching
            val langVoices = allVoices
                .filter { v ->
                    v.locale.language.equals(language.code, ignoreCase = true) &&
                        !v.isNetworkConnectionRequired
                }
                .sortedBy { it.name }

            if (langVoices.isNotEmpty()) {
                val genderFiltered = when {
                    voiceGender.equals("Female", true) -> langVoices.filter {
                        val n = it.name.lowercase()
                        n.contains("female") || n.contains("bnf") || n.contains("sfg") || n.contains("tpf") || n.contains("iol")
                    }
                    voiceGender.equals("Male", true) -> langVoices.filter {
                        val n = it.name.lowercase()
                        n.contains("male") || n.contains("bnm") || n.contains("iom") || n.contains("tpd") || n.contains("sfb")
                    }
                    else -> emptyList()
                }.ifEmpty { langVoices }

                val index = kotlin.math.abs(voiceId.hashCode()) % genderFiltered.size
                tts.voice = genderFiltered[index]
            }
        }
        return true
    }

    private fun characterTuningForVoice(voiceId: String, voiceGender: String): Pair<Float, Float> {
        return when (voiceId) {
            "indicf5_bn_tariq" -> 0.92f to 0.98f
            "indicf5_bn_ayesha" -> 1.08f to 0.96f
            "indicf5_bn_rafiq" -> 0.88f to 1.04f
            "indicf5_bn_zainab" -> 1.04f to 0.92f
            "indicf5_bn_yusuf" -> 0.82f to 0.94f
            "indicf5_bn_maryam" -> 1.14f to 1.03f
            "f5_en_bilal" -> 0.93f to 0.98f
            "f5_en_amina" -> 1.06f to 0.93f
            "f5_en_omar" -> 0.82f to 0.95f
            "f5_en_hana" -> 1.12f to 1.02f
            "f5_en_farhan" -> 0.97f to 1.06f
            "f5_en_aria" -> 1.09f to 1.00f
            else -> when {
                voiceGender.equals("Female", ignoreCase = true) -> 1.08f to 1.0f
                voiceGender.equals("Male", ignoreCase = true) -> 0.89f to 1.0f
                else -> 1.0f to 1.0f
            }
        }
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
