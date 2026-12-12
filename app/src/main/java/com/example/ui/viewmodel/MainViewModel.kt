package com.example.ui.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AudioExportManager
import com.example.data.audio.AudioPlayerController
import com.example.data.audio.AudioPlayerState
import com.example.data.audio.WaveformExtractor
import com.example.data.repository.VoiceRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFormat
import com.example.domain.model.BackendHealth
import com.example.domain.model.GenerationRecord
import com.example.domain.model.SupportedLanguage
import com.example.domain.model.ThemeMode
import com.example.domain.model.VoiceProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(
    private val repository: VoiceRepository,
    val audioPlayer: AudioPlayerController,
    private val exportManager: AudioExportManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val backendHealth: StateFlow<BackendHealth> = repository.backendHealth

    val history: StateFlow<List<GenerationRecord>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voices: StateFlow<List<VoiceProfile>> = repository.voicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playerState: StateFlow<AudioPlayerState> = audioPlayer.state

    private val _storageUsedBytes = MutableStateFlow(0L)
    val storageUsedBytes: StateFlow<Long> = _storageUsedBytes.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultVoicesSeeded()
            repository.refreshBackendStatus()
            refreshStorageStats()
        }
    }

    fun refreshBackendStatus() {
        viewModelScope.launch {
            repository.refreshBackendStatus()
        }
    }

    fun refreshStorageStats() {
        _storageUsedBytes.value = exportManager.calculateUsedStorageBytes()
    }

    fun playRecord(record: GenerationRecord) {
        audioPlayer.playFile(
            trackId = record.id,
            title = record.title,
            subtitle = "${record.voiceName} • ${record.language.displayName}",
            file = File(record.filePath),
            isMock = record.isMock,
            waveformPeaks = record.waveformPeaks
        )
    }

    fun playVoiceSample(voice: VoiceProfile) {
        viewModelScope.launch {
            repository.fetchVoiceSampleFile(voice)
                .onSuccess { file ->
                    val isDemoSample = file.name.startsWith("demo_sample_")
                    val peaks = WaveformExtractor.extractPeaks(file)
                    audioPlayer.playFile(
                        trackId = "sample_${voice.id}",
                        title = "${voice.name} (Sample)",
                        subtitle = "${voice.style} • ${voice.language.displayName}",
                        file = file,
                        isMock = isDemoSample,
                        waveformPeaks = peaks
                    )
                }
                .onFailure { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Failed to play voice sample."
                }
        }
    }

    fun deleteVoice(voice: VoiceProfile) {
        viewModelScope.launch {
            repository.deleteVoiceProfile(voice)
                .onSuccess {
                    _statusBannerMessage.value = "Deleted voice profile '${voice.name}'."
                    refreshStorageStats()
                }
                .onFailure { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Unable to delete voice."
                }
        }
    }

    fun renameHistory(id: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameHistoryRecord(id, newTitle)
        }
    }

    fun deleteHistory(record: GenerationRecord) {
        viewModelScope.launch {
            if (playerState.value.currentTrackId == record.id) {
                audioPlayer.stop()
            }
            repository.deleteHistoryRecord(record)
            refreshStorageStats()
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            audioPlayer.stop()
            repository.clearAllHistory()
            refreshStorageStats()
            _statusBannerMessage.value = "All generated audio history cleared."
        }
    }

    fun deleteAllClonedVoices() {
        viewModelScope.launch {
            repository.deleteAllClonedVoicesLocal()
            refreshStorageStats()
            _statusBannerMessage.value = "Local voice reference copies deleted."
        }
    }

    fun exportRecordToUri(record: GenerationRecord, destinationUri: Uri) {
        viewModelScope.launch {
            exportManager.exportToUri(File(record.filePath), destinationUri)
                .onSuccess {
                    _statusBannerMessage.value = "Exported '${record.title}.${record.format.extension}'."
                }
                .onFailure { err ->
                    _statusBannerMessage.value = err.localizedMessage ?: "Export failed."
                }
        }
    }

    fun createShareIntent(record: GenerationRecord): Intent? =
        exportManager.createShareIntent(
            file = File(record.filePath),
            mimeType = record.format.mimeType,
            title = record.title
        )

    fun saveServerConfig(serverUrl: String, apiToken: String?, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repository.saveServerConfig(serverUrl, apiToken)
            if (res.isSuccess) {
                repository.refreshBackendStatus()
            }
            onResult(res)
        }
    }

    fun clearApiToken() {
        viewModelScope.launch {
            repository.clearApiToken()
            _statusBannerMessage.value = "API Bearer token removed."
        }
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDemoModeEnabled(enabled)
            repository.refreshBackendStatus()
        }
    }

    fun setPreferredLanguage(language: SupportedLanguage) {
        viewModelScope.launch { repository.setPreferredLanguage(language) }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(themeMode) }
    }

    fun setDefaultFormat(format: AudioFormat) {
        viewModelScope.launch { repository.setDefaultFormat(format) }
    }

    fun setAutoSaveHistory(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoSaveHistory(enabled) }
    }

    fun clearBannerMessage() {
        _statusBannerMessage.value = null
    }

    class Factory(
        private val repository: VoiceRepository,
        private val audioPlayer: AudioPlayerController,
        private val exportManager: AudioExportManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(repository, audioPlayer, exportManager) as T
    }
}
