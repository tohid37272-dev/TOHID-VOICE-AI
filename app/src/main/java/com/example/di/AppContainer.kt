package com.example.di

import android.content.Context
import com.example.data.audio.AndroidDeviceTtsEngine
import com.example.data.audio.AudioExportManager
import com.example.data.audio.AudioPlayerController
import com.example.data.audio.MockAudioGenerator
import com.example.data.audio.WavAudioRecorder
import com.example.data.local.AppDatabase
import com.example.data.local.CryptoHelper
import com.example.data.local.PreferencesManager
import com.example.data.remote.DynamicApiClient
import com.example.data.repository.VoiceRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val cryptoHelper: CryptoHelper by lazy { CryptoHelper() }
    val preferencesManager: PreferencesManager by lazy { PreferencesManager(appContext, cryptoHelper) }
    val apiClient: DynamicApiClient by lazy { DynamicApiClient() }
    val mockAudioGenerator: MockAudioGenerator by lazy { MockAudioGenerator() }
    val deviceTtsEngine: AndroidDeviceTtsEngine by lazy { AndroidDeviceTtsEngine(appContext) }
    val exportManager: AudioExportManager by lazy { AudioExportManager(appContext) }
    val audioPlayer: AudioPlayerController by lazy { AudioPlayerController() }
    val audioRecorder: WavAudioRecorder by lazy { WavAudioRecorder() }

    val repository: VoiceRepository by lazy {
        VoiceRepository(
            historyDao = database.generationHistoryDao(),
            voiceDao = database.savedVoiceDao(),
            preferencesManager = preferencesManager,
            apiClient = apiClient,
            mockAudioGenerator = mockAudioGenerator,
            exportManager = exportManager,
            deviceTtsEngine = deviceTtsEngine
        )
    }
}
