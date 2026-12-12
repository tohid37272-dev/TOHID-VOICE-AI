package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.AudioFormat
import com.example.domain.model.GenerationRecord
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile

@Entity(tableName = "generation_history")
data class GenerationHistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val text: String,
    val languageCode: String,
    val voiceId: String,
    val voiceName: String,
    val modelId: String,
    val speed: Float,
    val emotion: String?,
    val instructions: String?,
    val formatName: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformCsv: String,
    val isMock: Boolean,
    val createdAt: Long
) {
    fun toDomain(): GenerationRecord {
        val peaks = waveformCsv
            .split(",")
            .mapNotNull { it.toFloatOrNull() }
            .ifEmpty { List(36) { 0.25f } }
        val fmt = AudioFormat.entries.firstOrNull { it.name == formatName } ?: AudioFormat.WAV
        return GenerationRecord(
            id = id,
            title = title,
            text = text,
            language = SupportedLanguage.fromCode(languageCode),
            voiceId = voiceId,
            voiceName = voiceName,
            modelId = modelId,
            speed = speed,
            emotion = emotion,
            instructions = instructions,
            format = fmt,
            filePath = filePath,
            durationMs = durationMs,
            fileSizeBytes = fileSizeBytes,
            waveformPeaks = peaks,
            isMock = isMock,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromDomain(record: GenerationRecord): GenerationHistoryEntity = GenerationHistoryEntity(
            id = record.id,
            title = record.title,
            text = record.text,
            languageCode = record.language.code,
            voiceId = record.voiceId,
            voiceName = record.voiceName,
            modelId = record.modelId,
            speed = record.speed,
            emotion = record.emotion,
            instructions = record.instructions,
            formatName = record.format.name,
            filePath = record.filePath,
            durationMs = record.durationMs,
            fileSizeBytes = record.fileSizeBytes,
            waveformCsv = record.waveformPeaks.joinToString(",") { "%.3f".format(it) },
            isMock = record.isMock,
            createdAt = record.createdAt
        )
    }
}

@Entity(tableName = "saved_voices")
data class SavedVoiceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val languageCode: String,
    val gender: String,
    val style: String,
    val modelId: String,
    val isCloned: Boolean,
    val sampleAvailable: Boolean,
    val localSamplePath: String?,
    val referenceTranscript: String?,
    val createdAt: Long
) {
    fun toDomain(): VoiceProfile = VoiceProfile(
        id = id,
        name = name,
        language = SupportedLanguage.fromCode(languageCode),
        gender = gender,
        style = style,
        modelId = modelId,
        isCloned = isCloned,
        sampleAvailable = sampleAvailable,
        localSamplePath = localSamplePath,
        referenceTranscript = referenceTranscript,
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(profile: VoiceProfile): SavedVoiceEntity = SavedVoiceEntity(
            id = profile.id,
            name = profile.name,
            languageCode = profile.language.code,
            gender = profile.gender,
            style = profile.style,
            modelId = profile.modelId,
            isCloned = profile.isCloned,
            sampleAvailable = profile.sampleAvailable,
            localSamplePath = profile.localSamplePath,
            referenceTranscript = profile.referenceTranscript,
            createdAt = profile.createdAt
        )
    }
}
