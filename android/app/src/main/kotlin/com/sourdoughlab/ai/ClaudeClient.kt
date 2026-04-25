package com.sourdoughlab.ai

import com.sourdoughlab.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Minimal Claude Messages API client. Used (later) by:
 *   - AI Coach: real-time troubleshooting during bakes
 *   - Aliquot Vision: % rise from photos
 *   - IG post generator: caption/hashtags via instagram-upload-manager logic
 *
 * The key is wired via [BuildConfig.ANTHROPIC_API_KEY] from local.properties.
 * If the key is empty (unconfigured), every call returns a clear error string
 * instead of throwing — keeps the UI stub-safe until the real flows are built.
 */
class ClaudeClient(
    private val apiKey: String = BuildConfig.ANTHROPIC_API_KEY,
    private val model: String = DEFAULT_MODEL,
) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val requestAdapter = moshi.adapter(MessagesRequest::class.java)
    private val responseAdapter = moshi.adapter(MessagesResponse::class.java)

    suspend fun sendText(prompt: String, system: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("ANTHROPIC_API_KEY not set in local.properties")
                )
            }
            val body = requestAdapter.toJson(
                MessagesRequest(
                    model = model,
                    max_tokens = 1024,
                    system = system,
                    messages = listOf(Message(role = "user", content = prompt)),
                )
            ).toRequestBody(JSON)

            val req = Request.Builder()
                .url(API_URL)
                .header("x-api-key", apiKey)
                .header("anthropic-version", ANTHROPIC_VERSION)
                .header("content-type", "application/json")
                .post(body)
                .build()

            runCatching {
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Claude API ${resp.code}: $raw")
                    val parsed = responseAdapter.fromJson(raw)
                        ?: error("Empty response from Claude API")
                    parsed.content.firstOrNull { it.type == "text" }?.text
                        ?: error("No text block in Claude response")
                }
            }
        }

    private data class MessagesRequest(
        val model: String,
        val max_tokens: Int,
        val system: String?,
        val messages: List<Message>,
    )

    private data class Message(val role: String, val content: String)

    private data class MessagesResponse(
        val id: String?,
        val role: String?,
        val content: List<ContentBlock> = emptyList(),
    )

    private data class ContentBlock(val type: String, val text: String? = null)

    companion object {
        private const val API_URL = "https://api.anthropic.com/v1/messages"
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private val JSON = "application/json".toMediaType()

        // Default model — Sonnet 4.6 is the working horse for the MVP coach.
        // Bump to claude-opus-4-7 for complex troubleshooting once we have it.
        const val DEFAULT_MODEL = "claude-sonnet-4-6"
    }
}
