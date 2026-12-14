package com.grabsterstudios.materialx.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationRulesTest {
    @Test fun foreignPostsTranslate() {
        assertTrue(TranslationRules.shouldTranslate("ja", "en"))
        assertTrue(TranslationRules.shouldTranslate("es", "en-GB"))
    }

    @Test fun sameLanguageAndVariantsDont() {
        assertFalse(TranslationRules.shouldTranslate("en", "en"))
        assertFalse(TranslationRules.shouldTranslate("en", "en-US"))
        assertFalse(TranslationRules.shouldTranslate("in", "id"))
        assertFalse(TranslationRules.shouldTranslate("iw", "he-IL"))
        assertFalse(TranslationRules.shouldTranslate("zh-Hant", "zh-CN"))
        assertFalse(TranslationRules.shouldTranslate("pt", "pt_BR"))
    }

    @Test fun nonLanguagesNever() {
        for (code in listOf("und", "zxx", "qme", "qht", "qam", "art", null, "")) {
            assertFalse(code.toString(), TranslationRules.shouldTranslate(code, "en"))
        }
        assertFalse(TranslationRules.shouldTranslate("fr", null))
    }

    @Test fun normalizes() {
        assertEquals("id", TranslationRules.normalize("in"))
        assertEquals("no", TranslationRules.normalize("nb"))
        assertEquals("zh", TranslationRules.normalize("zh-TW"))
    }

    @Test fun aTranslationFromTheTargetLanguageIsNone() {
        assertTrue(TranslationRules.isSameLanguage("en", "en", "Hello there", "Hi"))
        assertTrue(TranslationRules.isSameLanguage("ja", "en", "Skeuomorphic Samsung!", "Skeuomorphic  Samsung"))
        assertFalse(TranslationRules.isSameLanguage("ja", "en", "Good morning", "おはよう"))
        assertTrue(TranslationRules.isSameLanguage("tl", "en", "I analyzed the FitGirl build of GTA 6 for you to see if it had a virus", "I analyzed the FitGirl build of GTA 6 for PC for you to check whether it contained a virus"))
        assertFalse(TranslationRules.isSameLanguage("es", "en", "The cat is sleeping on the sofa", "El gato duerme en el sofá"))
    }
}
