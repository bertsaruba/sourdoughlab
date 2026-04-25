package com.sourdoughlab.ai

import android.util.Base64
import com.sourdoughlab.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Minimal Claude Messages API client supporting text + optional image.
 *
 * Used by:
 *   - IG post generator (text only)
 *   - AI Coach (text + optional image of dough/aliquot)
 *   - Aliquot Vision (image only-ish — text prompt asking for % rise)
 *
 * The key is wired via [BuildConfig.ANTHROPIC_API_KEY] from local.properties.
 * If the key is empty, calls return a clear error rather than throwing.
 */
class ClaudeClient(
    private val apiKey: String = BuildConfig.ANTHROPIC_API_KEY,
    private val model: String = DEFAULT_MODEL,
) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS) // vision calls can take longer
        .build()

    /** Convenience for plain text. */
    suspend fun sendText(prompt: String, system: String? = null): Result<String> =
        send(prompt, imageBytes = null, imageMediaType = null, system = system)

    /**
     * Send a user message with optional image. Returns the assistant's text.
     *
     * The body is hand-rolled JSON via org.json — Moshi reflection adds
     * R8 keep-rule complexity for one call site, not worth it.
     */
    suspend fun send(
        prompt: String,
        imageBytes: ByteArray?,
        imageMediaType: String?,
        system: String? = null,
        maxTokens: Int = 1024,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("ANTHROPIC_API_KEY not set in local.properties")
            )
        }

        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", maxTokens)
            if (system != null) put("system", system)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    if (imageBytes != null && imageMediaType != null) {
                        put("content", JSONArray().apply {
                            put(JSONObject().apply {
                                put("type", "image")
                                put("source", JSONObject().apply {
                                    put("type", "base64")
                                    put("media_type", imageMediaType)
                                    put("data", Base64.encodeToString(imageBytes, Base64.NO_WRAP))
                                })
                            })
                            put(JSONObject().apply {
                                put("type", "text")
                                put("text", prompt)
                            })
                        })
                    } else {
                        put("content", prompt)
                    }
                })
            })
        }

        val body = payload.toString().toRequestBody(JSON)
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
                val json = JSONObject(raw)
                val content = json.optJSONArray("content") ?: error("No content in response")
                val text = (0 until content.length())
                    .map { content.getJSONObject(it) }
                    .firstOrNull { it.optString("type") == "text" }
                    ?.optString("text")
                    ?: error("No text block in Claude response")
                text
            }
        }
    }

    companion object {
        private const val API_URL = "https://api.anthropic.com/v1/messages"
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private val JSON = "application/json".toMediaType()

        // Sonnet 4.6 — the working horse for the MVP coach + IG generator.
        // Bump to claude-opus-4-7 if troubleshooting needs more depth.
        const val DEFAULT_MODEL = "claude-sonnet-4-6"
    }
}
