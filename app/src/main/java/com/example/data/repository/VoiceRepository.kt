package com.example.data.repository

import com.example.data.audio.AndroidDeviceTtsEngine
import com.example.data.audio.AudioExportManager
import com.example.data.audio.MockAudioGenerator
import com.example.data.audio.WaveformExtractor
import com.example.data.local.GenerationHistoryDao
import com.example.data.local.GenerationHistoryEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.SavedVoiceDao
import com.example.data.local.SavedVoiceEntity
import com.example.data.remote.ApiErrorMapper
import com.example.data.remote.DynamicApiClient
import com.example.data.remote.ServerUrlValidator
import com.example.data.remote.TtsGenerateRequestDto
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFormat
import com.example.domain.model.BackendConnectionState
import com.example.domain.model.BackendHealth
import com.example.domain.model.GenerationRecord
import com.example.domain.model.ModelCapabilities
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.ThemeMode
import com.example.domain.model.VoiceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.UUID

class VoiceRepository(
    private val historyDao: GenerationHistoryDao,
    private val voiceDao: SavedVoiceDao,
    private val preferencesManager: PreferencesManager,
    private val apiClient: DynamicApiClient,
    private val mockAudioGenerator: MockAudioGenerator,
    private val exportManager: AudioExportManager,
    private val deviceTtsEngine: AndroidDeviceTtsEngine? = null
) {
    val settingsFlow: Flow<AppSettings> = preferencesManager.settingsFlow

    val historyFlow: Flow<List<GenerationRecord>> = historyDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    val voicesFlow: Flow<List<VoiceProfile>> = voiceDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    private val _backendHealth = MutableStateFlow(
        BackendHealth(
            state = BackendConnectionState.DEMO_MODE,
            deviceType = "local-demo",
            activeModels = defaultCatalogModels(isServerLive = false)
        )
    )
    val backendHealth: StateFlow<BackendHealth> = _backendHealth.asStateFlow()

    suspend fun ensureDefaultVoicesSeeded() {
        // Refresh built-in preset catalog cleanly while preserving user-cloned voices
        val current = voiceDao.observeAll().first()
        val desiredPresets = defaultDemoVoices()
        val desiredIds = desiredPresets.map { it.id }.toSet()
        val hasMissingOrOldPresets = current.none { it.id == "indicf5_bn_tariq" } ||
            desiredIds.any { id -> current.none { it.id == id } }
        if (current.isEmpty() || hasMissingOrOldPresets) {
            voiceDao.clearNonClonedCatalog()
            voiceDao.insertAll(desiredPresets.map { SavedVoiceEntity.fromDomain(it) })
        }
    }

    suspend fun refreshBackendStatus(): BackendHealth = withContext(Dispatchers.IO) {
        val settings = settingsFlow.first()
        if (settings.demoModeEnabled || settings.serverUrl.isBlank()) {
            val health = BackendHealth(
                state = if (settings.demoModeEnabled) BackendConnectionState.DEMO_MODE else BackendConnectionState.OFFLINE,
                deviceType = if (settings.demoModeEnabled) "local-demo" else null,
                activeModels = defaultCatalogModels(isServerLive = false),
                errorMessage = if (!settings.demoModeEnabled && settings.serverUrl.isBlank()) {
                    "No FastAPI server URL configured. Add one in Settings or enable Demo Mode."
                } else null
            )
            _backendHealth.value = health
            return@withContext health
        }

        _backendHealth.value = _backendHealth.value.copy(
            state = BackendConnectionState.CHECKING,
            errorMessage = null
        )

        return@withContext runCatching {
            val token = preferencesManager.getDecryptedApiToken()
            val api = apiClient.getApi(settings.serverUrl, token)
            val healthDto = ApiErrorMapper.unwrapOrThrow(api.getHealth())
            val models = runCatching {
                ApiErrorMapper.unwrapOrThrow(api.getModels()).map { it.toDomain() }
            }.getOrElse { defaultCatalogModels(isServerLive = true) }

            val remoteVoices = runCatching {
                ApiErrorMapper.unwrapOrThrow(api.getVoices()).map { it.toDomain() }
            }.getOrNull()

            if (remoteVoices != null) {
                voiceDao.clearNonClonedCatalog()
                voiceDao.insertAll(remoteVoices.map { SavedVoiceEntity.fromDomain(it) })
            }

            val onlineHealth = BackendHealth(
                state = BackendConnectionState.ONLINE,
                serverVersion = healthDto.version,
                deviceType = healthDto.device ?: "server",
                activeModels = models,
                errorMessage = null
            )
            _backendHealth.value = onlineHealth
            onlineHealth
        }.getOrElse { throwable ->
            val mapped = ApiErrorMapper.mapThrowable(throwable)
            val offlineHealth = BackendHealth(
                state = BackendConnectionState.OFFLINE,
                activeModels = defaultCatalogModels(isServerLive = false),
                errorMessage = mapped.message
            )
            _backendHealth.value = offlineHealth
            offlineHealth
        }
    }

    suspend fun generateSpeech(
        text: String,
        language: SupportedLanguage,
        voice: VoiceProfile,
        modelId: String,
        speed: Float,
        emotion: String?,
        instructions: String?,
        format: AudioFormat,
        onProgress: (String) -> Unit
    ): Result<GenerationRecord> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter text to synthesize."))
        }

        val settings = settingsFlow.first()
        val id = UUID.randomUUID().toString()
        val title = cleanText.take(36).replace("\n", " ").let {
            if (cleanText.length > 36) "$it…" else it
        }

        // Offline / On-Device Mode: First try Android built-in Bengali/English TTS for real spoken audio;
        // if device lacks a TTS engine/language pack, fall back to clearly labeled chime preview.
        if (settings.demoModeEnabled) {
            onProgress("Synthesizing ${language.displayName} speech on device…")
            val outFile = File(exportManager.getGeneratedAudioDir(), "voice_${language.code}_${id.take(8)}.wav")
            val deviceResult = deviceTtsEngine?.synthesizeToWav(
                outputFile = outFile,
                text = cleanText,
                language = language,
                voiceId = voice.id,
                voiceGender = voice.gender,
                speed = speed
            )

            val record = if (deviceResult != null && deviceResult.isSuccess) {
                val speech = deviceResult.getOrThrow()
                GenerationRecord(
                    id = id,
                    title = title,
                    text = cleanText,
                    language = language,
                    voiceId = voice.id,
                    voiceName = voice.name,
                    modelId = "android-device-tts",
                    speed = speed,
                    emotion = emotion,
                    instructions = instructions,
                    format = AudioFormat.WAV,
                    filePath = speech.file.absolutePath,
                    durationMs = speech.durationMs,
                    fileSizeBytes = speech.file.length(),
                    waveformPeaks = speech.waveformPeaks,
                    isMock = false,
                    createdAt = System.currentTimeMillis()
                )
            } else {
                onProgress("Generating offline demo chime preview…")
                val demo = mockAudioGenerator.generateDemoToneWav(
                    outputFile = outFile,
                    text = cleanText,
                    language = language,
                    speed = speed
                )
                GenerationRecord(
                    id = id,
                    title = title,
                    text = cleanText,
                    language = language,
                    voiceId = voice.id,
                    voiceName = voice.name,
                    modelId = "offline-demo-synth",
                    speed = speed,
                    emotion = emotion,
                    instructions = instructions,
                    format = AudioFormat.WAV,
                    filePath = demo.file.absolutePath,
                    durationMs = demo.durationMs,
                    fileSizeBytes = demo.file.length(),
                    waveformPeaks = demo.waveformPeaks,
                    isMock = true,
                    createdAt = System.currentTimeMillis()
                )
            }
            if (settings.autoSaveHistory) {
                historyDao.insert(GenerationHistoryEntity.fromDomain(record))
            }
            return@withContext Result.success(record)
        }

        // Real FastAPI Remote Inference
        if (settings.serverUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("No server URL configured. Set an HTTPS server URL or enable Demo Mode in Settings.")
            )
        }

        return@withContext runCatching {
            val token = preferencesManager.getDecryptedApiToken()
            val api = apiClient.getApi(settings.serverUrl, token)

            onProgress("Sending request to ${modelId.uppercase()} inference server…")
            val responseDto = ApiErrorMapper.unwrapOrThrow(
                api.generateSpeech(
                    TtsGenerateRequestDto(
                        text = cleanText,
                        language = language.code,
                        voiceId = voice.id,
                        modelId = modelId,
                        speed = speed,
                        emotion = emotion?.takeIf { it.isNotBlank() },
                        instructions = instructions?.takeIf { it.isNotBlank() },
                        format = format.extension
                    )
                )
            )

            onProgress("Downloading generated ${responseDto.format.uppercase()} audio…")
            val audioBody = ApiErrorMapper.unwrapOrThrow(api.downloadAudio(responseDto.audioId))
            val actualFormat = AudioFormat.entries.firstOrNull {
                it.extension.equals(responseDto.format, ignoreCase = true)
            } ?: format

            val outFile = File(
                exportManager.getGeneratedAudioDir(),
                "tohid_${language.code}_${id.take(8)}.${actualFormat.extension}"
            )
            audioBody.byteStream().use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (!outFile.exists() || outFile.length() == 0L) {
                throw IllegalStateException("Server returned an empty audio file.")
            }

            val peaks = WaveformExtractor.extractPeaks(outFile, barCount = 44)
            val record = GenerationRecord(
                id = id,
                title = title,
                text = cleanText,
                language = language,
                voiceId = voice.id,
                voiceName = voice.name,
                modelId = responseDto.modelId,
                speed = speed,
                emotion = emotion,
                instructions = instructions,
                format = actualFormat,
                filePath = outFile.absolutePath,
                durationMs = responseDto.durationMs,
                fileSizeBytes = outFile.length(),
                waveformPeaks = peaks,
                isMock = false,
                createdAt = System.currentTimeMillis()
            )
            if (settings.autoSaveHistory) {
                historyDao.insert(GenerationHistoryEntity.fromDomain(record))
            }
            record
        }.recoverCatching { throwable ->
            throw ApiErrorMapper.mapThrowable(throwable)
        }
    }

    suspend fun cloneVoice(
        name: String,
        language: SupportedLanguage,
        referenceFile: File,
        referenceTranscript: String,
        consentConfirmed: Boolean,
        gender: String,
        styleNotes: String
    ): Result<VoiceProfile> = withContext(Dispatchers.IO) {
        if (!consentConfirmed) {
            return@withContext Result.failure(
                IllegalArgumentException("Explicit voice ownership & consent confirmation is required before uploading.")
            )
        }
        if (name.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a voice profile name."))
        }
        if (referenceTranscript.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Please enter the exact transcript spoken in the reference clip (required by IndicF5 & F5-TTS).")
            )
        }
        if (!referenceFile.exists() || referenceFile.length() == 0L) {
            return@withContext Result.failure(IllegalArgumentException("Reference audio file is missing or empty."))
        }
        val maxBytes = 15L * 1024L * 1024L
        if (referenceFile.length() > maxBytes) {
            return@withContext Result.failure(IllegalArgumentException("Reference file exceeds 15 MB limit."))
        }

        val settings = settingsFlow.first()
        if (settings.demoModeEnabled) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Voice cloning requires a live FastAPI server running IndicF5 or F5-TTS. " +
                        "Demo Mode never fabricates cloned voice profiles."
                )
            )
        }
        if (settings.serverUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Configure your FastAPI server URL in Settings before uploading a voice sample.")
            )
        }

        return@withContext runCatching {
            val token = preferencesManager.getDecryptedApiToken()
            val api = apiClient.getApi(settings.serverUrl, token)

            val mime = when (referenceFile.extension.lowercase()) {
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "ogg" -> "audio/ogg"
                else -> "audio/wav"
            }
            val requestFile = referenceFile.asRequestBody(mime.toMediaTypeOrNull())
            val filePart = MultipartBody.Part.createFormData("audio_file", referenceFile.name, requestFile)
            val textMedia = "text/plain".toMediaTypeOrNull()

            val response = ApiErrorMapper.unwrapOrThrow(
                api.cloneVoice(
                    audioFile = filePart,
                    name = name.trim().toRequestBody(textMedia),
                    language = language.code.toRequestBody(textMedia),
                    refText = referenceTranscript.trim().toRequestBody(textMedia),
                    consentConfirmed = "true".toRequestBody(textMedia),
                    gender = gender.trim().toRequestBody(textMedia),
                    styleNotes = styleNotes.trim().toRequestBody(textMedia)
                )
            )

            // Save local copy of reference sample for playback & easy deletion
            val localCopy = File(
                exportManager.getVoiceReferencesDir(),
                "ref_${response.voice.id}.${referenceFile.extension.ifBlank { "wav" }}"
            )
            referenceFile.copyTo(localCopy, overwrite = true)

            val domainVoice = response.voice.toDomain().copy(
                localSamplePath = localCopy.absolutePath
            )
            voiceDao.insert(SavedVoiceEntity.fromDomain(domainVoice))
            domainVoice
        }.recoverCatching { throwable ->
            throw ApiErrorMapper.mapThrowable(throwable)
        }
    }

    suspend fun fetchVoiceSampleFile(voice: VoiceProfile): Result<File> = withContext(Dispatchers.IO) {
        val localExisting = voice.localSamplePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        if (localExisting != null) {
            return@withContext Result.success(localExisting)
        }

        val settings = settingsFlow.first()
        if (settings.demoModeEnabled || settings.serverUrl.isBlank()) {
            val text = voice.referenceTranscript ?: if (voice.language == SupportedLanguage.BENGALI) {
                "আসসালামু আলাইকুম, আমি তোহিদ ভয়েস এআই থেকে বলছি।"
            } else {
                "Assalamu Alaikum, welcome to Tohid Voice AI studio."
            }
            val speechFile = File(exportManager.getVoiceReferencesDir(), "device_sample_${voice.id}.wav")
            val deviceRes = deviceTtsEngine?.synthesizeToWav(
                outputFile = speechFile,
                text = text,
                language = voice.language,
                voiceId = voice.id,
                voiceGender = voice.gender,
                speed = 1.0f
            )
            if (deviceRes != null && deviceRes.isSuccess) {
                return@withContext Result.success(speechFile)
            }
            val demoSample = File(exportManager.getVoiceReferencesDir(), "demo_sample_${voice.id}.wav")
            mockAudioGenerator.generateDemoToneWav(demoSample, text, voice.language, 1.0f)
            return@withContext Result.success(demoSample)
        }

        return@withContext runCatching {
            val token = preferencesManager.getDecryptedApiToken()
            val api = apiClient.getApi(settings.serverUrl, token)
            val body = ApiErrorMapper.unwrapOrThrow(api.downloadVoiceSample(voice.id))
            val outFile = File(exportManager.getVoiceReferencesDir(), "sample_${voice.id}.wav")
            body.byteStream().use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            voiceDao.insert(SavedVoiceEntity.fromDomain(voice.copy(localSamplePath = outFile.absolutePath)))
            outFile
        }.recoverCatching { throwable ->
            throw ApiErrorMapper.mapThrowable(throwable)
        }
    }

    suspend fun deleteVoiceProfile(voice: VoiceProfile): Result<Unit> = withContext(Dispatchers.IO) {
        val settings = settingsFlow.first()
        if (voice.isCloned && !settings.demoModeEnabled && settings.serverUrl.isNotBlank()) {
            runCatching {
                val token = preferencesManager.getDecryptedApiToken()
                val api = apiClient.getApi(settings.serverUrl, token)
                ApiErrorMapper.unwrapOrThrow(api.deleteVoice(voice.id))
            }.onFailure { err ->
                val mapped = ApiErrorMapper.mapThrowable(err)
                // If 404, still delete local copy so user isn't stuck
                if (mapped.statusCode != 404) {
                    return@withContext Result.failure(mapped)
                }
            }
        }
        exportManager.deleteFileIfExists(voice.localSamplePath)
        voiceDao.deleteById(voice.id)
        Result.success(Unit)
    }

    suspend fun getHistoryRecord(id: String): GenerationRecord? =
        historyDao.getById(id)?.toDomain()

    suspend fun renameHistoryRecord(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            historyDao.rename(id, clean)
        }
    }

    suspend fun deleteHistoryRecord(record: GenerationRecord) {
        exportManager.deleteFileIfExists(record.filePath)
        historyDao.deleteById(record.id)
    }

    suspend fun clearAllHistory() {
        val items = historyDao.observeAll().first()
        items.forEach { exportManager.deleteFileIfExists(it.filePath) }
        historyDao.deleteAll()
    }

    suspend fun deleteAllClonedVoicesLocal() {
        val voices = voiceDao.observeAll().first().filter { it.isCloned }
        voices.forEach { exportManager.deleteFileIfExists(it.localSamplePath) }
        voiceDao.deleteAllClonedVoices()
    }

    suspend fun saveServerConfig(serverUrl: String, plainApiToken: String?): Result<Unit> {
        if (serverUrl.isNotBlank()) {
            val validated = ServerUrlValidator.validateAndNormalize(serverUrl)
            if (validated.isFailure) {
                return Result.failure(validated.exceptionOrNull()!!)
            }
        }
        preferencesManager.updateServerConfig(serverUrl, plainApiToken)
        return Result.success(Unit)
    }

    suspend fun clearApiToken() = preferencesManager.clearApiToken()
    suspend fun setDemoModeEnabled(enabled: Boolean) = preferencesManager.setDemoModeEnabled(enabled)
    suspend fun setPreferredLanguage(language: SupportedLanguage) = preferencesManager.setPreferredLanguage(language)
    suspend fun setThemeMode(themeMode: ThemeMode) = preferencesManager.setThemeMode(themeMode)
    suspend fun setDefaultFormat(format: AudioFormat) = preferencesManager.setDefaultFormat(format)
    suspend fun setAutoSaveHistory(enabled: Boolean) = preferencesManager.setAutoSaveHistory(enabled)

    companion object {
        fun defaultCatalogModels(isServerLive: Boolean): List<ModelCapabilities> = listOf(
            ModelCapabilities(
                modelId = "indicf5",
                displayName = "AI4Bharat IndicF5",
                description = "Zero-shot multi-speaker TTS for Bengali and 10 other Indian languages using reference prompt conditioning.",
                supportedLanguages = listOf("bn"),
                supportsVoiceCloning = true,
                supportsSpeedControl = true,
                supportedEmotions = emptyList(),
                supportsStyleInstructions = false,
                supportedFormats = listOf("wav", "mp3"),
                licenseName = "MIT License (HuggingFace gated terms)",
                commercialAllowed = true,
                licenseNote = "MIT open-source weights. Requires accepting AI4Bharat model terms on Hugging Face before downloading weights.",
                isAvailableOnServer = isServerLive,
                statusReason = if (isServerLive) "Ready on server" else "Connect FastAPI backend to run IndicF5"
            ),
            ModelCapabilities(
                modelId = "f5-tts",
                displayName = "F5-TTS (SWivid)",
                description = "Flow-matching DiT English TTS supporting zero-shot voice cloning, speed scaling, and reference-guided delivery.",
                supportedLanguages = listOf("en"),
                supportsVoiceCloning = true,
                supportsSpeedControl = true,
                supportedEmotions = emptyList(),
                supportsStyleInstructions = false,
                supportedFormats = listOf("wav", "mp3"),
                licenseName = "Code: MIT | Official Weights: CC-BY-NC-4.0",
                commercialAllowed = false,
                licenseNote = "F5-TTS code is MIT, but official SWivid pretrained weights are CC-BY-NC-4.0 (non-commercial). Train from scratch or swap Kokoro (Apache 2.0) for commercial use.",
                isAvailableOnServer = isServerLive,
                statusReason = if (isServerLive) "Ready on server" else "Connect FastAPI backend to run F5-TTS"
            )
        )

        fun defaultDemoVoices(): List<VoiceProfile> = listOf(
            // Bengali Voices (IndicF5 / Device Bengali)
            VoiceProfile(
                id = "indicf5_bn_tariq",
                name = "Tariq (তারেক)",
                language = SupportedLanguage.BENGALI,
                gender = "Male",
                style = "Warm Studio • IndicF5",
                modelId = "indicf5",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "আসসালামু আলাইকুম, আমি তারেক। তোহিদ ভয়েস এআই স্টুডিওতে আপনাকে স্বাগতম।"
            ),
            VoiceProfile(
                id = "indicf5_bn_ayesha",
                name = "Ayesha (আয়েশা)",
                language = SupportedLanguage.BENGALI,
                gender = "Female",
                style = "Gentle Narration • IndicF5",
                modelId = "indicf5",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "আসসালামু আলাইকুম, আমি আয়েশা। আজকে আমরা সুন্দর একটি গল্প শুনব।"
            ),
            VoiceProfile(
                id = "indicf5_bn_rafiq",
                name = "Rafiq (রফিক)",
                language = SupportedLanguage.BENGALI,
                gender = "Male",
                style = "Crisp News • IndicF5",
                modelId = "indicf5",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "আসসালামু আলাইকুম, আজকের প্রধান সংবাদে আপনাদের সবাইকে স্বাগতম।"
            ),
            VoiceProfile(
                id = "indicf5_bn_zainab",
                name = "Zainab (যায়নাব)",
                language = SupportedLanguage.BENGALI,
                gender = "Female",
                style = "Calm Reminder • IndicF5",
                modelId = "indicf5",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "বিসমিল্লাহির রাহমানির রাহিম। ধৈর্য ও কৃতজ্ঞতায় হৃদয়ে প্রশান্তি আসে।"
            ),
            VoiceProfile(
                id = "indicf5_bn_yusuf",
                name = "Yusuf (ইউসুফ)",
                language = SupportedLanguage.BENGALI,
                gender = "Male",
                style = "Deep Documentary • IndicF5",
                modelId = "indicf5",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "ইসলামের সোনালী ইতিহাস ও জ্ঞান-বিজ্ঞানের গল্প নিয়ে আজকের আয়োজন।"
            ),
            VoiceProfile(
                id = "indicf5_bn_maryam",
                name = "Maryam (মরিয়ম)",
                language = SupportedLanguage.BENGALI,
                gender = "Female",
                style = "Bright Conversational • IndicF5",
                modelId = "indicf5",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "কেমন আছেন সবাই? চলুন আজ বাংলায় নতুন কিছু শেখা যাক।"
            ),

            // English Voices (F5-TTS / Device English)
            VoiceProfile(
                id = "f5_en_bilal",
                name = "Bilal (Studio)",
                language = SupportedLanguage.ENGLISH,
                gender = "Male",
                style = "Warm Podcast • F5-TTS",
                modelId = "f5-tts",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "Assalamu Alaikum, welcome to Tohid Voice AI studio."
            ),
            VoiceProfile(
                id = "f5_en_amina",
                name = "Amina (Calm)",
                language = SupportedLanguage.ENGLISH,
                gender = "Female",
                style = "Serene Reflection • F5-TTS",
                modelId = "f5-tts",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "Peace be upon you. Let us begin with clarity and calm."
            ),
            VoiceProfile(
                id = "f5_en_omar",
                name = "Omar (Deep)",
                language = SupportedLanguage.ENGLISH,
                gender = "Male",
                style = "Documentary Deep • F5-TTS",
                modelId = "f5-tts",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "Precision acoustic synthesis powered by open-source voice models."
            ),
            VoiceProfile(
                id = "f5_en_hana",
                name = "Hana (Crisp)",
                language = SupportedLanguage.ENGLISH,
                gender = "Female",
                style = "Clear Explainer • F5-TTS",
                modelId = "f5-tts",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "Welcome! Today we explore natural bilingual speech synthesis."
            ),
            VoiceProfile(
                id = "f5_en_farhan",
                name = "Farhan (Dynamic)",
                language = SupportedLanguage.ENGLISH,
                gender = "Male",
                style = "Youthful Narration • F5-TTS",
                modelId = "f5-tts",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "Hey everyone, welcome back to a brand new episode!"
            ),
            VoiceProfile(
                id = "f5_en_aria",
                name = "Aria (Natural)",
                language = SupportedLanguage.ENGLISH,
                gender = "Female",
                style = "Conversational • F5-TTS",
                modelId = "f5-tts",
                isCloned = false,
                sampleAvailable = true,
                referenceTranscript = "Hello, welcome to Tohid Voice AI studio."
            )
        )
    }
}
