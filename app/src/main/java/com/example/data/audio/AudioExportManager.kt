package com.example.data.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AudioExportManager(private val context: Context) {

    fun getGeneratedAudioDir(): File =
        File(context.filesDir, "generated_audio").apply { mkdirs() }

    fun getVoiceReferencesDir(): File =
        File(context.filesDir, "voice_references").apply { mkdirs() }

    suspend fun exportToUri(sourceFile: File, destinationUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!sourceFile.exists()) {
                    throw IllegalStateException("Audio file does not exist.")
                }
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open destination URI for writing.")
                Unit
            }
        }

    suspend fun copyUriToTempFile(sourceUri: Uri, targetFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                targetFile.parentFile?.mkdirs()
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    targetFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException("Could not read selected audio file.")
                if (targetFile.length() == 0L) {
                    throw IllegalStateException("Selected audio file is empty.")
                }
                targetFile
            }
        }

    fun createShareIntent(file: File, mimeType: String, title: String): Intent? {
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun calculateUsedStorageBytes(): Long {
        val genBytes = getGeneratedAudioDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val refBytes = getVoiceReferencesDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return genBytes + refBytes
    }

    fun deleteFileIfExists(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
