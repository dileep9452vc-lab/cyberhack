package com.aiscreen.assistant.ai

import com.aiscreen.assistant.domain.AiConfig
import com.aiscreen.assistant.domain.AssistantAnswer
import com.aiscreen.assistant.domain.ExplanationLanguage
import com.aiscreen.assistant.domain.StructuredQuestion
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

interface AiProvider {
    suspend fun solveQuestion(
        question: StructuredQuestion,
        config: AiConfig,
        apiKey: String
    ): Result<AssistantAnswer>

    suspend fun testConnection(
        config: AiConfig,
        apiKey: String
    ): Result<Long>
}

object SharedHttpClient {
    val instance: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun forTimeout(timeoutMs: Long): OkHttpClient =
        instance.newBuilder()
            .callTimeout(timeoutMs.coerceIn(3_000L, 45_000L), TimeUnit.MILLISECONDS)
            .build()

    suspend fun <T> retryOnceOnTransient(block: suspend () -> T): T {
        return try {
            block()
        } catch (e: IOException) {
            delay(350L)
            block()
        } catch (e: IllegalStateException) {
            val msg = e.message.orEmpty()
            if (msg.contains("HTTP 5") || msg.contains("HTTP 429")) {
                delay(450L)
                block()
            } else {
                throw e
            }
        }
    }
}

object AiJsonContract {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val systemPrompt = """
        Educational MCQ assistant. Analyze the question and options.
        Return ONLY valid JSON:
        {"question":"...","detected_options":{"A":"...","B":"...","C":"...","D":"..."},"suggested_answer":"A|B|C|D|UNCERTAIN","answer_text":"...","confidence":0.0,"explanation":"one short sentence","is_uncertain":false}
        If ambiguous or incomplete, set suggested_answer="UNCERTAIN" and is_uncertain=true.
    """.trimIndent()

    fun buildUserPrompt(
        q: StructuredQuestion,
        explanationLanguage: ExplanationLanguage = ExplanationLanguage.AUTO
    ): String = buildString {
        appendLine("Language: ${q.language}")
        when (explanationLanguage) {
            ExplanationLanguage.HINDI -> appendLine("Write explanation in simple Hindi.")
            ExplanationLanguage.ENGLISH -> appendLine("Write explanation in simple English.")
            ExplanationLanguage.AUTO -> Unit
        }
        appendLine("Question: ${q.question}")
        if (q.detectedOptions.isNotEmpty()) {
            appendLine("Options:")
            q.detectedOptions.forEach { (k, v) -> appendLine("$k. $v") }
        }
    }

    fun parseAndValidate(rawJson: String, threshold: Double): AssistantAnswer {
        val cleaned = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = json.decodeFromString(AssistantAnswer.serializer(), cleaned)
        val clamped = parsed.confidence.coerceIn(0.0, 1.0)
        val uncertain = parsed.isUncertain ||
            parsed.suggestedAnswer.equals("UNCERTAIN", ignoreCase = true) ||
            clamped < threshold
        return parsed.copy(confidence = clamped, isUncertain = uncertain)
    }
}