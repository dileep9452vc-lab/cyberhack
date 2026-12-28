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

class GeminiProvider : AiProvider {
    override suspend fun solveQuestion(
        question: StructuredQuestion,
        config: AiConfig,
        apiKey: String
    ): Result<AssistantAnswer> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Gemini API key is not configured." }
            val client = SharedHttpClient.forTimeout(config.timeoutMs)

            val genConfig = JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", config.temperature.toDouble())
                put("maxOutputTokens", config.maxTokens)
                if (config.model.startsWith("gemini-2.5-flash", ignoreCase = true)) {
                    put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                }
            }

            val body = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", AiJsonContract.systemPrompt)))
                })
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", AiJsonContract.buildUserPrompt(question, config.explanationLanguage))))
                }))
                put("generationConfig", genConfig)
            }

            val url = "${config.baseUrl.trimEnd('/')}/models/${config.model}:generateContent"
            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            SharedHttpClient.retryOnceOnTransient {
                client.newCall(request).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) error("Gemini HTTP ${res.code}: ${raw.take(200)}")
                    val root = JSONObject(raw)
                    val text = root.getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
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
                require(apiKey.isNotBlank()) { "Enter your Gemini API key first." }
                val started = System.currentTimeMillis()
                val client = SharedHttpClient.forTimeout(12_000L)
                val body = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))
                    }))
                    put("generationConfig", JSONObject().apply {
                        put("maxOutputTokens", 8)
                        if (config.model.startsWith("gemini-2.5-flash", ignoreCase = true)) {
                            put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        }
                    })
                }
                val url = "${config.baseUrl.trimEnd('/')}/models/${config.model}:generateContent"
                val request = Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", apiKey)
                    .post(body.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { res ->
                    if (!res.isSuccessful) {
                        val raw = res.body?.string().orEmpty()
                        error("HTTP ${res.code}: ${raw.take(160)}")
                    }
                    System.currentTimeMillis() - started
                }
            }
        }
}