package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.VoiceRepository
import com.example.domain.model.AudioFormat
import com.example.domain.model.GenerationRecord
import com.example.domain.model.ModelCapabilities
import com.example.domain.model.OperationResult
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TtsUiState(
    val text: String = "",
    val language: SupportedLanguage = SupportedLanguage.BENGALI,
    val selectedVoiceId: String? = null,
    val selectedModelId: String = "indicf5",
    val speed: Float = 1.0f,
    val selectedEmotion: String? = null,
    val instructions: String = "",
    val format: AudioFormat = AudioFormat.WAV,
    val generationState: OperationResult<GenerationRecord> = OperationResult.Idle
)

class TtsViewModel(
    private val repository: VoiceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TtsUiState())
    val uiState: StateFlow<TtsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = repository.settingsFlow.first()
            val defaultSample = if (settings.preferredLanguage == SupportedLanguage.BENGALI) {
                "আসসালামু আলাইকুম, তোহিদ ভয়েস এআই স্টুডিওতে আপনাকে স্বাগতম।"
            } else {
                "Welcome to Tohid Voice AI. Open-source Bengali and English voice studio."
            }
            _uiState.update {
                it.copy(
                    text = it.text.ifBlank { defaultSample },
                    language = settings.preferredLanguage,
                    selectedModelId = settings.preferredLanguage.recommendedModel,
                    format = settings.defaultFormat
                )
            }
        }
    }

    fun applyPreselection(voiceId: String?, languageCode: String?, availableVoices: List<VoiceProfile>) {
        if (voiceId == null && languageCode == null) return
        val voice = voiceId?.let { id -> availableVoices.firstOrNull { it.id == id } }
        val lang = voice?.language ?: languageCode?.let { SupportedLanguage.fromCode(it) } ?: _uiState.value.language
        _uiState.update {
            it.copy(
                language = lang,
                selectedVoiceId = voice?.id ?: it.selectedVoiceId,
                selectedModelId = voice?.modelId ?: lang.recommendedModel
            )
        }
    }

    fun updateText(newText: String) {
        _uiState.update { it.copy(text = newText) }
    }

    fun selectLanguage(language: SupportedLanguage, voices: List<VoiceProfile>) {
        val matchingVoice = voices.firstOrNull { it.language == language }
        _uiState.update {
            it.copy(
                language = language,
                selectedModelId = matchingVoice?.modelId ?: language.recommendedModel,
                selectedVoiceId = matchingVoice?.id,
                selectedEmotion = null
            )
        }
    }

    fun selectVoice(voice: VoiceProfile) {
        _uiState.update {
            it.copy(
                selectedVoiceId = voice.id,
                language = voice.language,
                selectedModelId = voice.modelId
            )
        }
    }

    fun selectModel(model: ModelCapabilities) {
        _uiState.update { state ->
            val formatAllowed = model.supportedFormats.any { it.equals(state.format.extension, ignoreCase = true) }
            state.copy(
                selectedModelId = model.modelId,
                format = if (formatAllowed) state.format else AudioFormat.WAV,
                selectedEmotion = if (state.selectedEmotion in model.supportedEmotions) state.selectedEmotion else null,
                instructions = if (model.supportsStyleInstructions) state.instructions else ""
            )
        }
    }

    fun updateSpeed(speed: Float) {
        _uiState.update { it.copy(speed = (speed.coerceIn(0.6f, 1.6f))) }
    }

    fun selectEmotion(emotion: String?) {
        _uiState.update { it.copy(selectedEmotion = emotion) }
    }

    fun updateInstructions(instructions: String) {
        _uiState.update { it.copy(instructions = instructions) }
    }

    fun selectFormat(format: AudioFormat) {
        _uiState.update { it.copy(format = format) }
    }

    fun insertSamplePrompt(language: SupportedLanguage) {
        val sample = if (language == SupportedLanguage.BENGALI) {
            "আসসালামু আলাইকুম, তোহিদ ভয়েস এআই স্টুডিওতে আপনাকে স্বাগতম। আজকে আমরা বাংলা কৃত্রিম কণ্ঠস্বর তৈরি করছি।"
        } else {
            "Assalamu Alaikum! Welcome to Tohid Voice AI, an open-source Bengali and English voice studio."
        }
        _uiState.update { it.copy(text = sample, language = language) }
    }

    fun applySampleText(text: String) {
        _uiState.update { it.copy(text = text) }
    }

    fun generate(
        voices: List<VoiceProfile>,
        activeModel: ModelCapabilities?,
        onCompleted: (GenerationRecord) -> Unit
    ) {
        val state = _uiState.value
        val voice = voices.firstOrNull { it.id == state.selectedVoiceId }
            ?: voices.firstOrNull { it.language == state.language }
            ?: VoiceRepository.defaultDemoVoices().first { it.language == state.language }

        val effectiveSpeed = if (activeModel?.supportsSpeedControl != false) state.speed else 1.0f
        val effectiveEmotion = if (activeModel?.supportedEmotions?.isNotEmpty() == true) state.selectedEmotion else null
        val effectiveInstructions = if (activeModel?.supportsStyleInstructions == true) state.instructions else null

        viewModelScope.launch {
            _uiState.update {
                it.copy(generationState = OperationResult.Loading("Preparing speech synthesis…"))
            }
            val result = repository.generateSpeech(
                text = state.text,
                language = state.language,
                voice = voice,
                modelId = state.selectedModelId,
                speed = effectiveSpeed,
                emotion = effectiveEmotion,
                instructions = effectiveInstructions,
                format = state.format,
                onProgress = { msg ->
                    _uiState.update { it.copy(generationState = OperationResult.Loading(msg)) }
                }
            )
            result.onSuccess { record ->
                _uiState.update { it.copy(generationState = OperationResult.Success(record)) }
                onCompleted(record)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        generationState = OperationResult.Error(
                            err.localizedMessage ?: "Speech generation failed."
                        )
                    )
                }
            }
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(generationState = OperationResult.Idle) }
    }

    class Factory(private val repository: VoiceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TtsViewModel(repository) as T
    }
}
