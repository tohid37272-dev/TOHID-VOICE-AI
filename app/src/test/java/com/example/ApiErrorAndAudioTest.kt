package com.example

import com.example.data.audio.MockAudioGenerator
import com.example.data.audio.WaveformExtractor
import com.example.data.remote.ApiErrorMapper
import com.example.data.remote.ServerUrlValidator
import com.example.domain.model.SupportedLanguage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.nio.file.Files
import javax.net.ssl.SSLHandshakeException

class ApiErrorAndAudioTest {

    @Test
    fun `server url validator enforces https for remote hosts and allows local loopback`() {
        assertTrue(ServerUrlValidator.validateAndNormalize("https://tts.example.com").isSuccess)
        assertTrue(ServerUrlValidator.validateAndNormalize("http://10.0.2.2:8000").isSuccess)
        assertTrue(ServerUrlValidator.validateAndNormalize("http://127.0.0.1:8000/").isSuccess)
        assertTrue(ServerUrlValidator.validateAndNormalize("http://localhost:8000").isSuccess)

        val remoteHttp = ServerUrlValidator.validateAndNormalize("http://tts.example.com")
        assertTrue(remoteHttp.isFailure)
        assertTrue(remoteHttp.exceptionOrNull()?.message?.contains("HTTPS") == true)

        val empty = ServerUrlValidator.validateAndNormalize("   ")
        assertTrue(empty.isFailure)
    }

    @Test
    fun `api error mapper parses json detail and network throwables cleanly`() {
        val jsonBody = """{"detail":"IndicF5 weights missing on host"}"""
            .toResponseBody("application/json".toMediaType())
        val err501 = ApiErrorMapper.parseErrorBody(501, jsonBody)
        assertEquals(501, err501.statusCode)
        assertEquals("IndicF5 weights missing on host", err501.message)

        val err401 = ApiErrorMapper.parseErrorBody(401, null)
        assertTrue(err401.message!!.contains("401"))

        val err413 = ApiErrorMapper.parseErrorBody(413, null)
        assertTrue(err413.message!!.contains("413"))

        val timeoutErr = ApiErrorMapper.mapThrowable(SocketTimeoutException("timeout"))
        assertTrue(timeoutErr.message!!.contains("timed out"))

        val connectErr = ApiErrorMapper.mapThrowable(ConnectException("refused"))
        assertTrue(connectErr.message!!.contains("Cannot connect"))

        val sslErr = ApiErrorMapper.mapThrowable(SSLHandshakeException("bad cert"))
        assertTrue(sslErr.message!!.contains("HTTPS"))
    }

    @Test
    fun `mock audio generator creates valid riff wave file and waveform peaks`() {
        val tempDir = Files.createTempDirectory("tohid_audio_test").toFile()
        val out = File(tempDir, "test_demo_bn.wav")
        try {
            val result = MockAudioGenerator().generateDemoToneWav(
                outputFile = out,
                text = "আমার সোনার বাংলা",
                language = SupportedLanguage.BENGALI,
                speed = 1.0f
            )
            assertTrue(result.file.exists())
            assertTrue(result.file.length() > 44L)
            assertTrue(result.durationMs > 1000L)
            assertEquals(44, result.waveformPeaks.size)

            val bytes = out.readBytes()
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))

            val extracted = WaveformExtractor.extractPeaks(out, barCount = 32)
            assertEquals(32, extracted.size)
            assertTrue(extracted.all { it in 0.1f..1.0f })
        } finally {
            out.delete()
            tempDir.deleteRecursively()
        }
    }
}
