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

class OpenAiCompatibleProvider : AiProvider {
    override suspend fun solveQuestion(
        question: StructuredQuestion,
        config: AiConfig,
        apiKey: String
    ): Result<AssistantAnswer> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "API key is not configured for ${config.provider.displayName}." }
            val client = SharedHttpClient.forTimeout(config.timeoutMs)

            val body = JSONObject().apply {
                put("model", config.model)
                put("temperature", config.temperature.toDouble())
                put("max_tokens", config.maxTokens)
                put("response_format", JSONObject().put("type", "json_object"))
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", AiJsonContract.systemPrompt))
                    put(JSONObject().put("role", "user").put("content", AiJsonContract.buildUserPrompt(question, config.explanationLanguage)))
                })
            }

            val url = "${config.baseUrl.trimEnd('/')}/chat/completions"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            SharedHttpClient.retryOnceOnTransient {
                client.newCall(request).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error("HTTP ${res.code}: ${raw.take(200)}")
                    val text = JSONObject(raw)
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                    AiJsonContract.parseAndValidate(text, config.confidenceThreshold)
                }
            }
        }
    }

    override suspend fun testConnection(config: AiConfig, apiKey: String): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Enter an API key first." }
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
                    .url("${config.baseUrl.trimEnd('/')}/chat/completions")
                    .header("Authorization", "Bearer $apiKey")
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}: ${res.body?.string().orEmpty().take(160)}")
                    System.currentTimeMillis() - started
                }
            }
        }
}