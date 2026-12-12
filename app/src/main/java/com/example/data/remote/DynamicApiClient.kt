package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

class BackendException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null
) : Exception(message, cause)

object ServerUrlValidator {
    private val localHosts = setOf("localhost", "127.0.0.1", "10.0.2.2")

    fun validateAndNormalize(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Server URL cannot be empty."))
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid URL format."))
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase()
        if (scheme == null || host == null) {
            return Result.failure(IllegalArgumentException("URL must include https:// and a valid host."))
        }
        if (scheme == "http" && host !in localHosts) {
            return Result.failure(
                IllegalArgumentException(
                    "Remote servers must use HTTPS for security. Plain HTTP is restricted to localhost / 10.0.2.2."
                )
            )
        }
        if (scheme != "https" && scheme != "http") {
            return Result.failure(IllegalArgumentException("Unsupported scheme '$scheme'. Use https://."))
        }
        return Result.success("$trimmed/")
    }
}

object ApiErrorMapper {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val errorAdapter = moshi.adapter(ApiErrorResponseDto::class.java)

    fun parseErrorBody(statusCode: Int, errorBody: ResponseBody?): BackendException {
        val raw = runCatching { errorBody?.string() }.getOrNull().orEmpty()
        val parsed = runCatching {
            if (raw.isNotBlank()) errorAdapter.fromJson(raw) else null
        }.getOrNull()
        val detail = parsed?.detail?.takeIf { it.isNotBlank() }
            ?: parsed?.error?.takeIf { it.isNotBlank() }

        val friendly = when (statusCode) {
            401 -> detail ?: "Unauthorized (401). Check your API Bearer token in Settings."
            403 -> detail ?: "Forbidden (403). Consent or credentials rejected by server."
            404 -> detail ?: "Endpoint or requested audio/voice was not found (404)."
            413 -> detail ?: "Audio reference file is too large for server limit (413)."
            422 -> detail ?: "Invalid request parameters or unsupported input text (422)."
            501 -> detail ?: "Model adapter is not enabled or weights are missing on server (501)."
            503 -> detail ?: "Inference server is busy or models are still loading (503)."
            else -> detail ?: "Server returned HTTP $statusCode."
        }
        return BackendException(friendly, statusCode = statusCode)
    }

    fun mapThrowable(t: Throwable): BackendException {
        if (t is BackendException) return t
        val message = when (t) {
            is SocketTimeoutException ->
                "Request timed out. Neural TTS inference or cold model load took too long."
            is ConnectException ->
                "Cannot connect to server. Verify the FastAPI server is running and reachable."
            is UnknownHostException ->
                "Server hostname could not be resolved. Check internet connection and URL."
            is SSLHandshakeException ->
                "HTTPS certificate verification failed. Ensure the server has a valid TLS certificate."
            else -> t.localizedMessage ?: "Unexpected network error occurred."
        }
        return BackendException(message, cause = t)
    }

    fun <T> unwrapOrThrow(response: Response<T>): T {
        if (response.isSuccessful) {
            return response.body()
                ?: throw BackendException("Empty response body from server.", response.code())
        }
        throw parseErrorBody(response.code(), response.errorBody())
    }
}

class DynamicApiClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedApi: TohidVoiceApi? = null

    fun getApi(serverUrl: String, bearerToken: String): TohidVoiceApi {
        val normalizedUrl = ServerUrlValidator.validateAndNormalize(serverUrl).getOrThrow()
        val token = bearerToken.trim()
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalizedUrl && cachedToken == token) {
            return existing
        }

        val authInterceptor = Interceptor { chain ->
            val reqBuilder = chain.request().newBuilder()
                .header("Accept", "application/json")
            if (token.isNotEmpty()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            chain.proceed(reqBuilder.build())
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

        val api = retrofit.create(TohidVoiceApi::class.java)
        cachedBaseUrl = normalizedUrl
        cachedToken = token
        cachedApi = api
        return api
    }
}
