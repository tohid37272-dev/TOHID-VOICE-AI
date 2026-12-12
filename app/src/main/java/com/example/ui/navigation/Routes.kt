package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
object SplashRoute

@Serializable
object HomeRoute

@Serializable
data class TtsRoute(
    val preselectedVoiceId: String? = null,
    val preselectedLanguageCode: String? = null
)

@Serializable
object VoiceCloneRoute

@Serializable
object VoiceLibraryRoute

@Serializable
data class AudioPlayerRoute(val recordId: String? = null)

@Serializable
object HistoryRoute

@Serializable
object SettingsRoute

@Serializable
object AboutRoute
