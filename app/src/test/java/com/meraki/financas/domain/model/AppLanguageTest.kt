package com.meraki.financas.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLanguageTest {

    @Test
    fun `fromTag resolves pt and en variants and defaults to SYSTEM`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("es-ES"))
        assertEquals(AppLanguage.PT_BR, AppLanguage.fromTag("pt"))
        assertEquals(AppLanguage.PT_BR, AppLanguage.fromTag("pt-BR"))
        assertEquals(AppLanguage.PT_BR, AppLanguage.fromTag("pt_BR"))
        assertEquals(AppLanguage.PT_BR, AppLanguage.fromTag("PT-PT"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.EN, AppLanguage.fromTag("en_GB"))
    }

    @Test
    fun `toLocale preserves fixed language or delegates to system locale`() {
        assertEquals(Locale.forLanguageTag("pt-BR"), AppLanguage.PT_BR.toLocale(Locale.ENGLISH))
        assertEquals(Locale.ENGLISH, AppLanguage.EN.toLocale(Locale.forLanguageTag("pt-BR")))
        assertEquals(Locale.CANADA_FRENCH, AppLanguage.SYSTEM.toLocale(Locale.CANADA_FRENCH))
    }

    @Test
    fun `isPortuguese returns true only for pt locales`() {
        assertTrue(AppLanguage.isPortuguese(Locale.forLanguageTag("pt-BR")))
        assertTrue(AppLanguage.isPortuguese(Locale("pt")))
        assertFalse(AppLanguage.isPortuguese(Locale.ENGLISH))
        assertFalse(AppLanguage.isPortuguese(Locale.US))
        assertFalse(AppLanguage.isPortuguese(Locale.FRENCH))
    }
}
