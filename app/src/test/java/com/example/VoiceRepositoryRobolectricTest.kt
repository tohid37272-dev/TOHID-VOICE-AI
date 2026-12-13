package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.AudioExportManager
import com.example.data.audio.MockAudioGenerator
import com.example.data.local.AppDatabase
import com.example.data.local.CryptoHelper
import com.example.data.local.PreferencesManager
import com.example.data.remote.DynamicApiClient
import com.example.data.repository.VoiceRepository
import com.example.domain.model.AudioFormat
import com.example.domain.model.SupportedLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoiceRepositoryRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: VoiceRepository
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var prefsFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreScope = CoroutineScope(Dispatchers.IO + Job())
        prefsFile = File(context.cacheDir, "test_prefs_${UUID.randomUUID()}.preferences_pb")
        val testStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { prefsFile }
        )
        repository = VoiceRepository(
            historyDao = database.generationHistoryDao(),
            voiceDao = database.savedVoiceDao(),
            preferencesManager = PreferencesManager(context, CryptoHelper(), testStore),
            apiClient = DynamicApiClient(),
            mockAudioGenerator = MockAudioGenerator(),
            exportManager = AudioExportManager(context)
        )
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
        prefsFile.delete()
    }

    @Test
    fun `demo synthesis persists history and refuses unconsented or demo cloning`() = runTest {
        repository.ensureDefaultVoicesSeeded()
        val voices = repository.voicesFlow.first()
        assertFalse(voices.isEmpty())

        val bnVoice = voices.first { it.language == SupportedLanguage.BENGALI }
        val genResult = repository.generateSpeech(
            text = "স্বাগতম তোহিদ ভয়েস এআই",
            language = SupportedLanguage.BENGALI,
            voice = bnVoice,
            modelId = "indicf5",
            speed = 1.0f,
            emotion = null,
            instructions = null,
            format = AudioFormat.WAV,
            onProgress = {}
        )
        assertTrue(genResult.isSuccess)
        val record = genResult.getOrThrow()
        assertTrue(record.isMock)
        assertEquals("offline-demo-synth", record.modelId)

        val historyList = repository.historyFlow.first()
        assertEquals(1, historyList.size)
        assertEquals(record.id, historyList.first().id)

        val tempRef = File(context.cacheDir, "ref.wav").apply { writeBytes(ByteArray(100)) }
        val noConsent = repository.cloneVoice(
            name = "My Voice",
            language = SupportedLanguage.BENGALI,
            referenceFile = tempRef,
            referenceTranscript = "হ্যালো",
            consentConfirmed = false,
            gender = "Male",
            styleNotes = "Clean"
        )
        assertTrue(noConsent.isFailure)

        val demoClone = repository.cloneVoice(
            name = "My Voice",
            language = SupportedLanguage.BENGALI,
            referenceFile = tempRef,
            referenceTranscript = "হ্যালো",
            consentConfirmed = true,
            gender = "Male",
            styleNotes = "Clean"
        )
        assertTrue(demoClone.isFailure)
        tempRef.delete()
    }
}
