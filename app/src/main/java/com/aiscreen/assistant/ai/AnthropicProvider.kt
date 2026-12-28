package com.aiscreen.assistant.ai

import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AssistantAnswer
import com.aiscreen.assistant.domain.StructuredQuestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class AnthropicProvider : AiProvider {
    override suspend fun solveQuestion(
        question: StructuredQuestion,
        config: AiConfig,
        apiKey: String
    ): Result<AssistantAnswer> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Anthropic API key is not configured." }
            val client = SharedHttpClient.forTimeout(config.timeoutMs)

            val body = JSONObject().apply {
                put("model", config.model)
                put("max_tokens", config.maxTokens)
                put("temperature", config.temperature.toDouble())
                put("system", AiJsonContract.systemPrompt)
                put("messages", JSONArray().put(
                    JSONObject().put("role", "user").put("content", AiJsonContract.buildUserPrompt(question, config.explanationLanguage))
                ))
            }

            val url = "${config.baseUrl.trimEnd('/')}/messages"
            val request = Request.Builder()
                .url(url)
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            SharedHttpClient.retryOnceOnTransient {
                client.newCall(request).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error("Anthropic HTTP ${res.code}: ${raw.take(200)}")
                    val text = JSONObject(raw)
                        .getJSONArray("content")
                        .getJSONObject(0)
                        .getString("text")
                    AiJsonContract.parseAndValidate(text, config.confidenceThreshold)
                }
            }
        }
    }

    override suspend fun testConnection(config: AiConfig, apiKey: String): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Enter an Anthropic API key first." }
                val started = System.currentTimeMillis()
                val client = SharedHttpClient.forTimeout(12_000L)
                val body = JSONObject().apply {
                    put("model", config.model)
                    put("max_tokens", 8)
                    put("messages", JSONArray().put(
                        JSONObject().put("role", "user").put("content", "Reply OK")
                    ))
                }
                val request = Request.Builder()
                    .url("${config.baseUrl.trimEnd('/')}/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}: ${res.body?.string().orEmpty().take(160)}")
                    System.currentTimeMillis() - started
                }
            }
        }
}