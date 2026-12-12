package com.example.domain.model

enum class SupportedLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val recommendedModel: String
) {
    BENGALI(
        code = "bn",
        displayName = "Bengali",
        nativeName = "বাংলা",
        recommendedModel = "indicf5"
    ),
    ENGLISH(
        code = "en",
        displayName = "English",
        nativeName = "English",
        recommendedModel = "f5-tts"
    );

    companion object {
        fun fromCode(code: String): SupportedLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

enum class AudioFormat(val extension: String, val mimeType: String, val label: String) {
    WAV("wav", "audio/wav", "WAV (Lossless PCM)"),
    MP3("mp3", "audio/mpeg", "MP3 (Compressed)")
}

enum class ThemeMode(val label: String) {
    OBSIDIAN_DARK("Obsidian Dark"),
    PURE_OLED("Pure OLED Black"),
    SYSTEM("Follow System")
}

enum class BackendConnectionState {
    CHECKING,
    ONLINE,
    OFFLINE,
    DEMO_MODE
}

data class ModelCapabilities(
    val modelId: String,
    val displayName: String,
    val description: String,
    val supportedLanguages: List<String>,
    val supportsVoiceCloning: Boolean,
    val supportsSpeedControl: Boolean,
    val supportedEmotions: List<String>,
    val supportsStyleInstructions: Boolean,
    val supportedFormats: List<String>,
    val licenseName: String,
    val commercialAllowed: Boolean,
    val licenseNote: String,
    val isAvailableOnServer: Boolean,
    val statusReason: String = ""
)

data class VoiceProfile(
    val id: String,
    val name: String,
    val language: SupportedLanguage,
    val gender: String,
    val style: String,
    val modelId: String,
    val isCloned: Boolean = false,
    val sampleAvailable: Boolean = true,
    val localSamplePath: String? = null,
    val referenceTranscript: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class GenerationRecord(
    val id: String,
    val title: String,
    val text: String,
    val language: SupportedLanguage,
    val voiceId: String,
    val voiceName: String,
    val modelId: String,
    val speed: Float,
    val emotion: String?,
    val instructions: String?,
    val format: AudioFormat,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaks: List<Float>,
    val isMock: Boolean,
    val createdAt: Long
)

data class BackendHealth(
    val state: BackendConnectionState,
    val serverVersion: String? = null,
    val deviceType: String? = null, // e.g., "cuda", "mps", "cpu", "local-demo"
    val activeModels: List<ModelCapabilities> = emptyList(),
    val errorMessage: String? = null,
    val lastCheckedAt: Long = System.currentTimeMillis()
)

data class AppSettings(
    val serverUrl: String = "",
    val hasApiToken: Boolean = false,
    val demoModeEnabled: Boolean = true,
    val preferredLanguage: SupportedLanguage = SupportedLanguage.BENGALI,
    val themeMode: ThemeMode = ThemeMode.OBSIDIAN_DARK,
    val defaultFormat: AudioFormat = AudioFormat.WAV,
    val autoSaveHistory: Boolean = true
)

sealed interface OperationResult<out T> {
    data object Idle : OperationResult<Nothing>
    data class Loading(val progressMessage: String, val progressFraction: Float? = null) : OperationResult<Nothing>
    data class Success<T>(val data: T) : OperationResult<T>
    data class Error(val message: String, val isRecoverable: Boolean = true) : OperationResult<Nothing>
}
