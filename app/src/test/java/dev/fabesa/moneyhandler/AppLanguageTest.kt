package dev.fabesa.moneyhandler

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test fun defaultsToCostaRicanSpanish() {
        assertEquals(AppLanguage.ES, AppLanguage.fromStored(null))
        assertEquals(AppLanguage.ES, AppLanguage.fromStored("unsupported"))
        assertEquals("es-CR", AppLanguage.ES.locale.toLanguageTag())
    }

    @Test fun resolvesBothSavedLanguageChoices() {
        assertEquals(AppLanguage.ES, AppLanguage.fromStored("ES"))
        assertEquals(AppLanguage.EN, AppLanguage.fromStored("EN"))
        assertEquals("en-US", AppLanguage.EN.locale.toLanguageTag())
    }
}
