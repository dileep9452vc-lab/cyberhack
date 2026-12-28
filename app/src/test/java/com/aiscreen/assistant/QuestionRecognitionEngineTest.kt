package com.aiscreen.assistant

import com.aiscreen.assistant.ocr.QuestionRecognitionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionRecognitionEngineTest {

    @Test
    fun parsesEnglishMcqCorrectly() {
        val engine = QuestionRecognitionEngine()
        val sample = """
            Question:
            If 3x - 7 = 2x + 8, what is the value of x?
            A. 5
            B. 10
            C. 15
            D. 20
        """.trimIndent()

        val result = engine.parseStructuredQuestion(sample)
        assertNotNull(result)
        assertEquals("en", result!!.language)
        assertTrue(result.isMath)
        assertEquals("15", result.detectedOptions["C"])
        assertEquals(4, result.detectedOptions.size)
        engine.close()
    }

    @Test
    fun parsesHindiDevanagariMcqCorrectly() {
        val engine = QuestionRecognitionEngine()
        val sample = """
            प्रश्न 1: प्रकाश संश्लेषण (Photosynthesis) में कौन सी गैस निकलती है?
            क. कार्बन डाइऑक्साइड
            ख. नाइट्रोजन
            ग. ऑक्सीजन
            घ. हाइड्रोजन
        """.trimIndent()

        val result = engine.parseStructuredQuestion(sample)
        assertNotNull(result)
        assertEquals("bilingual", result!!.language)
        assertEquals("ऑक्सीजन", result.detectedOptions["C"])
        engine.close()
    }

    @Test
    fun returnsNullForNonQuestionScreen() {
        val engine = QuestionRecognitionEngine()
        val sample = """
            Welcome back
            Recent reading list
            Bookmarks synced
        """.trimIndent()

        assertNull(engine.parseStructuredQuestion(sample))
        engine.close()
    }
}