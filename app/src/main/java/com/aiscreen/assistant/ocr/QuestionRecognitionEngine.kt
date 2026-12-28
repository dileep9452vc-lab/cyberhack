package com.aiscreen.assistant.ocr

import android.graphics.Bitmap
import com.aiscreen.assistant.domain.OcrLanguageMode
import com.aiscreen.assistant.domain.StructuredQuestion
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class QuestionRecognitionEngine {
    private val latinDelegate = lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val devanagariDelegate = lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }
    private val latinRecognizer get() = latinDelegate.value
    private val devanagariRecognizer get() = devanagariDelegate.value

    suspend fun recognizeQuestion(bitmap: Bitmap, mode: OcrLanguageMode): StructuredQuestion? {
        val image = InputImage.fromBitmap(bitmap, 0)
        val rawText = when (mode) {
            OcrLanguageMode.ENGLISH -> runRecognizer(latinRecognizer, image)
            OcrLanguageMode.HINDI -> runRecognizer(devanagariRecognizer, image)
            OcrLanguageMode.AUTO, OcrLanguageMode.BILINGUAL -> coroutineScope {
                val latinJob = async { runRecognizer(latinRecognizer, image) }
                val devJob = async { runRecognizer(devanagariRecognizer, image) }
                val latin = latinJob.await()
                val dev = devJob.await()
                if (DEVANAGARI_REGEX.containsMatchIn(dev) && dev.length >= latin.length * 0.55) dev else latin
            }
        }
        return parseStructuredQuestion(rawText)
    }

    fun parseStructuredQuestion(rawText: String): StructuredQuestion? {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val questionLines = mutableListOf<String>()
        val options = linkedMapOf<String, String>()
        var readingOptions = false

        for (rawLine in lines) {
            // Support inline multi-column options like "A. 10  B. 20  C. 30  D. 40"
            val inlineParts = INLINE_OPTION_SPLIT.split(rawLine).map { it.trim() }.filter { it.isNotEmpty() }
            val segments = if (inlineParts.size >= 2 && inlineParts.all { OPTION_REGEX.containsMatchIn(it) }) inlineParts else listOf(rawLine)
            for (line in segments) {
                val match = OPTION_REGEX.find(line)
                if (match != null) {
                    readingOptions = true
                    val rawKey = match.groupValues[1].uppercase()
                    val key = HINDI_OPTION_MAP[match.groupValues[1]] ?: HINDI_OPTION_MAP[rawKey] ?: rawKey
                    options[key] = match.groupValues[2].trim()
                } else if (!readingOptions) {
                    questionLines.add(line)
                }
            }
        }

        val cleanedQuestion = questionLines.joinToString(" ").replace(QUESTION_PREFIX, "").trim()
        val hasQuestionMark = cleanedQuestion.contains('?') || rawText.contains('?')
        val isMath = MATH_REGEX.containsMatchIn(rawText)
        val isValid = cleanedQuestion.length >= 6 && (options.size >= 2 || hasQuestionMark || isMath)
        if (!isValid) return null

        val language = when {
            DEVANAGARI_REGEX.containsMatchIn(rawText) && LATIN_REGEX.containsMatchIn(rawText) -> "bilingual"
            DEVANAGARI_REGEX.containsMatchIn(rawText) -> "hi"
            else -> "en"
        }

        return StructuredQuestion(
            question = cleanedQuestion,
            detectedOptions = options,
            language = language,
            isMath = isMath,
            fingerprint = fingerprint("$cleanedQuestion|${options.entries.sortedBy { it.key }}")
        )
    }

    private fun fingerprint(input: String): String {
        val norm = input.lowercase().replace(Regex("\\s+"), " ").trim()
        var hash = 0x811c9dc5.toInt()
        for (ch in norm) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return hash.toUInt().toString(16).padStart(8, '0')
    }

    private suspend fun runRecognizer(
        client: com.google.mlkit.vision.text.TextRecognizer,
        image: InputImage
    ): String = suspendCancellableCoroutine { cont ->
        client.process(image)
            .addOnSuccessListener { result -> cont.resume(result.text) }
            .addOnFailureListener { e -> cont.resumeWithException(e) }
    }

    fun close() {
        if (latinDelegate.isInitialized()) latinDelegate.value.close()
        if (devanagariDelegate.isInitialized()) devanagariDelegate.value.close()
    }

    companion object {
        private val DEVANAGARI_REGEX = Regex("[\u0900-\u097F]")
        private val LATIN_REGEX = Regex("[a-zA-Z]{2,}")
        private val MATH_REGEX = Regex("[=×÷√π∑∫^≤≥≠±]|(\\d+\\s*[+\\-*/×÷]\\s*\\d+)")
        private val QUESTION_PREFIX = Regex("^(?:q(?:uestion)?\\s*[.#:]?\\s*\\d*[).:-]?\\s*|प्रश्न\\s*\\d*[:.)-]?\\s*)", RegexOption.IGNORE_CASE)
        private val OPTION_REGEX = Regex("^[(\\[]?([A-D]|[1-4]|क|ख|ग|घ)[)\\].:-]\\s+(.+)$", RegexOption.IGNORE_CASE)
        private val INLINE_OPTION_SPLIT = Regex("\\s{2,}(?=[(\\[]?(?:[A-D]|[1-4]|क|ख|ग|घ)[)\\].:-]\\s+)", RegexOption.IGNORE_CASE)
        private val HINDI_OPTION_MAP = mapOf(
            "क" to "A", "ख" to "B", "ग" to "C", "घ" to "D",
            "1" to "A", "2" to "B", "3" to "C", "4" to "D"
        )
    }
}