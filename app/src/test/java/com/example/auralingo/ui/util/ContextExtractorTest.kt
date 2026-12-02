package com.example.auralingo.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Test di unità per ContextExtractor che verificano la sanificazione dei token e l'estrazione della frase di contesto delimitata.
 */
class ContextExtractorTest {

    @Test
    fun testSanitizeTokenStripsLeadingAndTrailingPunctuation() {
        assertEquals("casa", ContextExtractor.sanitizeToken("casa,"))
        assertEquals("qué", ContextExtractor.sanitizeToken("¿qué?"))
        assertEquals("hello", ContextExtractor.sanitizeToken("\"hello!\""))
        assertEquals("l'uomo", ContextExtractor.sanitizeToken("l'uomo"))
        assertEquals("don't", ContextExtractor.sanitizeToken("don't"))
        assertEquals("well-known", ContextExtractor.sanitizeToken("well-known"))
        assertEquals("", ContextExtractor.sanitizeToken("!!!"))
        assertEquals("", ContextExtractor.sanitizeToken("   "))
    }

    @Test
    fun testExtractBoundedContextSplitsSentencesAndResolvesIndexHint() {
        val fullText = "Primera frase de prueba. Hola amigos ¿cómo están? Tercera frase final."

        // Tapping "Hola" in sentence 2 (word token index around 4)
        val context = ContextExtractor.extractBoundedContext(
            fullText = fullText,
            targetWord = "Hola",
            wordIndexHint = 4,
        )

        assertEquals("Hola amigos ¿cómo están?", context)
    }

    @Test
    fun testExtractBoundedContextSplitsOnLineBreaks() {
        val fullText = "Primera linea de la leccion\nSegunda linea con la palabra perro importante\nTercera linea final"

        val context = ContextExtractor.extractBoundedContext(
            fullText = fullText,
            targetWord = "perro",
        )

        assertEquals("Segunda linea con la palabra perro importante", context)
    }

    @Test
    fun testExtractBoundedContextCapsLongUnpunctuatedSpeechStream() {
        // Continuous 25-word speech stream with no sentence-ending punctuation
        val longSpeech = "uno dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciseis diecisiete dieciocho diecinueve veinte veintiuno veintidos veintitres veinticuatro veinticinco"

        // Target word: "once" (index 10)
        val bounded = ContextExtractor.extractBoundedContext(
            fullText = longSpeech,
            targetWord = "once",
            wordIndexHint = 10,
            maxWindowRadius = 3, // ±3 radius window for clean test testing
        )

        // Should window tokens index 7 to 13: "ocho nueve diez once doce trece catorce" with "..."
        assertTrue("Expected leading '...' in truncated window", bounded.startsWith("..."))
        assertTrue("Expected trailing '...' in truncated window", bounded.endsWith("..."))
        assertTrue("Expected target word 'once' inside window", bounded.contains("once"))
    }

    private fun assertTrue(message: String, condition: Boolean) {
        org.junit.Assert.assertTrue(message, condition)
    }
}
