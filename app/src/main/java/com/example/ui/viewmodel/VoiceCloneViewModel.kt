package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AudioExportManager
import com.example.data.audio.RecorderState
import com.example.data.audio.WavAudioRecorder
import com.example.data.repository.VoiceRepository
import com.example.domain.model.OperationResult
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.VoiceProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class VoiceCloneUiState(
    val voiceName: String = "",
    val language: SupportedLanguage = SupportedLanguage.BENGALI,
    val gender: String = "Neutral",
    val styleNotes: String = "Natural Studio",
    val referenceTranscript: String = "",
    val consentConfirmed: Boolean = false,
    val selectedReferenceFile: File? = null,
    val selectedFileLabel: String? = null,
    val cloneState: OperationResult<VoiceProfile> = OperationResult.Idle
)

class VoiceCloneViewModel(
    private val repository: VoiceRepository,
    private val recorder: WavAudioRecorder,
    private val exportManager: AudioExportManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceCloneUiState())
    val uiState: StateFlow<VoiceCloneUiState> = _uiState.asStateFlow()

    val recorderState: StateFlow<RecorderState> = recorder.state

    init {
        viewModelScope.launch {
            recorder.state.collect { rec ->
                if (!rec.isRecording && rec.recordedFile != null) {
                    _uiState.update {
                        it.copy(
                            selectedReferenceFile = rec.recordedFile,
                            selectedFileLabel = "Mic Recording (${rec.elapsedMs / 1000}s WAV)"
                        )
                    }
                }
            }
        }
    }

    fun updateVoiceName(name: String) {
        _uiState.update { it.copy(voiceName = name) }
    }

    fun selectLanguage(language: SupportedLanguage) {
        _uiState.update { it.copy(language = language) }
    }

    fun updateGender(gender: String) {
        _uiState.update { it.copy(gender = gender) }
    }

    fun updateStyleNotes(style: String) {
        _uiState.update { it.copy(styleNotes = style) }
    }

    fun updateTranscript(transcript: String) {
        _uiState.update { it.copy(referenceTranscript = transcript) }
    }

    fun setConsentConfirmed(confirmed: Boolean) {
        _uiState.update { it.copy(consentConfirmed = confirmed) }
    }

    fun startMicRecording() {
        val file = File(
            exportManager.getVoiceReferencesDir(),
            "mic_ref_${UUID.randomUUID().toString().take(8)}.wav"
        )
        recorder.startRecording(file)
    }

    fun stopMicRecording() {
        recorder.stopRecording()
    }

    fun importAudioFromUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val ext = displayName.substringAfterLast('.', "wav").lowercase().take(4)
            val target = File(
                exportManager.getVoiceReferencesDir(),
                "import_ref_${UUID.randomUUID().toString().take(8)}.$ext"
            )
            exportManager.copyUriToTempFile(uri, target)
                .onSuccess { file ->
                    _uiState.update {
                        it.copy(
                            selectedReferenceFile = file,
                            selectedFileLabel = "$displayName (${file.length() / 1024} KB)"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            cloneState = OperationResult.Error(
                                err.localizedMessage ?: "Failed to import selected audio file."
                            )
                        )
                    }
                }
        }
    }

    fun clearSelectedFile() {
        recorder.clearRecording()
        _uiState.update {
            it.copy(selectedReferenceFile = null, selectedFileLabel = null)
        }
    }

    fun submitClone(onSuccess: (VoiceProfile) -> Unit) {
        val state = _uiState.value
        val refFile = state.selectedReferenceFile
        if (refFile == null) {
            _uiState.update {
                it.copy(cloneState = OperationResult.Error("Record or select a 5–15 second reference audio clip first."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(cloneState = OperationResult.Loading("Uploading reference audio & verifying server profile…"))
            }
            repository.cloneVoice(
                name = state.voiceName,
                language = state.language,
                referenceFile = refFile,
                referenceTranscript = state.referenceTranscript,
                consentConfirmed = state.consentConfirmed,
                gender = state.gender,
                styleNotes = state.styleNotes
            ).onSuccess { voice ->
                _uiState.update {
                    it.copy(
                        cloneState = OperationResult.Success(voice),
                        voiceName = "",
                        referenceTranscript = "",
                        consentConfirmed = false
                    )
                }
                onSuccess(voice)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        cloneState = OperationResult.Error(
                            err.localizedMessage ?: "Voice cloning failed."
                        )
                    )
                }
            }
        }
    }

    fun clearCloneStatus() {
        _uiState.update { it.copy(cloneState = OperationResult.Idle) }
    }

    class Factory(
        private val repository: VoiceRepository,
        private val recorder: WavAudioRecorder,
        private val exportManager: AudioExportManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            VoiceCloneViewModel(repository, recorder, exportManager) as T
    }
}
