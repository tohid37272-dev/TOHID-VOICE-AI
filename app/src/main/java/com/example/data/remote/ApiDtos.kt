package com.example.data.remote

import com.example.domain.model.ModelCapabilities
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
    val status: String,
    val service: String? = null,
    val version: String? = null,
    val device: String? = null,
    @Json(name = "models_ready") val modelsReady: List<String> = emptyList(),
    @Json(name = "auth_required") val authRequired: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LanguageDto(
    val code: String,
    val name: String,
    @Json(name = "native_name") val nativeName: String,
    @Json(name = "recommended_model") val recommendedModel: String
)

@JsonClass(generateAdapter = true)
data class ModelCapabilityDto(
    @Json(name = "model_id") val modelId: String,
    @Json(name = "display_name") val displayName: String,
    val description: String,
    @Json(name = "supported_languages") val supportedLanguages: List<String>,
    @Json(name = "supports_voice_cloning") val supportsVoiceCloning: Boolean,
    @Json(name = "supports_speed_control") val supportsSpeedControl: Boolean,
    @Json(name = "supported_emotions") val supportedEmotions: List<String> = emptyList(),
    @Json(name = "supports_style_instructions") val supportsStyleInstructions: Boolean = false,
    @Json(name = "supported_formats") val supportedFormats: List<String> = listOf("wav"),
    @Json(name = "license_name") val licenseName: String,
    @Json(name = "commercial_allowed") val commercialAllowed: Boolean,
    @Json(name = "license_note") val licenseNote: String,
    @Json(name = "is_available") val isAvailable: Boolean,
    @Json(name = "status_reason") val statusReason: String = ""
) {
    fun toDomain(): ModelCapabilities = ModelCapabilities(
        modelId = modelId,
        displayName = displayName,
        description = description,
        supportedLanguages = supportedLanguages,
        supportsVoiceCloning = supportsVoiceCloning,
        supportsSpeedControl = supportsSpeedControl,
        supportedEmotions = supportedEmotions,
        supportsStyleInstructions = supportsStyleInstructions,
        supportedFormats = supportedFormats,
        licenseName = licenseName,
        commercialAllowed = commercialAllowed,
        licenseNote = licenseNote,
        isAvailableOnServer = isAvailable,
        statusReason = statusReason
    )
}

@JsonClass(generateAdapter = true)
data class VoiceDto(
    val id: String,
    val name: String,
    val language: String,
    val gender: String,
    val style: String,
    @Json(name = "model_id") val modelId: String,
    @Json(name = "is_cloned") val isCloned: Boolean = false,
    @Json(name = "sample_available") val sampleAvailable: Boolean = false,
    @Json(name = "reference_transcript") val referenceTranscript: String? = null,
    @Json(name = "created_at") val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): VoiceProfile = VoiceProfile(
        id = id,
        name = name,
        language = SupportedLanguage.fromCode(language),
        gender = gender,
        style = style,
        modelId = modelId,
        isCloned = isCloned,
        sampleAvailable = sampleAvailable,
        referenceTranscript = referenceTranscript,
        createdAt = createdAt
    )
}

@JsonClass(generateAdapter = true)
data class TtsGenerateRequestDto(
    val text: String,
    val language: String,
    @Json(name = "voice_id") val voiceId: String,
    @Json(name = "model_id") val modelId: String,
    val speed: Float = 1.0f,
    val emotion: String? = null,
    val instructions: String? = null,
    val format: String = "wav"
)

@JsonClass(generateAdapter = true)
data class TtsGenerateResponseDto(
    @Json(name = "audio_id") val audioId: String,
    @Json(name = "download_url") val downloadUrl: String,
    val format: String,
    @Json(name = "duration_ms") val durationMs: Long,
    @Json(name = "sample_rate") val sampleRate: Int,
    @Json(name = "model_id") val modelId: String,
    @Json(name = "voice_id") val voiceId: String
)

@JsonClass(generateAdapter = true)
data class VoiceCloneResponseDto(
    val voice: VoiceDto,
    val message: String
)

@JsonClass(generateAdapter = true)
data class DeleteResponseDto(
    val deleted: Boolean,
    val id: String,
    val message: String
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponseDto(
    val detail: String? = null,
    val error: String? = null,
    val code: String? = null
)
