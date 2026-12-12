package com.example.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming

interface TohidVoiceApi {

    @GET("api/v1/health")
    suspend fun getHealth(): Response<HealthResponseDto>

    @GET("api/v1/languages")
    suspend fun getLanguages(): Response<List<LanguageDto>>

    @GET("api/v1/models")
    suspend fun getModels(): Response<List<ModelCapabilityDto>>

    @GET("api/v1/voices")
    suspend fun getVoices(): Response<List<VoiceDto>>

    @POST("api/v1/tts/generate")
    suspend fun generateSpeech(
        @Body request: TtsGenerateRequestDto
    ): Response<TtsGenerateResponseDto>

    @Multipart
    @POST("api/v1/voices/clone")
    suspend fun cloneVoice(
        @Part audioFile: MultipartBody.Part,
        @Part("name") name: RequestBody,
        @Part("language") language: RequestBody,
        @Part("ref_text") refText: RequestBody,
        @Part("consent_confirmed") consentConfirmed: RequestBody,
        @Part("gender") gender: RequestBody,
        @Part("style_notes") styleNotes: RequestBody
    ): Response<VoiceCloneResponseDto>

    @DELETE("api/v1/voices/{voiceId}")
    suspend fun deleteVoice(
        @Path("voiceId") voiceId: String
    ): Response<DeleteResponseDto>

    @Streaming
    @GET("api/v1/audio/{audioId}")
    suspend fun downloadAudio(
        @Path("audioId") audioId: String
    ): Response<ResponseBody>

    @Streaming
    @GET("api/v1/voices/{voiceId}/sample")
    suspend fun downloadVoiceSample(
        @Path("voiceId") voiceId: String
    ): Response<ResponseBody>
}
